// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.BookStore
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.fakes.FakeListenRecorder
import hr.bertlab.fluteassistant.fakes.FakeMetronomePlayer
import hr.bertlab.fluteassistant.fakes.FakeOutputRoute
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The flute tab's screens in the view model (plan `2026-12-10-flute-tab-redesign.md`, Task 2, call 1): the first screen,
 * writing and the speed panel are [FluteUiState.view], so OK, a file's arrival and a tab switch can each close a screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FluteViewsTest : FluteVmTestBase() {

    private val tune = score(n(60, 4), n(62, 4), n(64, 4))

    @Test
    fun `the tab opens on the first screen`() = runTest(dispatcher) {
        assertEquals(FluteView.FIRST, loaded(tune).state.value.view)
    }

    @Test
    fun `a tap on the lines opens writing with the part it names`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openWriting(Part.PIANO)
        assertEquals(FluteView.WRITING, vm.state.value.view)
        assertEquals(Part.PIANO, vm.state.value.writing)
        assertEquals("piano", logger.events("flute.write_open").single()["part"])
        vm.closeWriting(WriteDone.OK)
        vm.openWriting(Part.FLUTE)
        assertEquals(Part.FLUTE, vm.state.value.writing)
        assertEquals("flute", logger.events("flute.write_open").last()["part"])
    }

    @Test
    fun `OK ends a held key with the length it made, drops a waiting sign and join, closes the sticker face, lets the chosen step go and hushes a tapped note`() = runTest(dispatcher) {
        // A held key: its note keeps the length it reached.
        val vm = loaded(Score())
        vm.openWriting(Part.FLUTE)
        vm.onKeyPressed(0)
        after(500)
        vm.closeWriting(WriteDone.OK)
        assertNull(vm.state.value.held)
        assertNull(tonePlayer.sounding)
        assertEquals(Duration.QUARTER, (vm.state.value.score.line.items.single() as Sounding).duration)
        assertEquals(500L, logger.events("flute.note").single()["heldMs"])
        assertEquals(FluteView.FIRST, vm.state.value.view)

        // A waiting sign and join.
        vm.openWriting(Part.FLUTE)
        vm.onJoin()
        vm.onSign()
        assertTrue(vm.state.value.joinWaiting && vm.state.value.signWaiting)
        vm.closeWriting(WriteDone.OK)
        assertFalse(vm.state.value.joinWaiting)
        assertFalse(vm.state.value.signWaiting)
        assertEquals("ok", logger.events("flute.join_cancel").single()["reason"])
        assertEquals("ok", logger.events("flute.sign_cancel").single()["reason"])

        // The sticker face: it closes and writes nothing.
        vm.openWriting(Part.FLUTE)
        vm.onStickers()
        assertTrue(vm.state.value.stickersOpen)
        val before = vm.state.value.score
        vm.closeWriting(WriteDone.OK)
        assertFalse(vm.state.value.stickersOpen)
        assertEquals(before, vm.state.value.score)
        val closed = logger.events("flute.stickers").last()
        assertEquals(false, closed["open"])
        assertEquals("ok", closed["reason"])

        // A chosen step, its note sounding.
        vm.openWriting(Part.FLUTE)
        vm.onStepTapped(0)
        assertEquals(0, vm.state.value.selected)
        assertTrue(tonePlayer.sounding != null)
        vm.closeWriting(WriteDone.OK)
        assertNull(vm.state.value.selected)
        assertNull(tonePlayer.sounding)
        assertEquals("ok", logger.events("flute.select").last()["reason"])

        assertEquals(List(4) { "ok" }, logger.events("flute.write_ok").map { it["how"] })
        assertEquals(FluteView.FIRST, vm.state.value.view)
    }

    @Test
    fun `Back from writing is logged as back`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openWriting(Part.FLUTE)
        vm.onSign()
        vm.closeWriting(WriteDone.BACK)
        assertEquals(FluteView.FIRST, vm.state.value.view)
        assertEquals("back", logger.events("flute.write_ok").single()["how"])
        assertEquals("back", logger.events("flute.sign_cancel").single()["reason"])
    }

    @Test
    fun `nothing opens writing while the tune runs`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.togglePlayback()
        assertTrue(vm.state.value.isPlaying)
        vm.openWriting(Part.PIANO)
        assertEquals(FluteView.FIRST, vm.state.value.view)
        assertEquals(Part.FLUTE, vm.state.value.writing)
        assertTrue(logger.events("flute.write_open").isEmpty())
    }

    @Test
    fun `nothing opens writing before the books are read`() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val waiting = object : BookStore {
            override suspend fun loadScores(): List<Score> {
                gate.await()
                return List(Songbook.SIZE) { Score() }
            }
            override fun save(index: Int, score: Score) = Unit
            override suspend fun saveNow(index: Int, score: Score) = true
        }
        val vm = FluteViewModel(
            settings, waiting, metronome, tonePlayer, engine, clock, logger, FakeListenRecorder(), inbox,
            FakeMetronomePlayer(), FakeOutputRoute(), dispatcher.scheduler.timeSource, { true },
        ).also { made += it }
        vm.openWriting(Part.FLUTE)
        assertEquals(FluteView.FIRST, vm.state.value.view)
        assertTrue(logger.events("flute.write_open").isEmpty())
        gate.complete(Unit)
        runCurrent()
    }

    @Test
    fun `the knob opens the speed panel and OK closes it`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openSpeed()
        assertEquals(FluteView.SPEED, vm.state.value.view)
        vm.closeSpeed()
        assertEquals(FluteView.FIRST, vm.state.value.view)
    }

    @Test
    fun `Play and Listen to me start on the first screen`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openWriting(Part.FLUTE)
        vm.togglePlayback()
        assertTrue(vm.state.value.isPlaying)
        assertEquals(FluteView.FIRST, vm.state.value.view)
        vm.togglePlayback()
        vm.openWriting(Part.FLUTE)
        vm.startListening()
        assertTrue(vm.state.value.isListening)
        assertEquals(FluteView.FIRST, vm.state.value.view)
        vm.stopRun()
    }

    @Test
    fun `leaving the tab shows the first screen on the way back, and going to the background keeps it`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openWriting(Part.FLUTE)
        vm.leaveTab() // the app went to the background, or the tab's lifecycle stopped
        vm.enterTab()
        assertEquals(FluteView.WRITING, vm.state.value.view)
        vm.leftTab() // another tab chosen on the bar or the rail
        vm.leaveTab()
        vm.enterTab()
        assertEquals(FluteView.FIRST, vm.state.value.view)
    }

    @Test
    fun `another tab chosen while Play runs stops it at once, with no part to clear, and the tab's own stop finds nothing`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.togglePlayback()
        runCurrent()
        assertTrue(vm.state.value.isPlaying)
        vm.leftTab() // chosen on the bar or the rail: the tab's own stop (`leaveTab`) comes a frame later
        assertFalse("Play stopped with the tab chosen", vm.state.value.isPlaying)
        assertEquals(listOf("leave"), logger.events("flute.stop").map { it["reason"] })
        assertTrue("no part, nothing to clear", logger.events("flute.part_clear").isEmpty())
        vm.leaveTab()
        assertEquals("the tab's own stop adds no second one", 1, logger.events("flute.stop").size)
    }

    @Test
    fun `another tab chosen while Listen to me runs stops it at once, and the tab's own stop finds nothing`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.startListening()
        runCurrent()
        assertTrue(vm.state.value.isListening)
        vm.leftTab()
        assertFalse("Listen to me stopped with the tab chosen", vm.state.value.isListening)
        assertEquals(listOf("leave"), logger.events("flute.listen_stop").map { it["reason"] })
        vm.leaveTab()
        assertEquals("the tab's own stop adds no second one", 1, logger.events("flute.listen_stop").size)
    }

    // ---- A file goes into the open slot (stage 2 of 2026-12-10, plan Task 6; the old shelf's tests moved here) ----

    /** A file's tune: 3/4 at 88, one sharp, a quarter's pickup. */
    private val fileTune = score(n(67, 4), n(69, 4), n(71, 8), time = TimeSignature.THREE_FOUR, tempo = 88, key = KeySignature(1), pickup = Duration.QUARTER)

    /** [fileTune] comes in from a file, and the model hears it. */
    private fun TestScope.fileComes() = fileComes(Opened.Tune(fileTune))

    @Test
    fun `a tune from a file goes into the open slot at once, and the metronome takes its speed and beat`() = runTest(dispatcher) {
        settings.openBook = 2
        val vm = loaded()
        fileComes()
        assertEquals(fileTune, vm.state.value.score)
        assertEquals(2, vm.state.value.openBook)
        assertEquals(fileTune, store.scores[2])
        assertEquals(fileTune, vm.state.value.shelf[2].score)
        assertEquals("no other book changes", List(Songbook.SIZE) { if (it == 2) fileTune else Score() }, store.scores)
        assertEquals(2, settings.openBook)
        assertEquals(MetronomeConfig(88, TimeSignature.THREE_FOUR), metronome.config.value)
        assertEquals(KeySignature(1) to Duration.QUARTER, vm.state.value.score.key to vm.state.value.score.pickup)
        assertNull("nothing waits", inbox.opened.value)
        val placed = logger.events("flute.file_placed").single()
        assertEquals(listOf(2, false, 3, 1, 4), listOf(placed["book"], placed["replaced"], placed["notes"], placed["key"], placed["pickup"]))
    }

    @Test
    fun `a file writes over what the open slot held and logs replaced`() = runTest(dispatcher) {
        store.scores[1] = score(n(72, 4))
        val vm = loaded(tune)
        fileComes()
        assertEquals(fileTune, store.scores[0])
        assertEquals(fileTune, vm.state.value.score)
        assertEquals("the slot beside it keeps its tune", score(n(72, 4)), store.scores[1])
        assertEquals(true, logger.events("flute.file_placed").single()["replaced"])
        // A second file goes into the same slot in its turn, over the first.
        val other = score(n(72, 16))
        fileComes(Opened.Tune(other))
        assertEquals(other, store.scores[0])
        assertEquals(other, vm.state.value.score)
        assertEquals(listOf(true, true), logger.events("flute.file_placed").map { it["replaced"] })
    }

    /** What the child typed into the open slot counts as a tune replaced (M7 of stage 2: the stored shelf lagged behind it). */
    @Test
    fun `a tune just typed in the open slot is a tune replaced`() = runTest(dispatcher) {
        val vm = loaded()
        vm.openWriting(Part.FLUTE)
        vm.onKeyPressed(0)
        after(500)
        vm.onKeyReleased(0)
        fileComes()
        assertEquals(true, logger.events("flute.file_placed").single()["replaced"])
        assertEquals(fileTune, store.scores[0])
    }

    @Test
    fun `a refusal leaves the open slot as it was and shows its line until dismissed`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openSpeed()
        fileComes(Opened.Refused(Refusal.OFF_THE_FLUTE))
        assertEquals(Refusal.OFF_THE_FLUTE, vm.state.value.refused)
        assertEquals(tune, vm.state.value.score)
        assertEquals(tune, store.scores[0])
        assertEquals(FluteView.FIRST, vm.state.value.view)
        assertTrue(vm.state.value.fileCame)
        assertNull("nothing waits", inbox.opened.value)
        assertTrue(logger.events("flute.file_placed").isEmpty())
        vm.dismissRefused()
        assertNull(vm.state.value.refused)
        // A tune that comes after a refusal takes the refusal's line away.
        fileComes(Opened.Refused(Refusal.TOO_LONG))
        fileComes()
        assertNull(vm.state.value.refused)
        assertEquals(fileTune, vm.state.value.score)
    }

    @Test
    fun `a file ends Play, ends a held key with its length, closes the sticker face writing nothing, and closes writing, the speed panel and the drawer`() = runTest(dispatcher) {
        val vm = loaded(tune)
        // Play stops.
        vm.togglePlayback()
        assertTrue(vm.state.value.isPlaying)
        fileComes(Opened.Tune(tune))
        assertNull(vm.state.value.playing)
        assertEquals("file", logger.events("flute.stop").single()["reason"])

        // A held key ends with the length it reached, before the file takes the slot.
        vm.openWriting(Part.FLUTE)
        vm.onKeyPressed(4)
        after(500)
        fileComes()
        assertNull(vm.state.value.held)
        assertNull(tonePlayer.sounding)
        val note = logger.events("flute.note").single()
        assertEquals(500L, note["heldMs"])
        assertEquals(FluteView.FIRST, vm.state.value.view)
        assertEquals(fileTune, vm.state.value.score)

        // The sticker face closes and writes nothing into the new tune.
        vm.openWriting(Part.FLUTE)
        vm.onStepTapped(0)
        vm.onStickers()
        assertTrue(vm.state.value.stickersOpen)
        fileComes(Opened.Tune(tune))
        assertFalse(vm.state.value.stickersOpen)
        assertEquals(tune, vm.state.value.score)
        assertEquals("file", logger.events("flute.stickers").last()["reason"])
        assertEquals(FluteView.FIRST, vm.state.value.view)

        // The speed panel and the slot drawer close.
        vm.openSpeed()
        fileComes()
        assertEquals(FluteView.FIRST, vm.state.value.view)
        vm.openSlots()
        assertEquals(FluteDrawer.SLOTS, vm.state.value.drawer)
        fileComes(Opened.Tune(tune))
        assertNull(vm.state.value.drawer)
    }

    /**
     * The final review of stage 2 (I1): a screen reader's double tap and switch access act through the semantics, not a
     * finger, so the root's tap watcher never sees them. Every act that changes the screen or starts something takes the
     * line away in the view model; a key does not (the watcher takes it at the lift, so no key moves under a finger).
     */
    @Test
    fun `every act that changes the screen or starts something takes the refusal's line away, and a key does not`() = runTest(dispatcher) {
        val vm = loaded(tune)
        val acts = listOf(
            "the lines" to { vm.openWriting(Part.FLUTE) },
            "the knob" to { vm.openSpeed() },
            "the tune's tab" to { vm.openSlots() },
            "another slot" to { vm.chooseSlot(2) },
            "Play" to { vm.togglePlayback() },
            "Listen to me" to { vm.startListening() },
            "Listen to me, asking for the microphone" to { vm.askingMic() },
        )
        for ((name, act) in acts) {
            fileComes(Opened.Refused(Refusal.OFF_THE_FLUTE))
            act()
            runCurrent()
            assertNull("$name takes the line away", vm.state.value.refused)
        }
        fileComes(Opened.Refused(Refusal.OFF_THE_FLUTE))
        vm.onKeyPressed(60)
        vm.onKeyReleased(60)
        assertEquals("a key leaves it to the watcher", Refusal.OFF_THE_FLUTE, vm.state.value.refused)
    }

    /** The spec's moves: a slot of the drawer opens that book "and the first screen shows it", from writing too (on its side). */
    @Test
    fun `another slot chosen shows the first screen, and the open slot changes nothing`() = runTest(dispatcher) {
        store.scores[2] = score(n(72, 4))
        val vm = loaded(tune)
        vm.openWriting(Part.FLUTE)
        vm.openSlots()
        vm.chooseSlot(0)
        assertEquals("the open slot's tile only closes the drawer", FluteView.WRITING, vm.state.value.view)
        vm.openSlots()
        vm.chooseSlot(2)
        assertEquals(FluteView.FIRST, vm.state.value.view)
        assertEquals(2, vm.state.value.openBook)
    }

    /** The final review of stage 2 (m3): a no to an ask a file came after raises no microphone card over the new tune. */
    @Test
    fun `a no to the microphone after a file came in shows no card`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.askingMic()
        fileComes()
        vm.onMicResult(granted = false)
        assertFalse(vm.state.value.micDenied)
        vm.askingMic()
        vm.onMicResult(granted = false)
        assertTrue("a no to the ask itself shows the card", vm.state.value.micDenied)
    }

    @Test
    fun `a file that starts the app lands in the book that opens with it`() = runTest(dispatcher) {
        settings.openBook = 3
        val gate = CompletableDeferred<Unit>()
        val saved = mutableListOf<Pair<Int, Score>>()
        val books = object : BookStore {
            override suspend fun loadScores(): List<Score> {
                gate.await()
                return List(Songbook.SIZE) { Score() }
            }
            override fun save(index: Int, score: Score) {
                saved += index to score
            }
            override suspend fun saveNow(index: Int, score: Score): Boolean = true.also { save(index, score) }
        }
        inbox.offer(Opened.Tune(fileTune))
        val vm = FluteViewModel(
            settings, books, metronome, tonePlayer, engine, clock, logger, FakeListenRecorder(), inbox,
            FakeMetronomePlayer(), FakeOutputRoute(), dispatcher.scheduler.timeSource, { true },
        ).also { made += it }
        runCurrent()
        assertTrue("nothing is placed before the books are read", saved.isEmpty())
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(3 to fileTune), saved)
        assertEquals(3, vm.state.value.openBook)
        assertEquals(fileTune, vm.state.value.score)
        assertTrue(vm.state.value.fileCame)
    }

    /**
     * The phone's yes to the microphone can come after a file was read (a slow file read while the question was up, the
     * review of 2026-11-27): the yes was for the tune that was there, so it does not listen to the new one (plan call 13).
     */
    @Test
    fun `a yes to the microphone after a file came in does not start Listen to me`() = runTest(dispatcher) {
        val vm = loaded(tune)
        // Asked, and the yes listens.
        vm.askingMic()
        vm.onMicResult(granted = true)
        runCurrent()
        assertTrue(vm.state.value.isListening)
        vm.stopRun()
        val opened = engine.subscriptions

        // Asked, a file came in, then the yes: nothing listens.
        vm.askingMic()
        fileComes()
        vm.onMicResult(granted = true)
        runCurrent()
        assertFalse(vm.state.value.isListening)
        assertEquals("the microphone stays closed", opened, engine.subscriptions)
        assertEquals(1, logger.events("flute.listen").size)

        // A yes nobody asked for listens to nothing either; Listen to me tapped again listens as ever.
        vm.onMicResult(granted = true)
        runCurrent()
        assertFalse(vm.state.value.isListening)
        vm.startListening()
        runCurrent()
        assertTrue(vm.state.value.isListening)
        vm.stopRun()
    }

    /** Another tab chosen takes the microphone card away with the drawer and the refusal's line (the review of 2026-12-22): it stood over the first screen on the way back. */
    @Test
    fun `another tab chosen takes the microphone card away`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.askingMic()
        vm.onMicResult(granted = false, canAskAgain = false)
        assertTrue(vm.state.value.micDenied)
        vm.leftTab()
        assertFalse("the card stood over the first screen on the way back", vm.state.value.micDenied)
        assertTrue("the phone still will not ask again", vm.state.value.micBlocked)
    }

    /** The card's Settings is the way to allow the microphone once the phone will not ask: allowed there, the card is gone as the screen comes back (the same review). */
    @Test
    fun `the microphone allowed in Settings takes the card away as the screen comes back`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.askingMic()
        vm.onMicResult(granted = false, canAskAgain = false)
        vm.leaveTab() // off to the phone's Settings
        vm.enterTab(micGranted = false)
        assertTrue("not allowed there: the card stays", vm.state.value.micDenied)
        vm.leaveTab()
        vm.enterTab(micGranted = true)
        assertFalse("allowed there, the card still stood over the tune", vm.state.value.micDenied)
        assertFalse(vm.state.value.micBlocked)
        runCurrent()
        assertFalse("and the tune is not listened to by itself", vm.state.value.isListening)
    }

    @Test
    fun `a no to the microphone forgets the ask`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.askingMic()
        vm.onMicResult(granted = false)
        assertTrue(vm.state.value.micDenied)
        vm.dismissMic()
        vm.onMicResult(granted = true)
        runCurrent()
        assertFalse(vm.state.value.isListening)
    }

    @Test
    fun `a file on another tab is placed and fileCame holds until fileSeen`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.leftTab()
        vm.leaveTab()
        fileComes()
        assertEquals(fileTune, store.scores[0])
        assertTrue(vm.state.value.fileCame)
        vm.enterTab()
        assertTrue("it holds until the frame has shown the flute tab", vm.state.value.fileCame)
        vm.fileSeen()
        assertFalse(vm.state.value.fileCame)
        assertEquals(FluteView.FIRST, vm.state.value.view)
    }

    @Test
    fun `a placed file is not placed again by the next model`() = runTest(dispatcher) {
        loaded(tune)
        fileComes()
        viewModel().also { runCurrent() }
        assertEquals(1, logger.events("flute.file_placed").size)
    }

    @Test
    fun `the slot drawer opens, a slot opens its book and closes it, closing it changes nothing, the open slot logs shelf_close`() = runTest(dispatcher) {
        store.scores[2] = score(n(72, 4))
        val vm = loaded(tune)
        vm.openSlots()
        assertEquals(FluteDrawer.SLOTS, vm.state.value.drawer)
        assertEquals(0, logger.events("flute.shelf_open").single()["book"])

        vm.chooseSlot(2)
        assertNull(vm.state.value.drawer)
        assertEquals(2, vm.state.value.openBook)
        assertEquals(score(n(72, 4)), vm.state.value.score)
        assertEquals(listOf(0 to 2), logger.events("flute.book_open").map { it["from"] to it["to"] })

        vm.openSlots()
        vm.dismissDrawer()
        assertNull(vm.state.value.drawer)
        assertEquals(2, vm.state.value.openBook)
        assertEquals(listOf(2), logger.events("flute.shelf_close").map { it["book"] })

        vm.openSlots()
        vm.chooseSlot(2)
        assertNull(vm.state.value.drawer)
        assertEquals(listOf(2, 2), logger.events("flute.shelf_close").map { it["book"] })
        assertEquals("the open slot opens nothing", 1, logger.events("flute.book_open").size)
    }

    @Test
    fun `the slot drawer ends Play and drops a waiting sign as the book button did`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.togglePlayback()
        vm.openSlots()
        assertFalse(vm.state.value.isPlaying)
        assertEquals("book", logger.events("flute.stop").single()["reason"])
    }

    @Test
    fun `another tab chosen closes the drawer and the refusal's line`() = runTest(dispatcher) {
        val vm = loaded(tune)
        fileComes(Opened.Refused(Refusal.NOT_A_TUNE))
        vm.openSlots()
        vm.leftTab()
        assertNull(vm.state.value.drawer)
        assertNull(vm.state.value.refused)
    }

    @Test
    fun `a file that comes in shows the first screen, so no panel comes back after it`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openSpeed()
        fileComes(Opened.Tune(score(n(67, 4))))
        assertEquals(FluteView.FIRST, vm.state.value.view)
        vm.openWriting(Part.FLUTE)
        assertEquals(FluteView.WRITING, vm.state.value.view)
        fileComes(Opened.Tune(score(n(69, 4))))
        assertEquals(FluteView.FIRST, vm.state.value.view)
    }

    // ---- The Load drawer (stage 6, the last run of 2026-12-11) ----

    @Test
    fun `the tab's folder opens the Load drawer and logs it`() = runTest(dispatcher) {
        settings.openBook = 3
        val vm = loaded(tune)
        vm.openLoad()
        assertEquals(FluteDrawer.LOAD, vm.state.value.drawer)
        assertEquals(3, logger.events("flute.load_open").single()["book"])
        assertTrue("not the slot drawer's line", logger.events("flute.shelf_open").isEmpty())
    }

    @Test
    fun `a pick closes the Load drawer and logs which`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openLoad()
        // It answers that it acted, so the screen opens the browser or the picker only then (the final review, Minor 1).
        assertEquals(true, vm.pickLoad(LoadPick.WEB))
        assertNull(vm.state.value.drawer)
        vm.openLoad()
        assertEquals(true, vm.pickLoad(LoadPick.FILE))
        assertNull(vm.state.value.drawer)
        assertEquals(listOf("web", "file"), logger.events("flute.load_pick").map { it["which"] })
        assertEquals("the slot and the tune as they were", tune, vm.state.value.score)
        assertEquals(0, vm.state.value.openBook)
    }

    @Test
    fun `a pick with no Load drawer open does nothing`() = runTest(dispatcher) {
        val vm = loaded(tune)
        val before = vm.state.value
        // A second tap in the same frame, after the first closed the drawer: it says it did nothing, so nothing opens.
        assertEquals(false, vm.pickLoad(LoadPick.WEB))
        assertEquals(before, vm.state.value)
        vm.openSlots()
        assertEquals(false, vm.pickLoad(LoadPick.FILE))
        assertEquals("the slot drawer stays", FluteDrawer.SLOTS, vm.state.value.drawer)
        assertTrue(logger.events("flute.load_pick").isEmpty())
    }

    @Test
    fun `Back on the Load drawer closes it and logs load_close, not shelf_close`() = runTest(dispatcher) {
        settings.openBook = 2
        val vm = loaded(tune)
        vm.openLoad()
        vm.dismissDrawer()
        assertNull(vm.state.value.drawer)
        assertEquals(2, logger.events("flute.load_close").single()["book"])
        assertTrue(logger.events("flute.shelf_close").isEmpty())
        // The slot drawer's Back still logs its own.
        vm.openSlots()
        vm.dismissDrawer()
        assertEquals(listOf(2), logger.events("flute.shelf_close").map { it["book"] })
        assertEquals(1, logger.events("flute.load_close").size)
    }

    @Test
    fun `another tab chosen and a file that comes close the Load drawer`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openLoad()
        assertEquals(FluteDrawer.LOAD, vm.state.value.drawer)
        vm.leftTab()
        assertNull(vm.state.value.drawer)
        vm.openLoad()
        assertEquals(FluteDrawer.LOAD, vm.state.value.drawer)
        fileComes()
        assertNull(vm.state.value.drawer)
        assertEquals(fileTune, vm.state.value.score)
    }

    // ---- The Load drawer's two ways out (Task 21; the plan's review focus 1 and 3) ----

    @Test
    fun `a file pick with no file changes nothing`() = runTest(dispatcher) {
        val vm = loaded(tune)
        val before = vm.state.value
        vm.openLoad()
        vm.pickLoad(LoadPick.FILE)
        // The picker covers the app, which goes to the background and comes back with nothing (onStop, onStart).
        vm.leaveTab()
        vm.enterTab()
        runCurrent()
        // The picker backed out of: no file comes, and everything is as it was but the drawer, closed.
        assertEquals(before, vm.state.value)
        assertEquals(tune, store.scores[0])
        assertTrue(logger.events("flute.file_placed").isEmpty())
    }

    /**
     * The picker or the browser covers the app, which goes to the background (`leaveTab` on onStop) and comes back
     * (`enterTab` on onStart) before the file is read (the final review, Important 2: `leftTab` is another tab chosen).
     */
    @Test
    fun `a file that comes after the app went to the background lands in the slot open when the folder was tapped`() = runTest(dispatcher) {
        settings.openBook = 4
        val vm = loaded()
        vm.openLoad()
        vm.pickLoad(LoadPick.FILE)
        vm.leaveTab()
        vm.enterTab()
        fileComes()
        assertEquals(4, vm.state.value.openBook)
        assertEquals(fileTune, store.scores[4])
        assertEquals(fileTune, vm.state.value.score)
        assertEquals(4, logger.events("flute.file_placed").single()["book"])
    }

    @Test
    fun `no browser - library_open opened=false and the drawer closed`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openLoad()
        vm.pickLoad(LoadPick.WEB)
        vm.logLibraryOpen(opened = false)
        assertNull(vm.state.value.drawer)
        assertEquals(listOf(false), logger.events("flute.library_open").map { it["opened"] })
        assertEquals(listOf("web"), logger.events("flute.load_pick").map { it["which"] })
    }
}
