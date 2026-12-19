// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.Sticker
import hr.bertlab.fluteassistant.domain.edit.StickerGroup
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sticker key in the view model (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The keys"; plan Task 7): the
 * face opens and closes, a sticker is written and saved, everything that takes the tab closes the face, and each is logged.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FluteStickersTest : FluteVmTestBase() {

    private val tune = score(n(60, 4), n(62, 4), s(4), n(64, 4))

    @Test
    fun `a sticker is written on the last step and saved, and the face closes`() = runTest(dispatcher) {
        val vm = loaded(tune)
        assertTrue(vm.state.value.stickerKeyOn)
        vm.onStickers()
        assertTrue(vm.state.value.stickersOpen)
        vm.onSticker(Sticker.STACCATO)
        assertFalse(vm.state.value.stickersOpen)
        val last = vm.state.value.score.line.items.last()
        assertEquals(Marks(setOf(Articulation.STACCATO)), last.marks)
        assertEquals("stored", vm.state.value.score.line.items, store.scores[0].line.items)
    }

    @Test
    fun `a sticker goes on the chosen step and lets the choice go`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.choose(1)
        vm.onStickers()
        assertTrue(vm.state.value.stickersOpen)
        assertEquals("the face keeps the choice: it names the step", 1, vm.state.value.selected)
        vm.onSticker(Sticker.F)
        assertEquals(Loudness.F, vm.state.value.score.line.items[1].marks.loudness)
        assertNull(vm.state.value.selected)
        val select = logger.events("flute.select").last()
        assertNull(select["index"])
        assertEquals("sticker", select["reason"])
    }

    @Test
    fun `opening the face ends a held key and silences a tapped note`() = runTest(dispatcher) {
        val vm = loaded(Score())
        vm.onKeyPressed(0)
        after(500)
        assertTrue(tonePlayer.sounding != null)
        vm.onStickers()
        assertNull(vm.state.value.held)
        assertNull(tonePlayer.sounding)
        assertEquals(1, vm.state.value.score.line.items.size)
        assertTrue("the note just written is the target", vm.state.value.stickersOpen)

        val tapped = loaded(tune)
        tapped.onStepTapped(0)
        assertTrue(tonePlayer.sounding != null)
        tapped.onStickers()
        assertNull(tonePlayer.sounding)
        assertTrue(tapped.state.value.stickersOpen)
    }

    @Test
    fun `the sticker key stops a running tune`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.togglePlayback()
        runCurrent()
        assertTrue(vm.state.value.isPlaying)
        vm.onStickers()
        assertFalse(vm.state.value.isPlaying)
        assertEquals("key", logger.events("flute.stop").last()["reason"])
        assertTrue(vm.state.value.stickersOpen)
    }

    @Test
    fun `play, listen, a book, the speed panel, the part and leaving close the face`() = runTest(dispatcher) {
        store.scores[1] = tune
        // The file first: the models of the loop's earlier turns still listen to the one inbox (the app has one model), and the
        // first to hear a file takes it out of the inbox (since 2026-12-10 a file goes into the open slot at once).
        val closers: List<Pair<String, (FluteViewModel) -> Unit>> = listOf(
            "file" to { inbox.offer(Opened.Tune(tune)) },
            "play" to { it.togglePlayback() },
            "listen" to { it.startListening() },
            "book" to { it.openBook(1) },
            "speed" to { it.openSpeed() },
            "part" to { it.onPart(Part.PIANO) },
            "leave" to { it.leaveTab() },
        )
        for ((reason, close) in closers) {
            val vm = loaded(tune)
            vm.onStickers()
            assertTrue(reason, vm.state.value.stickersOpen)
            close(vm)
            runCurrent()
            assertFalse(reason, vm.state.value.stickersOpen)
            val line = logger.events("flute.stickers").last()
            assertEquals(reason, false, line["open"])
            assertEquals(reason, reason, line["reason"])
            vm.leaveTab()
        }
    }

    @Test
    fun `a tap beside the notes lets the chosen step go and closes the face`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.onStepTapped(1)
        vm.onStickers()
        vm.onStageTapped()
        assertFalse(vm.state.value.stickersOpen)
        assertNull(vm.state.value.selected)
        val line = logger.events("flute.stickers").last()
        assertEquals(false, line["open"])
        assertEquals("select", line["reason"])
        assertEquals(tune.line.items, vm.state.value.score.line.items)
    }

    @Test
    fun `the keys close the face and write nothing`() = runTest(dispatcher) {
        val closers: List<Pair<String, (FluteViewModel) -> Unit>> = listOf(
            "join" to { it.onJoin() },
            "sign" to { it.onSign() },
            "rest" to { it.onRestPressed() },
            "breath" to { it.onBreath() },
            "erase" to { it.eraseLast(Part.FLUTE) },
        )
        for ((reason, close) in closers) {
            val vm = loaded(tune)
            vm.onStickers()
            close(vm)
            after(1_000)
            vm.onRestReleased()
            assertFalse(reason, vm.state.value.stickersOpen)
            assertNull(reason, vm.state.value.held)
            assertFalse(reason, vm.state.value.joinWaiting)
            assertFalse(reason, vm.state.value.signWaiting)
            assertEquals(reason, tune, vm.state.value.score)
            assertEquals(reason, tune, store.scores[0])
            assertEquals(reason, reason, logger.events("flute.stickers").last()["reason"])
        }
        assertTrue("only closing, no join or sign line", logger.events("flute.join").isEmpty() && logger.events("flute.sign").isEmpty())
    }

    @Test
    fun `a sponge press that closes the face erases nothing and ends its hold, as after a waiting join or sign`() = runTest(dispatcher) {
        // Since 2026-12-10 (the user's yes to the review): a hold whose press only cancelled goes no further, and the
        // next press erases. Before, its first repeat erased, and each erase was saved with no undo.
        val waits = listOf<Pair<String, (FluteViewModel) -> Unit>>(
            "the face" to { it.onStickers() },
            "a join" to { it.onJoin() },
            "a sign" to { it.onSign() },
        )
        for ((what, wait) in waits) {
            val vm = loaded(tune)
            wait(vm)
            assertFalse("$what: the press only cancelled, so its hold stops", vm.eraseLast(Part.FLUTE))
            assertEquals(what, tune, vm.state.value.score)
            assertTrue("$what: the next press erases", vm.eraseLast(Part.FLUTE))
            assertEquals(what, 3, vm.state.value.score.line.items.size)
            assertTrue("$what: a hold of it repeats", vm.eraseLast(Part.FLUTE))
        }
    }

    @Test
    fun `opening the face drops a waiting join and sign, logged with reason stickers`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.onJoin()
        vm.onSign()
        assertTrue(vm.state.value.joinWaiting && vm.state.value.signWaiting)
        vm.onStickers()
        assertTrue(vm.state.value.stickersOpen)
        assertFalse(vm.state.value.joinWaiting)
        assertFalse(vm.state.value.signWaiting)
        assertEquals("stickers", logger.events("flute.join_cancel").single()["reason"])
        assertEquals("stickers", logger.events("flute.sign_cancel").single()["reason"])
    }

    @Test
    fun `a step tapped closes the face, and a second tap chooses it`() = runTest(dispatcher) {
        // One tap chose it until the user's C (2026-12-12); the first tap now puts the caret after it.
        val vm = loaded(tune)
        vm.onStickers()
        vm.onStepTapped(1)
        assertFalse(vm.state.value.stickersOpen)
        assertNull(vm.state.value.selected)
        assertEquals(2, vm.state.value.caret)
        assertEquals("select", logger.events("flute.stickers").last()["reason"])
        vm.onStepTapped(1)
        assertEquals(1, vm.state.value.selected)
    }

    @Test
    fun `stickers log open group and reason`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.onStickers()
        vm.onStickerGroup(StickerGroup.LOUD)
        vm.onStickerGroup(StickerGroup.LOUD) // the one shown: nothing
        vm.onStickers()
        val lines = logger.events("flute.stickers")
        assertEquals(3, lines.size)
        assertEquals(listOf(true, true, false), lines.map { it["open"] })
        assertEquals(listOf("note", "loud", "loud"), lines.map { it["group"] })
        assertEquals(listOf("key", "group", "key"), lines.map { it["reason"] })
    }

    @Test
    fun `a mark logs step kind and on`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.onStickers()
        vm.onSticker(Sticker.F)
        vm.onStickers()
        vm.onSticker(Sticker.F)
        vm.onStickers()
        vm.onSticker(Sticker.HAIRPIN)
        vm.onStickers()
        vm.onSticker(Sticker.HAIRPIN)
        vm.onStickers()
        vm.onSticker(Sticker.HAIRPIN)
        val marks = logger.events("flute.mark")
        assertEquals(List(5) { 3 }, marks.map { it["step"] })
        assertEquals(listOf("f", "f", "crescendo", "diminuendo", "diminuendo"), marks.map { it["kind"] })
        assertEquals(listOf(true, false, true, true, false), marks.map { it["on"] })
        assertEquals("sticker", logger.events("flute.stickers").last()["reason"])
        assertEquals(false, logger.events("flute.stickers").last()["open"])
    }

    @Test
    fun `a sticker that writes nothing is off and does nothing`() = runTest(dispatcher) {
        val vm = loaded(score(n(60, 4), s(4)))
        vm.onStickers()
        assertEquals(setOf(Sticker.STACCATO, Sticker.ACCENT, Sticker.TENUTO), vm.state.value.stickersOff)
        vm.onSticker(Sticker.STACCATO)
        assertTrue(vm.state.value.stickersOpen)
        assertTrue(logger.events("flute.mark").isEmpty())
        vm.onSticker(Sticker.FERMATA)
        assertTrue(vm.state.value.score.line.items.last().marks.fermata)
    }

    @Test
    fun `the key is off with nothing to stick on, after a book too`() = runTest(dispatcher) {
        store.scores[1] = Score()
        val vm = loaded(tune)
        assertTrue(vm.state.value.stickerKeyOn)
        vm.openBook(1)
        runCurrent()
        assertFalse(vm.state.value.stickerKeyOn)
        vm.onStickers()
        assertFalse(vm.state.value.stickersOpen)
        assertTrue(logger.events("flute.stickers").isEmpty())
    }

    @Test
    fun `the face is not stored and opens on the last group after a book`() = runTest(dispatcher) {
        store.scores[1] = tune
        val vm = loaded(tune)
        vm.onStickers()
        vm.onStickerGroup(StickerGroup.LOUD)
        vm.openBook(1)
        runCurrent()
        assertFalse(vm.state.value.stickersOpen)
        assertEquals("nothing written to the book left", tune.line.items, store.scores[0].line.items)
        vm.onStickers()
        assertEquals(StickerGroup.LOUD, vm.state.value.stickerGroup)
        val fresh = loaded(tune)
        assertFalse(fresh.state.value.stickersOpen)
        fresh.onStickers()
        assertEquals(StickerGroup.NOTE, fresh.state.value.stickerGroup)
    }

    @Test
    fun `the face open as Play starts plays nothing it would not have`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.togglePlayback()
        after(20_000)
        val plain = tonePlayer.moments.toList()
        assertTrue(plain.isNotEmpty())
        tonePlayer.moments.clear()
        vm.onStickers()
        vm.togglePlayback()
        after(20_000)
        assertEquals(plain, tonePlayer.moments.toList())
        assertEquals(tune, vm.state.value.score)
    }

    @Test
    fun `play logs its holds only when there is one`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.togglePlayback()
        assertNull(logger.events("flute.play").single()["holds"])
        vm.togglePlayback()
        vm.onStickers()
        vm.onSticker(Sticker.FERMATA)
        vm.togglePlayback()
        assertEquals(1, logger.events("flute.play").last()["holds"])
        vm.togglePlayback()
    }

    @Test
    fun `with the piano chosen the sticker key does nothing`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.onPart(Part.PIANO)
        vm.onStickers()
        assertFalse(vm.state.value.stickersOpen)
    }
}
