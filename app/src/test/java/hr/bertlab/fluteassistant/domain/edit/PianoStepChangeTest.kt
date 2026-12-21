// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.edit.HoldLength.EIGHTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.edit.HoldLength.SIXTEENTH
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Dropped
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Erase
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.Hand.LOWER
import hr.bertlab.fluteassistant.domain.score.Hand.UPPER
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoStep
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Changing a piano step (spec `2026-12-15-piano-caret-design.md`, "Keys on the piano", which replaced the piano spec's
 * "Changing a piano step" of 2026-12-08): a chosen step becomes the key's note or a silence, as long as the hold, or is erased,
 * and every note struck from its end on moves by the time that added or took; a note struck before keeps its start and its
 * length. Times in the piano's ticks, 48 to the quarter.
 */
class PianoStepChangeTest {

    private fun hold(length: HoldLength): Long = Playback.durationMs(length.duration, ScoreWriter.WRITING_PULSE)

    private fun key(midi: Int, hand: Hand, start: Int, length: Int) = PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(length), hand)

    private fun silence(start: Int, end: Int) = PianoStep(PianoTime(start), PianoTime(end), emptyList())

    /**
     * Four steps: a chord (E4 G4 over a C3 held a half), F4 over that C3 still sounding, E4 over G2, and a silence to 192.
     */
    private val chordC3 = key(48, LOWER, 0, 96)
    private val tune = PianoPart.of(
        listOf(key(64, UPPER, 0, 48), key(67, UPPER, 0, 48), chordC3, key(65, UPPER, 48, 48), key(64, UPPER, 96, 48), key(43, LOWER, 96, 48)),
        PianoTime(192),
    )

    private val writer = ScoreWriter(Score(piano = tune))
    private val piano = PianoWriter(writer)

    /** Chooses the step at [index] as the child does: the caret after it, and a tap on it. */
    private fun PianoWriter.choose(index: Int) {
        placeCaret(index + 1)
        tapStep(index)
    }

    /** Presses the letter [letter] (null: the rest key) at [at] in [octave], holds it for [heldMs] and lets go. */
    private fun PianoWriter.tap(letter: Int?, at: Long, heldMs: Long, octave: Int = PianoKeys.FIRST_OCTAVE): ScoreWriter.Ended? {
        chooseOctave(octave)
        press(letter, at)
        return release(at + heldMs)
    }

    @Test
    fun `a step is chosen by a tap after the caret, a tap on it lets it go, and none changes under a held key`() {
        assertEquals(4, tune.steps.size)
        piano.choose(1)
        assertEquals(1, piano.selected)
        piano.tapStep(1)
        assertNull(piano.selected)
        piano.choose(2)
        assertEquals(2, piano.selected)
        assertFalse("a step not in the part", piano.tapStep(9))
        assertEquals(2, piano.selected)
        piano.press(0, 0)
        assertFalse(piano.tapStep(0))
        assertFalse(piano.unselect())
        assertEquals(2, piano.selected)
        piano.release(hold(QUARTER))
        assertNull(piano.selected)
        piano.choose(3)
        assertTrue(piano.unselect())
        assertNull(piano.selected)
    }

    @Test
    fun `a letter on a chosen chord makes the whole step that one note, as long as the hold`() {
        piano.choose(0)
        piano.tap(1, 0, hold(QUARTER)) // D3
        assertEquals(
            PianoPart.of(listOf(key(50, LOWER, 0, 48), key(65, UPPER, 48, 48), key(64, UPPER, 96, 48), key(43, LOWER, 96, 48)), PianoTime(192)),
            piano.part,
        )
        assertNull(piano.selected)
    }

    @Test
    fun `a longer note moves the next steps on, and a shorter one moves them back`() {
        piano.choose(1)
        piano.tap(4, 0, hold(HALF), octave = 4) // G4 for a half where a quarter was
        assertEquals(key(67, UPPER, 48, 96), piano.part.notes.single { it.start == PianoTime(48) })
        assertEquals(PianoTime(144), piano.part.steps[2].start)
        assertEquals(silence(192, 240), piano.part.steps.last())
        assertEquals(PianoTime(240), piano.part.end)

        val shorter = PianoWriter(ScoreWriter(Score(piano = tune)))
        shorter.choose(2)
        shorter.tap(5, 0, hold(EIGHTH), octave = 4) // A4 for an eighth where a quarter was
        assertEquals(key(69, UPPER, 96, 24), shorter.part.notes.last())
        assertEquals(silence(120, 168), shorter.part.steps.last())
        assertEquals(PianoTime(168), shorter.part.end)
    }

    @Test
    fun `a note struck earlier that still sounds goes on under the new note`() {
        piano.choose(1)
        piano.tap(2, 0, hold(QUARTER), octave = 4) // E4 over the C3 struck at 0
        assertTrue(chordC3 in piano.part.notes)
        assertEquals(key(64, UPPER, 48, 48), piano.part.notes.single { it.start == PianoTime(48) })
    }

    @Test
    fun `the rest key on a chosen step makes a silence that cuts what still sounds, and the sponge erases it`() {
        val silent = PianoPart.of(
            listOf(key(64, UPPER, 0, 48), key(67, UPPER, 0, 48), key(48, LOWER, 0, 48), key(64, UPPER, 96, 48), key(43, LOWER, 96, 48)),
            PianoTime(192),
        )
        piano.choose(1)
        piano.tap(null, 0, hold(QUARTER))
        assertEquals(silent, piano.part)
        assertEquals(silence(48, 96), piano.part.steps[1])

        // The sponge takes the step and its time; the C3 struck before it keeps its length, under what moved back.
        val sponge = PianoWriter(ScoreWriter(Score(piano = tune)))
        sponge.choose(1)
        assertEquals(Erase(Dropped(), erased = true, selected = true), sponge.erase())
        assertEquals(
            PianoPart.of(listOf(key(64, UPPER, 0, 48), key(67, UPPER, 0, 48), chordC3, key(64, UPPER, 48, 48), key(43, LOWER, 48, 48)), PianoTime(144)),
            sponge.part,
        )
        assertNull(sponge.selected)
        assertEquals(1, sponge.caret)
    }

    @Test
    fun `the sponge on a chosen silence erases it and says so, and lets the choice go`() {
        piano.choose(3)
        assertTrue(piano.part.steps[3].notes.isEmpty())
        assertEquals(Erase(Dropped(), erased = true, selected = true), piano.erase())
        assertEquals(PianoPart.of(tune.notes, PianoTime(144)), piano.part)
        assertEquals(3, piano.part.steps.size)
        assertNull(piano.selected)
        assertEquals(3, piano.caret)
    }

    @Test
    fun `that silence can be chosen and filled again`() {
        piano.choose(1)
        piano.tap(null, 0, hold(QUARTER))
        assertEquals("the caret right after the silence", 2, piano.caret)
        piano.tapStep(1)
        assertEquals(1, piano.selected)
        piano.tap(3, 1000, hold(QUARTER), octave = 4) // F4
        assertEquals(key(65, UPPER, 48, 48), piano.part.notes.single { it.start == PianoTime(48) })
        assertEquals(key(48, LOWER, 0, 48), piano.part.notes.single { it.pitch.midi == 48 })
    }

    @Test
    fun `the choice ends when the key is let go, and a bounce of the key goes on with it`() {
        piano.chooseOctave(4)
        piano.choose(1)
        piano.press(4, 0)
        assertEquals(1, piano.selected)
        piano.release(200)
        assertNull(piano.selected)
        val bounce = piano.press(4, 230)!!
        assertEquals(30L, bounce.rejoinGapMs)
        assertEquals(1, piano.selected)
        piano.release(600)
        assertNull(piano.selected)
        assertEquals(key(67, UPPER, 48, 48), piano.part.notes.single { it.start == PianoTime(48) })
        assertEquals(PianoTime(192), piano.part.end)
    }

    @Test
    fun `the rest key on a chosen step grows its silence while held, and the choice ends when it is let go`() {
        piano.choose(1)
        piano.press(null, 0)
        assertEquals(1, piano.selected)
        assertEquals(PianoHeld(null, PianoTime(48), key = null, replaces = true), piano.held)
        piano.grow(HALF)
        assertEquals(silence(48, 144), piano.part.steps[1])
        assertEquals(PianoTime(240), piano.part.end)
        val ended = piano.release(2000)!! // a whole note
        assertTrue(ended.added)
        assertTrue(ended.replaced)
        assertNull(piano.selected)
        assertEquals(silence(48, 240), piano.part.steps[1])
        assertEquals(PianoTime(336), piano.part.end)
        assertEquals(2, piano.caret)
    }

    @Test
    fun `a chosen step can be changed at the cap`() {
        val full = PianoPart.of((0 until ScoreWriter.MAX_ITEMS).map { key(60, UPPER, it * 12, 12) })
        val piano = PianoWriter(ScoreWriter(Score(piano = full)))
        piano.choose(5)
        piano.tap(4, 0, hold(SIXTEENTH)) // G3
        assertEquals(key(55, LOWER, 60, 12), piano.part.notes.single { it.start == PianoTime(60) })
        assertEquals(ScoreWriter.MAX_ITEMS, piano.part.steps.size)
    }

    @Test
    fun `a waiting sign makes the chosen step's note black`() {
        piano.sign()
        piano.choose(1)
        assertTrue(piano.signWaiting)
        piano.tap(0, 0, hold(QUARTER)) // C♯3
        assertEquals(key(49, LOWER, 48, 48), piano.part.notes.single { it.start == PianoTime(48) })
        assertFalse(piano.signWaiting)
    }

    @Test
    fun `another book lets the chosen step go`() {
        piano.choose(1)
        writer.open(Score(piano = PianoPart.of(listOf(key(72, UPPER, 0, 96)))))
        assertNull(piano.selected)
    }

    @Test
    fun `a change moves exactly the notes struck after it, by the time it added or took`() {
        val seen = mutableMapOf<String, Int>().withDefault { 0 }
        fun count(what: String) = seen.put(what, seen.getValue(what) + 1)
        repeat(500) { seed ->
            val random = Random(seed)
            val part = filePart(random)
            val steps = part.steps
            val piano = PianoWriter(ScoreWriter(Score(piano = part)))
            // A random step chosen, or a random caret.
            val index = if (random.nextBoolean()) random.nextInt(steps.size) else null
            val caret = index?.let { it + 1 } ?: random.nextInt(steps.size + 1)
            if (index != null) piano.choose(index) else piano.placeCaret(caret)
            assertEquals("seed $seed", index, piano.selected)
            assertEquals("seed $seed", caret, piano.caret)
            count(if (index != null) "chosen" else "caret")
            // The change, from the part before it: at where it is (the caret's time, or a step's start), the time it takes
            // the place of (a step's, nothing at the caret) and the length it writes there.
            var at = index?.let { steps[it].start } ?: steps.getOrNull(caret)?.start ?: part.end
            var taken = index?.let { steps[it].end - steps[it].start } ?: PianoTime.ZERO
            var length = PianoTime.ZERO
            var midi: Int? = null
            val change = random.nextInt(3)
            if (change < 2) {
                val letter = if (change == 0) random.nextInt(7) else null
                piano.chooseOctave(random.nextInt(2, 6))
                midi = letter?.let(piano::writes)
                val ended = piano.tap(letter, 0, random.nextLong(20, 2500), octave = piano.octave)!!
                length = PianoTime.of(ended.length.duration)
                count(if (letter != null) "letter" else "rest")
                if (letter == null && index == null && (steps.getOrNull(caret - 1)?.notes?.isEmpty() == true || steps.getOrNull(caret)?.notes?.isEmpty() == true)) {
                    count("rest beside a silence")
                }
            } else {
                val erase = piano.erase()
                if (index == null && caret == 0) {
                    assertFalse("seed $seed: nothing before the caret", erase.erased)
                    assertEquals("seed $seed", part, piano.part)
                    count("sponge refused")
                    return@repeat
                }
                assertEquals("seed $seed", Erase(Dropped(), erased = true, selected = index != null), erase)
                val erased = steps[index ?: (caret - 1)]
                at = erased.start
                taken = erased.end - erased.start
                count("sponge")
            }
            val from = at + taken
            val by = length - taken
            if (by < PianoTime.ZERO) count("moved back")
            val silenced = change == 1
            val now = piano.part
            val struck = midi?.let { PianoNote(Pitch.of(it), at, length, PianoKeys.handOf(it)) }
            // Every note struck at or after from is there, by later, its length kept; the changed step's notes go.
            val moved = part.notes.filter { it.start >= from }.map { it.copy(start = it.start + by) }
            for (note in moved) assertTrue("seed $seed: $note is not where it moved to", note in now.notes)
            struck?.let { assertTrue("seed $seed: $it is not struck", it in now.notes) }
            val before = part.notes.filter { it.start < at }
            assertTrue("seed $seed: a note struck between the step and its end", part.notes.none { it.start > at && it.start < from })
            // A note struck before keeps its start and its length, but a silence cuts one still sounding where it begins,
            // and one of its own key in its own hand struck again inside it cuts it there.
            val strikes = moved + listOfNotNull(struck)
            for (note in before) {
                val after = now.notes.singleOrNull { it.start == note.start && it.hand == note.hand && it.pitch == note.pitch }
                assertNotNull("seed $seed: $note is gone", after)
                val again = strikes.filter { it.hand == note.hand && it.pitch == note.pitch && it.start > note.start && it.start < note.end }
                    .minOfOrNull { it.start }
                when {
                    silenced && note.end > at -> {
                        assertEquals("seed $seed: $note sounds on into the silence at $at", at, after!!.end)
                        count("cut by a silence")
                    }
                    again != null -> {
                        assertEquals("seed $seed: $note is not cut where its key is struck again", again, after!!.end)
                        count(if (struck != null && again == struck.start && struck.pitch == note.pitch && struck.hand == note.hand) "cut by the note struck" else "cut by a note moved")
                    }
                    else -> {
                        assertEquals("seed $seed", note, after)
                        if (note.end > at) {
                            count(
                                "kept whole across it: " + when {
                                    change == 2 -> "sponge"
                                    index != null -> "letter on a chosen step"
                                    else -> "letter at the caret"
                                },
                            )
                        }
                    }
                }
            }
            assertEquals("seed $seed: a note added or lost", before.size + moved.size + (if (struck != null) 1 else 0), now.notes.size)
            assertEquals("seed $seed: the end", maxOf(part.end + by, now.notes.maxOfOrNull { it.end } ?: PianoTime.ZERO), now.end)
            assertTrue("seed $seed: struck at the limit", now.notes.all { it.start < PianoPart.LIMIT })
            // The caret: right after the step written, or where the erased step was (after the silence two make there).
            assertNull("seed $seed", piano.selected)
            if (change < 2) {
                val written = now.steps[piano.caret - 1]
                assertTrue("seed $seed: the caret is not after the step written at $at", written.start <= at && at < written.end)
            } else {
                val erasedAt = index ?: (caret - 1)
                val expected = if (erasedAt == 0) PianoTime(-1) else steps[erasedAt - 1].start
                assertEquals("seed $seed", expected.ticks, (now.steps.getOrNull(piano.caret - 1)?.start ?: PianoTime(-1)).ticks)
            }
        }
        // The walk went through every row of the rule, every cut, and a note struck before ringing across the change kept
        // whole under each kind of change that keeps it (the seeds are fixed: today a note is cut by the note struck 5 times
        // and by a note moved back onto it twice, the rarest, 19 rests are beside a silence, and a note is kept whole across
        // a letter at the caret 31 times, across a letter on a chosen step 39 and across the sponge 63).
        val floors = listOf(
            "chosen", "caret", "letter", "rest", "sponge", "sponge refused", "rest beside a silence", "moved back", "cut by a silence",
            "cut by the note struck", "kept whole across it: letter at the caret", "kept whole across it: letter on a chosen step",
            "kept whole across it: sponge",
        )
        for (what in floors) {
            assertTrue("$what: $seen", seen.getValue(what) >= 5)
        }
        assertTrue("cut by a note moved: $seen", seen.getValue("cut by a note moved") >= 1)
    }

    /** A part as a file brings one: chords, triplets, both hands, long notes over bar lines, silences. */
    private fun filePart(random: Random): PianoPart {
        val notes = mutableListOf<PianoNote>()
        var at = 0
        repeat(random.nextInt(2, 14)) {
            val unit = if (random.nextInt(4) == 0) 16 else 12 // a triplet's eighth or a sixteenth
            val length = unit * random.nextInt(1, 17)
            if (random.nextInt(6) > 0) { // else a silence
                repeat(random.nextInt(1, 4)) {
                    val hand = if (random.nextBoolean()) UPPER else LOWER
                    val midi = if (hand == UPPER) random.nextInt(60, 84) else random.nextInt(36, 60)
                    notes += key(midi, hand, at, if (random.nextInt(4) == 0) length * random.nextInt(2, 5) else length)
                }
            }
            at += length
        }
        return PianoPart.of(notes, PianoTime(at + if (random.nextBoolean()) 48 else 0))
    }
}
