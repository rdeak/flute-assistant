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
 * `2026-12-09-flute-piano-write-it.md`, Task 2): the flute's rules for a hold, a bounce, the rest key and the cap, struck after
 * everything has ended. Times in the piano's ticks, 48 to the quarter.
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
}
