// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Dropped
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Face
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Stuck
import hr.bertlab.fluteassistant.domain.score.Articulation.ACCENT
import hr.bertlab.fluteassistant.domain.score.Articulation.STACCATO
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sticker key's rules (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The keys"): where a sticker goes, what it
 * does to the marks there, and what opens and closes the second face. The face is the writer's state.
 */
class StickersTest {
    private fun writer(vararg items: LineItem) = ScoreWriter(score(*items))

    private fun ScoreWriter.key(midi: Int): Int {
        chooseOctave(Math.floorDiv(midi - 60, 12) + 1)
        return NoteSpelling.letterOf(midi)
    }

    /** Opens the face and taps [sticker]. */
    private fun ScoreWriter.put(sticker: Sticker): Stuck? {
        assertTrue(stickers().open)
        return stick(sticker)
    }

    // Placing.

    @Test
    fun `a sticker goes on the chosen step, else the last step`() {
        // Spec: "A tap on a sticker puts it on the chosen step, or with none chosen on the last step".
        val writer = writer(n(60, 4), n(62, 4), n(64, 4))
        assertEquals(Stuck(2, MarkKind.STACCATO, on = true), writer.put(Sticker.STACCATO))
        assertEquals(Marks(setOf(STACCATO)), writer.tune[2].marks)
        writer.choose(0)
        assertEquals(Stuck(0, MarkKind.ACCENT, on = true), writer.put(Sticker.ACCENT))
        assertEquals(Marks(setOf(ACCENT)), writer.tune[0].marks)
        assertEquals(Marks.NONE, writer.tune[1].marks)
    }

    @Test
    fun `a sticker after a breath goes on the item before it`() {
        // Spec ("What a tune holds"): a breath carries no marks; the last step is then the item before it.
        val writer = writer(n(60, 4), n(62, 4), Breath)
        assertEquals(1, writer.stickerTarget())
        assertEquals(Stuck(1, MarkKind.FERMATA, on = true), writer.put(Sticker.FERMATA))
        assertTrue(writer.tune[1].marks.fermata)
        assertEquals(Breath, writer.tune[2])
    }

    @Test
    fun `the same sticker again takes it off`() {
        // Spec: "The same sticker on a step that has it takes it off".
        val writer = writer(n(60, 4), n(62, 4))
        val before = writer.tune
        writer.put(Sticker.TENUTO)
        assertEquals(Stuck(1, MarkKind.TENUTO, on = false), writer.put(Sticker.TENUTO))
        assertEquals(before, writer.tune)
        writer.put(Sticker.FERMATA)
        assertEquals(Stuck(1, MarkKind.FERMATA, on = false), writer.put(Sticker.FERMATA))
        assertEquals(before, writer.tune)
    }

    @Test
    fun `a second loudness replaces the first`() {
        // Spec: "a second loudness mark replaces the first".
        val writer = writer(n(60, 4))
        writer.put(Sticker.P)
        assertEquals(Stuck(0, MarkKind.F, on = true), writer.put(Sticker.F))
        assertEquals(Marks(loudness = Loudness.F), writer.tune[0].marks)
        assertEquals(Stuck(0, MarkKind.F, on = false), writer.put(Sticker.F))
        assertEquals(Marks.NONE, writer.tune[0].marks)
    }

    @Test
    fun `the hairpin goes crescendo diminuendo off`() {
        // Spec: "the hairpin goes crescendo, then diminuendo, then off".
        val writer = writer(n(60, 4), n(62, 4).copy(marks = Marks(loudness = Loudness.MP)))
        assertEquals(Stuck(1, MarkKind.CRESCENDO, on = true), writer.put(Sticker.HAIRPIN))
        assertEquals(Marks(loudness = Loudness.MP, hairpin = Hairpin.CRESCENDO), writer.tune[1].marks)
        assertEquals(Stuck(1, MarkKind.DIMINUENDO, on = true), writer.put(Sticker.HAIRPIN))
        assertEquals(Marks(loudness = Loudness.MP, hairpin = Hairpin.DIMINUENDO), writer.tune[1].marks)
        assertEquals(Stuck(1, MarkKind.DIMINUENDO, on = false), writer.put(Sticker.HAIRPIN))
        assertEquals(Marks(loudness = Loudness.MP), writer.tune[1].marks)
    }

    @Test
    fun `staccato accent and tenuto write nothing on a rest`() {
        // Spec: "On a rest, staccato, accent and tenuto are off (grey) and write nothing; the fermata and loud and soft work".
        val writer = writer(n(60, 4), s(4))
        val before = writer.score
        assertTrue(writer.stickers().open)
        for (sticker in listOf(Sticker.STACCATO, Sticker.ACCENT, Sticker.TENUTO)) {
            assertFalse(sticker.name, writer.canStick(sticker))
            assertNull(sticker.name, writer.stick(sticker))
            assertSame(before, writer.score)
            assertNull(Stickers.applied(Marks.NONE, sticker, rest = true))
        }
        assertTrue(writer.stickersOpen) // a grey key closes nothing
        assertTrue(writer.canStick(Sticker.FERMATA))
        assertEquals(Stuck(1, MarkKind.FERMATA, on = true), writer.stick(Sticker.FERMATA))
        assertEquals(Stuck(1, MarkKind.PP, on = true), writer.put(Sticker.PP))
        assertEquals(Stuck(1, MarkKind.CRESCENDO, on = true), writer.put(Sticker.HAIRPIN))
        assertEquals(s(4).copy(marks = Marks(fermata = true, loudness = Loudness.PP, hairpin = Hairpin.CRESCENDO)), writer.tune[1])
    }

    @Test
    fun `a sticker closes the face and lets the choice go`() {
        // Spec: "the keyboard is letters again, the choice let go".
        val writer = writer(n(60, 4), n(62, 4), n(64, 4))
        writer.choose(1)
        writer.put(Sticker.MF)
        assertFalse(writer.stickersOpen)
        assertNull(writer.selected)
        // It ends the rejoin window: the same key pressed at once is a new note.
        val key = writer.key(67)
        writer.press(key, 0)
        writer.release(10)
        writer.put(Sticker.ACCENT)
        assertNull(writer.press(key, 20)?.rejoinGapMs)
        assertEquals(5, writer.tune.size)
    }

    // What the face drops and what closes it.

    @Test
    fun `opening the face drops a waiting join and a waiting sign`() {
        // Spec: "opening the face drops a waiting ♯♭ or ⌒ (one waits at a time)".
        val writer = writer(n(60, 4))
        assertTrue(writer.join())
        assertEquals(Face(open = true, dropped = Dropped(join = true)), writer.stickers())
        assertFalse(writer.joinWaiting)
        assertEquals(Face(open = false, dropped = Dropped()), writer.stickers()) // a second tap closes it
        assertTrue(writer.sign())
        assertEquals(Face(open = true, dropped = Dropped(sign = true)), writer.stickers())
        assertFalse(writer.signWaiting)
    }

    @Test
    fun `with the face open join sign rest breath and erase only close it`() {
        // Spec: "What closes the face, writing nothing: … 🧽 (erasing nothing, as with a waiting ♯♭), ♯♭, ⌒, 💤, 😮‍💨".
        val closers: List<Pair<String, (ScoreWriter) -> Dropped?>> = listOf(
            "join" to { w -> assertFalse(w.join()); null },
            "sign" to { w -> assertFalse(w.sign()); null },
            "rest" to { w -> w.press(null, 0)?.dropped },
            "breath" to { w -> w.breath().also { assertFalse(it.added) }.dropped },
            "erase" to { w -> w.erase().also { assertFalse(it.erased) }.dropped },
        )
        for ((name, close) in closers) {
            for (chosen in listOf(null, 1)) {
                val writer = writer(n(60, 4), n(62, 4), s(4))
                chosen?.let { writer.choose(it) }
                val before = writer.score
                assertTrue(name, writer.stickers().open)
                val dropped = close(writer)
                if (dropped != null) assertEquals(name, Dropped(stickers = true), dropped)
                assertFalse(name, writer.stickersOpen)
                assertSame(name, before, writer.score)
                assertFalse(name, writer.joinWaiting)
                assertFalse(name, writer.signWaiting)
                assertNull(name, writer.held)
                assertEquals(name, chosen, writer.selected)
            }
        }
    }

    @Test
    fun `a tapped step closes the face`() {
        // Spec: "a step tapped on the staff (it is chosen as always)"; since the user's C (2026-12-12) a tap puts the
        // caret after it and a second tap chooses it.
        val writer = writer(n(60, 4), n(62, 4))
        writer.stickers()
        assertTrue(writer.tapStep(0))
        assertFalse(writer.stickersOpen)
    }

    // The final review of 2026-12-09: the face never outlives a change of target. A tap beside the notes lets the chosen
    // step go, so the face, open on it, closes, as a tapped step closes it; with no step chosen the tap changes nothing.
    @Test
    fun `letting the chosen step go closes the face`() {
        val writer = writer(n(60, 4), n(62, 4))
        writer.choose(0)
        writer.stickers()
        assertTrue(writer.unselect())
        assertFalse(writer.stickersOpen)
        writer.stickers()
        assertFalse("nothing chosen: nothing to let go", writer.unselect())
        assertTrue(writer.stickersOpen)
    }

    @Test
    fun `dropWaiting closes the face`() {
        // Spec: Play, Listen to me, the book, the speed panel, 🎹 and leaving the tab close it: what drops a waiting ♯♭.
        val writer = writer(n(60, 4))
        writer.stickers()
        assertEquals(Dropped(stickers = true), writer.dropWaiting())
        assertFalse(writer.stickersOpen)
        assertEquals(Dropped(), writer.dropWaiting())
    }

    @Test
    fun `another book closes the face`() {
        val writer = writer(n(60, 4))
        writer.stickers()
        writer.open(score(n(62, 4)))
        assertFalse(writer.stickersOpen)
    }

    @Test
    fun `the face opens on the group used last`() {
        // Spec: "The face opens on the group used last … never stored; at the app's start, On a note".
        val writer = writer(n(60, 4))
        assertEquals(StickerGroup.NOTE, writer.group)
        writer.stickers()
        assertTrue(writer.chooseGroup(StickerGroup.LOUD))
        assertFalse(writer.chooseGroup(StickerGroup.LOUD))
        writer.stickers()
        assertFalse(writer.chooseGroup(StickerGroup.NOTE)) // no group is chosen with the face closed
        writer.open(score(n(64, 4)))
        writer.stickers()
        assertEquals(StickerGroup.LOUD, writer.group)
        writer.stick(Sticker.P)
        assertEquals(StickerGroup.LOUD, writer.group)
    }

    @Test
    fun `no letter key is taken while the face is open`() {
        // Spec: "A letter key while the face is open shows no letter, so it cannot be pressed".
        val writer = writer(n(60, 4))
        val before = writer.score
        writer.stickers()
        for (octave in 1..4) {
            writer.chooseOctave(octave)
            for (key in 0..6) {
                assertFalse(writer.takes(key, 0))
                assertNull(writer.press(key, 0))
            }
        }
        assertTrue(writer.stickersOpen)
        assertSame(before, writer.score)
        assertNull(writer.held)
    }

    // Edges.

    @Test
    fun `the key is off on an empty tune and on a chosen breath`() {
        // Spec: "Off (a grey key) with no step to put a sticker on".
        val empty = ScoreWriter()
        assertNull(empty.stickerTarget())
        assertEquals(Face(open = false, dropped = Dropped()), empty.stickers())
        assertFalse(empty.canStick(Sticker.FERMATA))
        val writer = writer(n(60, 4), Breath, n(62, 4))
        writer.choose(1)
        assertNull(writer.stickerTarget())
        assertFalse(writer.stickers().open)
        assertFalse(writer.canStick(Sticker.P))
        assertNull(writer.stick(Sticker.P))
    }

    @Test
    fun `a sticker at the cap still writes`() {
        val writer = writer(*Array(ScoreWriter.MAX_ITEMS) { n(60 + it % 2, 1) })
        assertEquals(Stuck(ScoreWriter.MAX_ITEMS - 1, MarkKind.ACCENT, on = true), writer.put(Sticker.ACCENT))
        assertEquals(ScoreWriter.MAX_ITEMS, writer.tune.size)
        assertEquals(Marks(setOf(ACCENT)), writer.tune.last().marks)
    }

    @Test
    fun `stickers refused while a key is held`() {
        val writer = writer(n(60, 4))
        writer.press(writer.key(62), 0)
        assertTrue(writer.join())
        assertEquals(Face(open = false, dropped = Dropped()), writer.stickers())
        assertFalse(writer.stickersOpen)
        assertTrue(writer.joinWaiting) // no change
    }

    @Test
    fun `erasing a step takes its marks and its hairpin`() {
        // Spec: "🧽 takes a step with its marks; a hairpin that started there goes with it".
        val marked = Marks(setOf(STACCATO), loudness = Loudness.P, hairpin = Hairpin.CRESCENDO)
        val chosen = writer(n(60, 4), n(62, 4).copy(marks = marked), n(64, 4))
        chosen.choose(1)
        assertTrue(chosen.erase().erased)
        assertEquals(listOf(n(60, 4), n(64, 4)), chosen.tune)
        val last = writer(n(60, 4), n(62, 4).copy(marks = marked))
        assertTrue(last.erase().erased)
        assertEquals(listOf(n(60, 4)), last.tune)
    }

    @Test
    fun `a sticker on a tied note acts on the whole note`() {
        // A note over a bar line is one step: its accent goes on the first head, its fermata on the last (Marks.onPiece).
        val writer = writer(n(60, 4), n(62, 20))
        assertEquals(Stuck(1, MarkKind.ACCENT, on = true), writer.put(Sticker.ACCENT))
        assertEquals(Stuck(1, MarkKind.FERMATA, on = true), writer.put(Sticker.FERMATA))
        assertEquals(listOf(n(60, 4), n(62, 20).copy(marks = Marks(setOf(ACCENT), fermata = true))), writer.tune)
        val heads = writer.score.measures.flatMap { it.notes }.filterIsInstance<Pitched>()
        assertEquals(listOf(Marks.NONE, Marks(setOf(ACCENT)), Marks(fermata = true)), heads.map { it.marks })
    }
}
