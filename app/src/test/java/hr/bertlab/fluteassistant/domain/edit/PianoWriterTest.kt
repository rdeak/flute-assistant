// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.edit.HoldLength.EIGHTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.edit.HoldLength.WHOLE
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Dropped
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Erase
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.Hand.LOWER
import hr.bertlab.fluteassistant.domain.score.Hand.UPPER
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoStep
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * The piano's keys add notes (spec `2026-12-08-flute-piano-design.md`, "Writing it (stage 2)"; plan
 * `2026-12-09-flute-piano-write-it.md`, Task 2): the flute's rules for a hold, a bounce, the rest key and the cap. Since
 * 2026-12-15 (spec `2026-12-15-piano-caret-design.md`, "Keys on the piano") they write at the caret, and every note struck
 * from the change on moves by the time it added or took. Times in the piano's ticks, 48 to the quarter.
 */
class PianoWriterTest {

    private val writer = ScoreWriter()
    private val piano = PianoWriter(writer)

    /** How long a key is held to write [length] at the writing pace, as `ScoreWriterTest` holds one. */
    private fun hold(length: HoldLength): Long = Playback.durationMs(length.duration, ScoreWriter.WRITING_PULSE)

    private val quarter = hold(QUARTER)

    private fun key(midi: Int, hand: Hand, start: Int, length: Int) = PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(length), hand)

    /** Presses the letter [letter] (0 = C to 6 = B; null: the rest key) at [at], holds it for [heldMs] and lets go. */
    private fun PianoWriter.tap(letter: Int?, at: Long, heldMs: Long) {
        press(letter, at)
        release(at + heldMs)
    }

    private fun writerOf(part: PianoPart) = PianoWriter(ScoreWriter(Score(piano = part)))

    @Test
    fun `the same presses and releases make the flute's lengths`() {
        var bounces = 0
        var restsAdded = 0
        var overHeld = 0
        repeat(300) { seed ->
            val random = Random(seed)
            val flute = ScoreWriter()
            val piano = PianoWriter(ScoreWriter())
            var now = 0L
            var holding = false
            var last: Int? = null
            var lastRest = false
            repeat(random.nextInt(1, 30)) {
                // Long and short holds and pauses, and bounces within the rejoin window.
                now += when (random.nextInt(4)) {
                    0 -> random.nextLong(5, ScoreWriter.HOLD_REJOIN_MS + 1)
                    1 -> random.nextLong(60, 400)
                    2 -> random.nextLong(400, 1200)
                    else -> random.nextLong(1200, 3000)
                }
                if (holding && random.nextBoolean()) {
                    val ended = flute.release(now)
                    val struck = piano.release(now)
                    assertEquals("seed $seed", ended?.length, struck?.length)
                    holding = false
                } else {
                    // A new key, the key let go of again, or a press over a held key.
                    val holdingBefore = holding
                    val letter = if (random.nextInt(3) == 0) last else if (random.nextInt(10) < 3) null else random.nextInt(7)
                    val pressed = flute.press(letter, now)
                    val struck = piano.press(letter, now)
                    assertEquals("seed $seed", pressed?.rejoinGapMs, struck?.rejoinGapMs)
                    assertEquals("seed $seed", pressed?.ended?.length, struck?.ended?.length)
                    if (struck?.rejoinGapMs != null) {
                        val gap = struck.rejoinGapMs!!
                        assertTrue("seed $seed: only a bounce goes on", gap <= ScoreWriter.HOLD_REJOIN_MS)
                        bounces++
                    } else if (letter == null && lastRest && !holdingBefore) restsAdded++
                    if (struck?.ended != null) overHeld++
                    last = letter
                    lastRest = letter == null
                    holding = true
                }
            }
            now += 500
            flute.release(now)
            piano.release(now)
            assertEquals("seed $seed", flute.tune.map { PianoTime.of(it.duration) }, piano.part.steps.map { it.end - it.start })
        }
        // The sequences went through each rule: a bounce, the rest key let go of and pressed again after a pause (a
        // hold of its own, added to the silence, since 2026-12-13), a press over a held key.
        assertTrue("bounces $bounces", bounces >= 50)
        assertTrue("rests added after a pause $restsAdded", restsAdded >= 50)
        assertTrue("presses over a held key $overHeld", overHeld >= 50)
    }

    @Test
    fun `the piano's keys go round as the flute's`() {
        val flute = ScoreWriter()
        val piano = PianoWriter(ScoreWriter())
        val holds = listOf(0L to 2600L, 3000L to 6700L, 7000L to 7300L) // 5.6, 8.0 and 0.65 beats
        val lengths = holds.map { (at, until) ->
            flute.press(4, at)
            piano.press(4, at)
            val ended = flute.release(until)?.length
            assertEquals("held from $at to $until", ended, piano.release(until)?.length)
            ended
        }
        assertEquals(listOf(HoldLength.SIXTEENTH, QUARTER, EIGHTH), lengths)
    }

    @Test
    fun `the piano's rest key pressed again after a pause adds to its silence`() {
        val piano = PianoWriter(ScoreWriter())
        piano.press(null, 0)
        piano.release(hold(WHOLE))
        assertNull("a press, not the hold going on", piano.press(null, 3_000)?.rejoinGapMs)
        piano.release(3_700) // a half: never shorter, where going on from the whole came round to a sixteenth
        assertEquals(PianoTime.of(Duration(16 + 8)), piano.part.end)
    }

    @Test
    fun `the piano's round turns at the score's bar`() {
        val piano = PianoWriter(ScoreWriter(Score(time = TimeSignature.THREE_FOUR)))
        piano.press(4, 0)
        // 4.55 beats: past 3/4's top, the dotted half, and its two beats (in 4/4 it would still be a whole note)
        assertEquals(HoldLength.SIXTEENTH, piano.release(2100)?.length)
    }

    @Test
    fun `a letter is struck after everything has ended`() {
        // A bass held past the last treble note: the new note starts at its end.
        val piano = writerOf(PianoPart.of(listOf(key(64, UPPER, 0, 48), key(36, LOWER, 0, 192))))
        piano.press(0, 0)
        assertEquals(PianoHeld(48, PianoTime(192), key = 0), piano.held)
        piano.release(quarter)
        assertEquals(key(48, LOWER, 192, 48), piano.part.notes.last())
        assertEquals(PianoTime(240), piano.part.end)
        // From c¹ up, the upper hand's.
        piano.chooseOctave(4)
        piano.tap(4, 1000, hold(EIGHTH))
        assertEquals(key(67, UPPER, 240, 24), piano.part.notes.last())
        assertEquals(PianoTime(264), piano.part.end)
    }

    @Test
    fun `the rest key adds a silence at the end, and a silence at the end grows`() {
        piano.tap(null, 0, quarter)
        assertEquals(listOf(PianoStep(PianoTime(0), PianoTime(48), emptyList())), piano.part.steps)
        piano.tap(0, 1000, quarter)
        piano.tap(null, 2000, quarter)
        assertEquals(PianoTime(144), piano.part.end)
        assertEquals(PianoStep(PianoTime(96), PianoTime(144), emptyList()), piano.part.steps.last())
        // A new press of the rest key makes that silence longer by its hold.
        piano.forget()
        piano.press(null, 5000)
        assertEquals(PianoHeld(null, PianoTime(96), key = null, base = PianoTime(48)), piano.held)
        piano.release(5000 + hold(HALF))
        assertEquals(PianoTime(96 + 48 + 96), piano.part.end)
        assertEquals(3, piano.part.steps.size)
    }

    @Test
    fun `at 200 steps a key sounds and adds nothing, and the last silence still grows`() {
        val full = PianoPart.of((0 until ScoreWriter.MAX_ITEMS).map { key(60, UPPER, it * 12, 12) })
        assertEquals(ScoreWriter.MAX_ITEMS, full.steps.size)
        val piano = writerOf(full)
        assertNotNull(piano.press(0, 0))
        assertEquals(PianoHeld(48, null, key = 0), piano.held)
        assertFalse(piano.release(quarter)!!.added)
        assertEquals(full, piano.part)
        // The rest key after a note would add a step: it adds nothing either.
        piano.press(null, 1000)
        assertNull(piano.held!!.start)
        piano.release(1000 + quarter)
        assertEquals(full, piano.part)
        // A part whose 200th step is a silence: the rest key makes it longer.
        val silent = PianoPart.of((0 until ScoreWriter.MAX_ITEMS - 1).map { key(60, UPPER, it * 12, 12) }, PianoTime(ScoreWriter.MAX_ITEMS * 12))
        assertEquals(ScoreWriter.MAX_ITEMS, silent.steps.size)
        val resting = writerOf(silent)
        resting.press(null, 0)
        assertEquals(PianoHeld(null, PianoTime(199 * 12), key = null, base = PianoTime(12)), resting.held)
        assertEquals(true, resting.release(quarter)!!.added)
        assertEquals(PianoTime(199 * 12 + 12 + 48), resting.part.end)
        assertEquals(ScoreWriter.MAX_ITEMS, resting.part.steps.size)
    }

    @Test
    fun `nothing begins at the time limit, as at 200 steps`() {
        val limit = PianoPart.LIMIT.ticks
        // A part that ends at the limit: a letter sounds and adds nothing, and so does the rest key.
        val ended = PianoPart.of(listOf(key(60, UPPER, limit - 48, 48)))
        val full = writerOf(ended)
        assertNotNull(full.press(0, 0))
        assertEquals(PianoHeld(48, null, key = 0), full.held)
        assertFalse(full.release(quarter)!!.added)
        full.press(null, 1000)
        assertNull(full.held!!.start)
        full.release(1000 + quarter)
        assertEquals(ended, full.part)
        // A note begun before it is written whole, and rings on past it.
        val near = writerOf(PianoPart.of(listOf(key(60, UPPER, limit - 60, 48))))
        near.tap(0, 0, hold(HALF))
        assertEquals(PianoTime(limit - 12 + 96), near.part.end)
        // So is a silence; once the part ends past the limit, the rest key held again adds nothing, however often.
        val resting = writerOf(PianoPart.of(listOf(key(60, UPPER, limit - 60, 48))))
        for (each in 0 until 4) {
            resting.chooseOctave(2 + each % 2) // a pill between: each hold begins anew
            resting.tap(null, each * 5_000L, hold(WHOLE))
            assertEquals("hold $each", PianoTime(limit - 12 + 192), resting.part.end)
        }
        resting.tap(0, 30_000, quarter)
        assertEquals(PianoTime(limit - 12 + 192), resting.part.end)
    }

    @Test
    fun `the sponge takes the last step whole`() {
        // A chord, both hands.
        val chord = writerOf(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(60, UPPER, 48, 48), key(64, UPPER, 48, 48), key(43, LOWER, 48, 48))))
        assertEquals(Erase(Dropped(), erased = true), chord.erase())
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48))), chord.part)
        // A silence.
        val silent = writerOf(PianoPart.of(listOf(key(48, LOWER, 0, 48)), PianoTime(144)))
        assertEquals(Erase(Dropped(), erased = true), silent.erase())
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48))), silent.part)
        // A note under a bass that rings past it: the bass keeps its length, and the part ends with it.
        val bass = key(36, LOWER, 0, 192)
        val under = writerOf(PianoPart.of(listOf(bass, key(64, UPPER, 0, 48), key(67, UPPER, 48, 48), key(72, UPPER, 96, 48))))
        under.erase()
        assertEquals(PianoPart.of(listOf(bass, key(64, UPPER, 0, 48), key(67, UPPER, 48, 48))), under.part)
        assertEquals(PianoTime(192), under.part.end)
        under.erase()
        under.erase()
        assertEquals(PianoPart.EMPTY, under.part)
        assertEquals(Erase(Dropped(), erased = false), under.erase())
    }

    @Test
    fun `the sponge drops a waiting sign and erases nothing, and does nothing under a held key`() {
        piano.tap(0, 0, quarter)
        piano.sign()
        assertEquals(Erase(Dropped(sign = true), erased = false), piano.erase())
        assertFalse(piano.signWaiting)
        assertEquals(1, piano.part.notes.size)
        piano.press(2, 1000)
        assertEquals(Erase(Dropped(), erased = false), piano.erase())
        assertEquals(2, piano.part.notes.size)
        piano.release(1000 + quarter)
        assertEquals(Erase(Dropped(), erased = true), piano.erase())
        assertEquals(1, piano.part.notes.size)
    }

    @Test
    fun `a press after a file's piano keeps every one of its notes`() {
        val file = PianoPart.of(
            listOf(
                key(60, UPPER, 0, 16), key(64, UPPER, 16, 16), key(67, UPPER, 32, 16), // triplet eighths
                key(48, LOWER, 0, 48), key(55, LOWER, 0, 48), // a chord in the lower hand
                key(72, UPPER, 48, 96), key(76, UPPER, 48, 96), key(43, LOWER, 48, 144),
            ),
            end = PianoTime(240), // a silent end
        )
        val writer = ScoreWriter(score(n(72, 4), n(74, 4)).copy(piano = file))
        val piano = PianoWriter(writer)
        piano.tap(2, 0, quarter)
        assertEquals(file.notes + key(52, LOWER, 240, 48), piano.part.notes)
        assertEquals(PianoTime(288), piano.part.end)
    }

    @Test
    fun `no piano key changes the flute's line, key, pickup, time or tempo`() {
        val flute = score(n(74, 2), n(78, 4), s(4), n(81, 8), time = TimeSignature.THREE_FOUR, tempo = 90, key = KeySignature(2), pickup = Duration(2))
        val writer = ScoreWriter(flute)
        val piano = PianoWriter(writer)
        piano.tap(0, 0, quarter)
        piano.tap(null, 1000, quarter)
        piano.sign()
        piano.tap(0, 2000, hold(EIGHTH))
        piano.chooseOctave(5)
        piano.press(6, 3000)
        piano.press(4, 3300) // over the held key
        piano.release(3300 + quarter)
        piano.erase()
        assertEquals(4, piano.part.steps.size)
        assertEquals(flute, writer.score.copy(piano = PianoPart.EMPTY))
    }

    @Test
    fun `another book under the writer, the next press writes into its piano, and the old part is gone`() {
        val first = Score(piano = PianoPart.of(listOf(key(48, LOWER, 0, 48))))
        val second = Score(piano = PianoPart.of(listOf(key(72, UPPER, 0, 96))))
        val writer = ScoreWriter(first)
        val piano = PianoWriter(writer)
        piano.tap(0, 0, quarter)
        piano.sign()
        writer.open(second)
        assertFalse("the sign dropped", piano.signWaiting)
        assertEquals(second.piano, piano.part)
        // The same key again inside the window: a new note in the second book's part, not the first's going on.
        val press = piano.press(0, quarter + 20)
        assertNull(press!!.rejoinGapMs)
        piano.release(quarter + 20 + quarter)
        assertEquals(PianoPart.of(listOf(key(72, UPPER, 0, 96), key(48, LOWER, 96, 48))), piano.part)
    }

    @Test
    fun `another book is another book when both pianos are empty`() {
        val writer = ScoreWriter()
        val piano = PianoWriter(writer)
        piano.sign()
        writer.open(score(n(60, 4)))
        assertFalse("no piano in either book", piano.signWaiting)
        // A piano erased to nothing, and another book with none.
        piano.tap(0, 0, quarter)
        piano.erase()
        assertEquals(PianoPart.EMPTY, piano.part)
        piano.sign()
        writer.open(Score())
        assertFalse("erased, then another book", piano.signWaiting)
    }

    // ---- The caret (spec `2026-12-15-piano-caret-design.md`, "The piano's caret" and "Taps on the 🎹 stage"): the flute's,
    // between the piano's steps ----

    /** A part of C3, a chord, a silence and G3: four steps. */
    private val fourSteps = PianoPart.of(
        listOf(key(48, LOWER, 0, 48), key(60, UPPER, 48, 48), key(64, UPPER, 48, 48), key(55, LOWER, 144, 48)),
    )

    /** Chooses the step at [index] as the child does: one tap or two, as the flute's `ScoreWriter.choose`. */
    private fun PianoWriter.choose(index: Int) {
        repeat(2) { if (selected != index) tapStep(index) }
    }

    @Test
    fun `the piano's caret starts at the end and follows the taps as the flute's`() {
        val piano = writerOf(fourSteps)
        assertEquals(4, piano.part.steps.size)
        assertEquals(4, piano.caret)
        assertNull(piano.selected)
        assertTrue(piano.tapStep(0))
        assertEquals(1, piano.caret)
        assertNull(piano.selected)
        assertTrue(piano.tapStep(0))
        assertEquals(0, piano.selected)
        assertEquals(1, piano.caret)
        assertTrue(piano.tapStep(0))
        assertNull(piano.selected)
        assertEquals(1, piano.caret)
        // Another step while one is chosen: the caret after it, nothing chosen.
        piano.choose(2)
        assertEquals(2, piano.selected)
        assertEquals(3, piano.caret)
        piano.tapStep(0)
        assertNull(piano.selected)
        assertEquals(1, piano.caret)
        // A tap off the part changes nothing.
        assertFalse(piano.tapStep(4))
        assertFalse(piano.tapStep(-1))
        assertEquals(1, piano.caret)
    }

    @Test
    fun `the same taps leave both writers' carets and choices alike`() {
        repeat(20) { seed ->
            val random = Random(seed)
            val flute = ScoreWriter(score(n(60, 4), n(62, 4), n(64, 4), n(65, 4), n(67, 4)))
            val piano = writerOf(PianoPart.of((0 until 5).map { key(48 + it, UPPER, it * 48, 48) }))
            assertEquals(5, flute.tune.size)
            assertEquals(5, piano.part.steps.size)
            assertEquals(flute.caret, piano.caret)
            repeat(200) { tap ->
                val index = random.nextInt(-1, 6) // -1 and 5 are off the part: refused on both
                when (random.nextInt(10)) {
                    0 -> assertEquals("seed $seed tap $tap", flute.placeCaret(index), piano.placeCaret(index))
                    1 -> assertEquals("seed $seed tap $tap", flute.unselect(), piano.unselect())
                    else -> assertEquals("seed $seed tap $tap", flute.tapStep(index), piano.tapStep(index))
                }
                assertEquals("seed $seed tap $tap caret", flute.caret, piano.caret)
                assertEquals("seed $seed tap $tap choice", flute.selected, piano.selected)
            }
        }
    }

    @Test
    fun `a tap or a place ends the rejoin window and leaves a waiting sign`() {
        val moves = listOf<(PianoWriter) -> Unit>({ it.tapStep(0) }, { it.placeCaret(1) })
        for (move in moves) {
            val control = writerOf(fourSteps)
            control.tap(0, 0, quarter)
            assertNotNull("with nothing between, the same key goes on", control.press(0, quarter + 20)!!.rejoinGapMs)
            control.release(quarter + 20 + quarter)
            val piano = writerOf(fourSteps)
            piano.tap(0, 0, quarter)
            move(piano)
            assertNull("inside the window, but the caret moved: a note of its own", piano.press(0, quarter + 20)!!.rejoinGapMs)
            piano.release(quarter + 20 + quarter)
            // The sign key ends the window itself, so a sign waits only after it: a tap or a place leaves it.
            piano.sign()
            move(piano)
            assertTrue("a waiting sign stays", piano.signWaiting)
        }
    }

    @Test
    fun `the clef, a bar line and the stage place the piano's caret and let the choice go`() {
        val piano = writerOf(fourSteps)
        piano.choose(2)
        assertEquals(2, piano.selected)
        assertTrue(piano.placeCaret(0)) // the clef
        assertEquals(0, piano.caret)
        assertNull(piano.selected)
        piano.choose(1)
        assertTrue(piano.placeCaret(2)) // a bar line after the second step
        assertEquals(2, piano.caret)
        assertNull(piano.selected)
        piano.placeCaret(piano.part.steps.size)
        assertEquals(4, piano.caret)
        piano.placeCaret(9)
        assertEquals("never past the end", 4, piano.caret)
        piano.placeCaret(-1)
        assertEquals("never before the start", 0, piano.caret)
        // The stage beside the steps.
        piano.choose(1)
        piano.caretToEnd()
        assertEquals(4, piano.caret)
        assertNull(piano.selected)
    }

    @Test
    fun `the piano's caret is right after the step let go, and after the step a key on a chosen step wrote`() {
        val piano = writerOf(fourSteps)
        piano.choose(1)
        assertTrue(piano.unselect())
        assertNull(piano.selected)
        assertEquals(2, piano.caret)
        assertFalse(piano.unselect())
        piano.choose(1)
        piano.press(2, 0) // a key on the chosen step: a sixteenth that grows, over the notes struck earlier
        assertEquals(1, piano.selected)
        assertEquals(2, piano.caret)
        piano.release(quarter)
        assertNull("the key let go ends the choice", piano.selected)
        assertEquals("the caret right after the step it wrote", 2, piano.caret)
    }

    @Test
    fun `a bounce of the key that changed a chosen step goes on with the choice and the caret after that step`() {
        val piano = writerOf(fourSteps)
        piano.choose(1)
        piano.press(2, 0)
        piano.release(quarter)
        assertNull(piano.selected)
        piano.caretToEnd() // does not end the rejoin window, as the flute's
        assertEquals(4, piano.caret)
        assertNotNull("the same key again at once goes on", piano.press(2, quarter + 20)!!.rejoinGapMs)
        assertEquals(1, piano.selected)
        assertEquals(2, piano.caret)
        piano.release(quarter + 20 + quarter)
        assertNull(piano.selected)
        assertEquals(2, piano.caret)
    }

    @Test
    fun `the caret stays right after a chosen last step while its note grows and comes back`() {
        val piano = writerOf(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(60, UPPER, 48, 48))))
        piano.choose(1)
        assertEquals(2, piano.caret)
        piano.press(0, 0) // a sixteenth on the last step: the part ends with it, and nothing follows it
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(48, LOWER, 48, 12))), piano.part)
        assertEquals(1, piano.selected)
        assertEquals(2, piano.caret)
        piano.grow(HALF)
        assertEquals(PianoTime(144), piano.part.end)
        assertEquals(2, piano.caret)
        piano.release(20)
        assertEquals(PianoTime(60), piano.part.end)
        assertNull(piano.selected)
        assertEquals(2, piano.caret)
    }

    @Test
    fun `a chosen step that becomes a silence beside a silence leaves the caret after that silence`() {
        // A note, a silence, B, C: the rest key on B makes the two silences one step, chosen while the key is held.
        val piano = writerOf(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(60, UPPER, 96, 48), key(62, UPPER, 144, 48))))
        assertEquals(4, piano.part.steps.size)
        piano.choose(2)
        piano.press(null, 0)
        assertEquals(3, piano.part.steps.size)
        assertEquals(1, piano.selected)
        assertEquals(PianoHeld(null, PianoTime(48), key = null, replaces = true, base = PianoTime(48)), piano.held)
        assertEquals("right after the silence that holds its time", 2, piano.caret)
        piano.release(100)
        assertNull(piano.selected)
        assertEquals(2, piano.caret)
    }

    @Test
    fun `a key after a chosen last step is let go writes at the end`() {
        val piano = writerOf(fourSteps)
        piano.choose(3)
        assertTrue(piano.unselect())
        assertEquals(4, piano.caret)
        piano.tap(1, 0, quarter) // D3
        assertEquals(key(50, LOWER, 192, 48), piano.part.notes.last())
        assertEquals(5, piano.part.steps.size)
        assertEquals(5, piano.caret)
        // And after the key that changed the chosen last step is let go.
        piano.choose(4)
        piano.tap(2, 1_000, quarter) // E3 in D3's place
        piano.tap(4, 2_000, quarter) // G3
        assertEquals(listOf(key(52, LOWER, 192, 48), key(55, LOWER, 240, 48)), piano.part.notes.takeLast(2))
        assertEquals(6, piano.caret)
    }

    @Test
    fun `no tap or place moves the caret while a key is held`() {
        val piano = writerOf(fourSteps)
        // A key at the end.
        piano.press(1, 0)
        val steps = piano.part.steps.size
        assertEquals("the end, with the step the key writes", steps, piano.caret)
        assertFalse(piano.tapStep(0))
        assertFalse(piano.placeCaret(0))
        piano.caretToEnd()
        assertNull(piano.selected)
        assertFalse(piano.unselect())
        assertEquals(steps, piano.caret)
        piano.release(quarter)
        assertTrue(piano.tapStep(0))
        assertEquals(1, piano.caret)
        // A key on a chosen step.
        piano.choose(0)
        assertEquals(0, piano.selected)
        piano.press(2, 1_000)
        assertFalse(piano.tapStep(3))
        assertFalse(piano.placeCaret(3))
        piano.caretToEnd()
        assertFalse(piano.unselect())
        assertEquals("the choice stays", 0, piano.selected)
        assertEquals(1, piano.caret)
        piano.release(1_000 + quarter)
        assertEquals(1, piano.caret)
        assertTrue(piano.placeCaret(3))
        assertEquals(3, piano.caret)
    }

    @Test
    fun `another book, a part changed under the writer and an emptied part put the caret at the end`() {
        val second = Score(piano = PianoPart.of(listOf(key(72, UPPER, 0, 96), key(74, UPPER, 96, 48))))
        val writer = ScoreWriter(Score(piano = fourSteps))
        val piano = PianoWriter(writer)
        assertEquals("a new writer", 4, piano.caret)
        piano.tapStep(0)
        assertEquals(1, piano.caret)
        writer.open(second)
        assertEquals("another book", 2, piano.caret)
        piano.choose(0)
        writer.open(Score())
        assertEquals("another book with no piano", 0, piano.caret)
        assertNull(piano.selected)
        // A part changed under the writer, not through it.
        writer.piano(fourSteps)
        assertEquals(4, piano.caret)
        piano.tapStep(1)
        writer.piano(PianoPart.of(listOf(key(60, UPPER, 0, 48), key(62, UPPER, 48, 48), key(64, UPPER, 96, 48))))
        assertEquals(3, piano.caret)
        // A part erased to nothing: the caret where its only step was is at the end of the empty part, and a key then
        // writes after it.
        val one = writerOf(PianoPart.of(listOf(key(48, LOWER, 0, 48))))
        one.choose(0)
        assertTrue(one.erase().erased)
        assertEquals(PianoPart.EMPTY, one.part)
        assertEquals(0, one.caret)
        one.press(0, 0)
        assertEquals("the end, with the one step the key writes", 1, one.caret)
        one.release(quarter)
        assertEquals(1, one.caret)
        // On an empty part 0 is the end: a caret placed there follows the part as it grows.
        val empty = PianoWriter(ScoreWriter())
        empty.placeCaret(0)
        empty.tap(0, 0, quarter)
        assertEquals(1, empty.caret)
    }

    // ---- The keys at the caret (spec `2026-12-15-piano-caret-design.md`, "Keys on the piano"): every note struck from the
    // change on moves by the time it added or took; a note struck before keeps its start and its length ----

    /** C3, E3 and G3, a quarter each. */
    private val threeQuarters = PianoPart.of(listOf(key(48, LOWER, 0, 48), key(52, LOWER, 48, 48), key(55, LOWER, 96, 48)))

    /** The probe's r2: a C3 a whole bar long under E4, F4, G4 and A4. */
    private val longBass = PianoPart.of(
        listOf(key(48, LOWER, 0, 192), key(64, UPPER, 0, 48), key(65, UPPER, 48, 48), key(67, UPPER, 96, 48), key(69, UPPER, 144, 48)),
    )

    /** The part of the picture the user picked (A, the probe's `base`): C3; C3 E3 G3 a half; a silence; G3; E4; D4 a half. */
    private val pictureA = PianoPart.of(
        listOf(
            key(48, LOWER, 0, 48),
            key(48, LOWER, 48, 96), key(52, LOWER, 48, 96), key(55, LOWER, 48, 96),
            key(55, LOWER, 192, 48), key(64, UPPER, 240, 48), key(62, UPPER, 288, 96),
        ),
    )

    @Test
    fun `a letter in the middle is struck at the caret and every note after it moves on by its length`() {
        val piano = writerOf(threeQuarters)
        piano.placeCaret(1)
        piano.press(1, 0) // D3
        assertEquals("struck at the caret's time", PianoHeld(50, PianoTime(48), key = 1), piano.held)
        assertEquals("the caret right after it from the press", 2, piano.caret)
        piano.release(quarter)
        assertEquals(
            PianoPart.of(listOf(key(48, LOWER, 0, 48), key(50, LOWER, 48, 48), key(52, LOWER, 96, 48), key(55, LOWER, 144, 48))),
            piano.part,
        )
        assertEquals(PianoTime(192), piano.part.end)
        assertEquals(2, piano.caret)
        // Before the first step, the whole part moves on.
        piano.placeCaret(0)
        piano.tap(4, 1_000, hold(EIGHTH)) // G3
        assertEquals(key(55, LOWER, 0, 24), piano.part.notes.first())
        assertEquals(key(48, LOWER, 24, 48), piano.part.notes[1])
        assertEquals(PianoTime(216), piano.part.end)
        assertEquals(1, piano.caret)
    }

    @Test
    fun `a note struck before the caret keeps its length when a note is added after it`() {
        val piano = writerOf(longBass)
        piano.chooseOctave(4)
        piano.placeCaret(2)
        piano.tap(6, 0, quarter) // B4
        assertEquals(
            PianoPart.of(
                listOf(
                    key(48, LOWER, 0, 192), key(64, UPPER, 0, 48), key(65, UPPER, 48, 48), key(71, UPPER, 96, 48),
                    key(67, UPPER, 144, 48), key(69, UPPER, 192, 48),
                ),
            ),
            piano.part,
        )
        assertEquals(PianoTime(240), piano.part.end)
        // The one exception, the part's own rule: one key in one hand never sounds twice, so a C3 struck under it cuts it.
        val own = writerOf(longBass)
        own.placeCaret(2)
        own.tap(0, 0, quarter) // C3
        assertEquals(listOf(key(48, LOWER, 0, 96), key(48, LOWER, 96, 48)), own.part.notes.filter { it.pitch.midi == 48 })
    }

    @Test
    fun `a chosen note held longer moves the notes after it on, and held shorter moves them back`() {
        val longer = writerOf(pictureA)
        longer.chooseOctave(4)
        longer.choose(4)
        assertEquals(PianoTime(240), longer.part.steps[4].start)
        longer.tap(2, 0, hold(HALF)) // E4
        assertEquals(key(64, UPPER, 240, 96), longer.part.notes.single { it.pitch.midi == 64 })
        assertEquals(key(62, UPPER, 336, 96), longer.part.notes.single { it.pitch.midi == 62 })
        assertEquals(PianoTime(432), longer.part.end)
        assertEquals(
            "everything struck before it as it was",
            pictureA.notes.filter { it.start < PianoTime(240) },
            longer.part.notes.filter { it.start < PianoTime(240) },
        )
        val shorter = writerOf(pictureA)
        shorter.chooseOctave(4)
        shorter.choose(4)
        shorter.tap(2, 0, 20) // a sixteenth
        assertEquals(key(64, UPPER, 240, 12), shorter.part.notes.single { it.pitch.midi == 64 })
        assertEquals(key(62, UPPER, 252, 96), shorter.part.notes.single { it.pitch.midi == 62 })
        assertEquals(PianoTime(348), shorter.part.end)
        assertEquals(6, shorter.part.steps.size)
    }

    @Test
    fun `the rest key on a chosen step makes a silence as long as the hold, and the rest moves by the difference`() {
        val piano = writerOf(longBass)
        piano.choose(1) // F4, over the long C3
        piano.press(null, 0)
        assertEquals("chosen while the key is held", 1, piano.selected)
        assertEquals(PianoHeld(null, PianoTime(48), key = null, replaces = true), piano.held)
        piano.release(hold(HALF))
        assertNull("let go, the choice ends", piano.selected)
        assertEquals(
            "the C3 still sounding is cut where the silence begins",
            PianoPart.of(listOf(key(48, LOWER, 0, 48), key(64, UPPER, 0, 48), key(67, UPPER, 144, 48), key(69, UPPER, 192, 48))),
            piano.part,
        )
        assertEquals(PianoStep(PianoTime(48), PianoTime(144), emptyList()), piano.part.steps[1])
        assertEquals(PianoTime(240), piano.part.end)
        assertEquals("the caret right after the silence", 2, piano.caret)
    }

    @Test
    fun `the rest key in the middle adds a silence that cuts a note still sounding there`() {
        val piano = writerOf(longBass)
        piano.placeCaret(2)
        piano.press(null, 0)
        assertEquals(PianoHeld(null, PianoTime(96), key = null), piano.held)
        piano.release(quarter)
        assertEquals(
            PianoPart.of(
                listOf(key(48, LOWER, 0, 96), key(64, UPPER, 0, 48), key(65, UPPER, 48, 48), key(67, UPPER, 144, 48), key(69, UPPER, 192, 48)),
            ),
            piano.part,
        )
        assertEquals(PianoStep(PianoTime(96), PianoTime(144), emptyList()), piano.part.steps[2])
        assertEquals(PianoTime(240), piano.part.end)
        assertEquals(3, piano.caret)
    }

    @Test
    fun `the rest key after a silence makes it longer and adds no step`() {
        // C3, a silence, E3.
        val gap = PianoPart.of(listOf(key(48, LOWER, 0, 48), key(52, LOWER, 96, 48)))
        val longer = PianoPart.of(listOf(key(48, LOWER, 0, 48), key(52, LOWER, 144, 48)))
        val after = writerOf(gap)
        after.placeCaret(2) // after the silence
        after.press(null, 0)
        assertEquals(PianoHeld(null, PianoTime(48), key = null, base = PianoTime(48)), after.held)
        after.release(quarter)
        assertEquals(longer, after.part)
        assertEquals(3, after.part.steps.size)
        assertEquals(2, after.caret)
        // With the silence after the caret: the same one silence, which begins at the caret.
        val before = writerOf(gap)
        before.placeCaret(1)
        before.press(null, 0)
        assertEquals(PianoHeld(null, PianoTime(48), key = null, base = PianoTime(48)), before.held)
        before.release(quarter)
        assertEquals(longer, before.part)
        assertEquals("right after the one silence", 2, before.caret)
    }

    @Test
    fun `the sponge erases the step before the caret, a chord whole, and what follows moves back`() {
        val piano = writerOf(fourSteps)
        piano.placeCaret(2)
        assertEquals(Erase(Dropped(), erased = true), piano.erase())
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(55, LOWER, 96, 48))), piano.part)
        assertEquals(1, piano.caret)
        // A note struck earlier that rings into the erased time keeps its length.
        val under = writerOf(longBass)
        under.placeCaret(2)
        under.erase()
        assertEquals(
            PianoPart.of(listOf(key(48, LOWER, 0, 192), key(64, UPPER, 0, 48), key(67, UPPER, 48, 48), key(69, UPPER, 96, 48))),
            under.part,
        )
        assertEquals(PianoTime(192), under.part.end)
        assertEquals(1, under.caret)
        // But a note of its own key in its own hand moved back onto it cuts it there.
        val own = writerOf(PianoPart.of(longBass.notes + key(48, LOWER, 192, 48)))
        own.placeCaret(2)
        own.erase()
        assertEquals(listOf(key(48, LOWER, 0, 144), key(48, LOWER, 144, 48)), own.part.notes.filter { it.pitch.midi == 48 })
    }

    @Test
    fun `the sponge erases a chosen step, a silence too, and the caret stands where it was`() {
        val piano = writerOf(fourSteps)
        piano.choose(1) // the chord
        assertEquals(Erase(Dropped(), erased = true, selected = true), piano.erase())
        assertNull(piano.selected)
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(55, LOWER, 96, 48))), piano.part)
        assertEquals(1, piano.caret)
        piano.choose(1) // the silence
        assertEquals(Erase(Dropped(), erased = true, selected = true), piano.erase())
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(55, LOWER, 48, 48))), piano.part)
        assertEquals(1, piano.caret)
        // Where two silences meet, the caret stands after the one they make.
        val gaps = writerOf(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(52, LOWER, 96, 48), key(55, LOWER, 192, 48))))
        gaps.choose(2) // E3, between two silences
        gaps.erase()
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(55, LOWER, 144, 48))), gaps.part)
        assertEquals(3, gaps.part.steps.size)
        assertEquals(2, gaps.caret)
    }

    @Test
    fun `the sponge at caret 0 erases nothing, and drops a waiting sign`() {
        val piano = writerOf(fourSteps)
        piano.placeCaret(0)
        assertEquals(Erase(Dropped(), erased = false), piano.erase())
        assertEquals(fourSteps, piano.part)
        piano.sign()
        assertEquals(Erase(Dropped(sign = true), erased = false), piano.erase())
        assertFalse(piano.signWaiting)
        assertEquals(fourSteps, piano.part)
        assertEquals(0, piano.caret)
        // Held after the silence, it erases the silence, the chord and C3, each with its time, and stops at the start: G3 is
        // left alone, at 0.
        piano.placeCaret(3)
        assertEquals(listOf(true, true, true, false), List(4) { piano.erase().erased })
        assertEquals(0, piano.caret)
        assertEquals(PianoPart.of(listOf(key(55, LOWER, 0, 48))), piano.part)
    }

    @Test
    fun `a hold in the middle that comes round to a sixteenth puts every later note back`() {
        val piano = writerOf(threeQuarters)
        piano.placeCaret(1)
        piano.press(1, 0)
        val atPress = piano.part
        assertEquals(
            PianoPart.of(listOf(key(48, LOWER, 0, 48), key(50, LOWER, 48, 12), key(52, LOWER, 60, 48), key(55, LOWER, 108, 48))),
            atPress,
        )
        for (length in HoldLength.entries) piano.grow(length)
        assertEquals(key(52, LOWER, 240, 48), piano.part.notes.single { it.pitch.midi == 52 })
        piano.grow(HoldLength.SIXTEENTH)
        assertEquals(atPress, piano.part)
        // Let go when the round has come back to a sixteenth (5.6 beats in 4/4): the same.
        assertEquals(HoldLength.SIXTEENTH, piano.release(2_600)!!.length)
        assertEquals(atPress, piano.part)
        assertEquals(2, piano.caret)
        // On a chosen step too.
        val chosen = writerOf(pictureA)
        chosen.choose(1) // the chord, a half
        chosen.press(1, 0)
        val sixteenth = chosen.part
        assertEquals(key(55, LOWER, 108, 48), sixteenth.notes.single { it.start > PianoTime(60) && it.pitch.midi == 55 })
        chosen.grow(WHOLE)
        chosen.grow(HoldLength.SIXTEENTH)
        assertEquals(sixteenth, chosen.part)
    }

    @Test
    fun `a bounce in the middle goes on with the same step and the same snapshot`() {
        val piano = writerOf(threeQuarters)
        piano.placeCaret(1)
        piano.press(1, 0)
        piano.release(quarter)
        val written = piano.part
        piano.caretToEnd() // does not end the rejoin window, as the flute's
        assertNotNull("the same key again at once goes on", piano.press(1, quarter + 20)!!.rejoinGapMs)
        assertEquals("the caret right after the step it goes on with", 2, piano.caret)
        assertEquals("grown from the part at the press, not from the last growth", written, piano.part)
        piano.release(1_000) // a half, counted from the first press
        assertEquals(
            PianoPart.of(listOf(key(48, LOWER, 0, 48), key(50, LOWER, 48, 96), key(52, LOWER, 144, 48), key(55, LOWER, 192, 48))),
            piano.part,
        )
        assertEquals(2, piano.caret)
    }

    @Test
    fun `at 200 steps a key in the middle sounds and adds nothing, the caret stays`() {
        val full = PianoPart.of((0 until ScoreWriter.MAX_ITEMS).map { key(60, UPPER, it * 12, 12) })
        val piano = writerOf(full)
        piano.placeCaret(100)
        assertNotNull(piano.press(0, 0))
        assertEquals(PianoHeld(48, null, key = 0), piano.held)
        assertFalse(piano.release(quarter)!!.added)
        assertEquals(full, piano.part)
        assertEquals(100, piano.caret)
        piano.press(null, 1_000) // a silence would add a step too
        assertNull(piano.held!!.start)
        piano.release(1_000 + quarter)
        assertEquals(full, piano.part)
        assertEquals(100, piano.caret)
        // The rest key making a silence longer adds no step: taken with the silence after the caret or before it.
        val gap = PianoPart.of((0 until ScoreWriter.MAX_ITEMS).filter { it != 100 }.map { key(60, UPPER, it * 12, 12) })
        assertEquals(ScoreWriter.MAX_ITEMS, gap.steps.size)
        for (at in listOf(100, 101)) {
            val resting = writerOf(gap)
            resting.placeCaret(at)
            resting.press(null, 0)
            assertEquals("caret $at", PianoHeld(null, PianoTime(1_200), key = null, base = PianoTime(12)), resting.held)
            assertTrue("caret $at", resting.release(quarter)!!.added)
            assertEquals("caret $at", ScoreWriter.MAX_ITEMS, resting.part.steps.size)
            assertEquals("caret $at", PianoStep(PianoTime(1_200), PianoTime(1_260), emptyList()), resting.part.steps[100])
            assertEquals("caret $at", 101, resting.caret)
        }
    }

    @Test
    fun `near the time limit a key in the middle sounds and adds nothing`() {
        val limit = PianoPart.LIMIT.ticks
        val bar = PianoTime.of(Duration.WHOLE).ticks
        val near = PianoPart.of(listOf(key(48, LOWER, 0, 48), key(52, LOWER, limit - bar, 48)))
        val piano = writerOf(near)
        piano.placeCaret(0)
        piano.press(0, 0)
        assertNull(piano.held!!.start)
        assertFalse(piano.release(quarter)!!.added)
        assertEquals(near, piano.part)
        assertEquals(0, piano.caret)
        // On a chosen step, the rest key's too.
        piano.choose(0)
        piano.press(null, 1_000)
        assertNull(piano.held!!.start)
        assertFalse(piano.release(1_000 + quarter)!!.added)
        assertEquals(near, piano.part)
        // A tick further from the limit, a whole note goes in, and the last note is struck a tick before it.
        val room = writerOf(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(52, LOWER, limit - bar - 1, 48))))
        room.placeCaret(0)
        room.tap(0, 0, hold(WHOLE))
        assertEquals(key(52, LOWER, limit - 1, 48), room.part.notes.last())
        // At the end, the rule of before: the part ends before the limit, so a key adds its note.
        val end = writerOf(near)
        end.tap(0, 0, quarter)
        assertEquals(key(48, LOWER, limit - bar + 48, 48), end.part.notes.last())
        // A file's note struck well before the limit rings past it, and a silence follows from there: nothing is struck in
        // that silence, chosen or with the caret before it.
        val ringing = PianoPart.of(listOf(key(48, LOWER, limit - 2 * bar, 3 * bar)), PianoPart.LIMIT + PianoTime(2 * bar))
        assertEquals(3, ringing.steps.size) // a silence, the note, a silence
        assertEquals(PianoPart.LIMIT + PianoTime(bar), ringing.steps.last().start)
        for (chosen in listOf(true, false)) {
            val late = writerOf(ringing)
            if (chosen) late.choose(2) else late.placeCaret(2)
            late.press(0, 0)
            assertNull("chosen $chosen", late.held!!.start)
            late.release(quarter)
            assertEquals("chosen $chosen", ringing, late.part)
        }
    }

    @Test
    fun `a key in the middle never pushes the part's end past the latest end`() {
        // A book's piano that rests on to the latest end, where a book's reader ends a part: a key in the middle would
        // push its end past it.
        val resting = PianoPart.of(listOf(key(48, LOWER, 0, 48)), PianoPart.LATEST_END)
        val piano = writerOf(resting)
        piano.placeCaret(0)
        piano.press(0, 0)
        assertNull(piano.held!!.start)
        piano.release(quarter)
        assertEquals(resting, piano.part)
        // The sponge takes time away: it erases there.
        piano.placeCaret(1)
        assertTrue(piano.erase().erased)
        assertEquals(PianoPart.LATEST_END - PianoTime(48), piano.part.end)
    }

    @Test
    fun `a key at the end writes exactly as before`() {
        // Ended.inserted: false at the end, true in the middle (a step added, or a silence made longer, there) and false
        // on a chosen step, as the flute's.
        val piano = writerOf(threeQuarters)
        piano.press(1, 0)
        assertEquals(PianoHeld(50, PianoTime(144), key = 1), piano.held)
        assertFalse(piano.release(quarter)!!.inserted)
        assertEquals(key(50, LOWER, 144, 48), piano.part.notes.last())
        piano.press(null, 1_000)
        assertFalse("a silence added at the end", piano.release(1_000 + quarter)!!.inserted)
        piano.press(null, 3_000)
        assertFalse("the silence at the end made longer", piano.release(3_000 + quarter)!!.inserted)
        assertEquals(PianoTime(288), piano.part.end)
        piano.placeCaret(1)
        piano.press(2, 5_000)
        assertTrue("a note added in the middle", piano.release(5_000 + quarter)!!.inserted)
        piano.placeCaret(5) // after D3, before the silence at the end
        piano.press(null, 7_000)
        assertFalse("the silence at the end made longer from before it", piano.release(7_000 + quarter)!!.inserted)
        val gap = writerOf(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(52, LOWER, 96, 48))))
        gap.placeCaret(2)
        gap.press(null, 0)
        assertTrue("a silence made longer in the middle", gap.release(quarter)!!.inserted)
        gap.choose(0)
        gap.press(1, 2_000)
        val replaced = gap.release(2_000 + quarter)!!
        assertTrue(replaced.replaced)
        assertFalse(replaced.inserted)
    }
}
