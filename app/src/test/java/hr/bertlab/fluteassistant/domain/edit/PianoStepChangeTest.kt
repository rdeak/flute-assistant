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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Changing a piano step (spec `2026-12-08-flute-piano-design.md`, "Changing a piano step: one rule, typed or from a file"): a
 * chosen step stays in its place and no other note moves. Times in the piano's ticks, 48 to the quarter.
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

    /** Presses the letter [letter] (null: the rest key) at [at] in [octave], holds it for [heldMs] and lets go. */
    private fun PianoWriter.tap(letter: Int?, at: Long, heldMs: Long, octave: Int = PianoKeys.FIRST_OCTAVE) {
        chooseOctave(octave)
        press(letter, at)
        release(at + heldMs)
    }

    @Test
    fun `a tapped step is chosen, the same tap lets it go, another moves it, and none changes under a held key`() {
        assertEquals(4, tune.steps.size)
        assertEquals(1, piano.select(1))
        assertNull(piano.select(1))
        piano.select(1)
        assertEquals(2, piano.select(2))
        assertEquals("a step not in the part", 2, piano.select(9))
        piano.press(0, 0)
        assertEquals(2, piano.select(0))
        assertFalse(piano.unselect())
        piano.release(hold(QUARTER))
        assertNull(piano.selected)
        piano.select(3)
        assertTrue(piano.unselect())
        assertNull(piano.selected)
    }

    @Test
    fun `a letter on a chosen chord makes the whole step that one note, as long as the hold`() {
        piano.select(0)
        piano.tap(1, 0, hold(QUARTER)) // D3
        assertEquals(
            PianoPart.of(listOf(key(50, LOWER, 0, 48), key(65, UPPER, 48, 48), key(64, UPPER, 96, 48), key(43, LOWER, 96, 48)), PianoTime(192)),
            piano.part,
        )
        assertNull(piano.selected)
    }

    @Test
    fun `a longer note rings on under the next steps, and a shorter one leaves a silence`() {
        piano.select(1)
        piano.tap(4, 0, hold(HALF), octave = 4) // G4 for a half, over the next step
        assertEquals(key(67, UPPER, 48, 96), piano.part.notes.single { it.start == PianoTime(48) })
        assertEquals(PianoTime(96), piano.part.steps[2].start)
        assertEquals(PianoTime(192), piano.part.end)

        val shorter = PianoWriter(ScoreWriter(Score(piano = tune)))
        shorter.select(2)
        shorter.tap(5, 0, hold(EIGHTH), octave = 4) // A4 for an eighth where a quarter was
        assertEquals(key(69, UPPER, 96, 24), shorter.part.notes.last())
        assertEquals(silence(120, 192), shorter.part.steps.last())
        assertEquals(PianoTime(192), shorter.part.end)
    }

    @Test
    fun `a note struck earlier that still sounds goes on under the new note`() {
        piano.select(1)
        piano.tap(2, 0, hold(QUARTER), octave = 4) // E4 over the C3 struck at 0
        assertTrue(chordC3 in piano.part.notes)
        assertEquals(key(64, UPPER, 48, 48), piano.part.notes.single { it.start == PianoTime(48) })
    }

    @Test
    fun `the rest key or the sponge on a chosen step makes it a silence that cuts what still sounds`() {
        val silent = PianoPart.of(
            listOf(key(64, UPPER, 0, 48), key(67, UPPER, 0, 48), key(48, LOWER, 0, 48), key(64, UPPER, 96, 48), key(43, LOWER, 96, 48)),
            PianoTime(192),
        )
        piano.select(1)
        piano.press(null, 0)
        assertEquals(silent, piano.part)
        assertEquals(silence(48, 96), piano.part.steps[1])

        val sponge = PianoWriter(ScoreWriter(Score(piano = tune)))
        sponge.select(1)
        assertEquals(Erase(Dropped(), erased = true, selected = true), sponge.erase())
        assertEquals(silent, sponge.part)
        assertNull(sponge.selected)
    }

    @Test
    fun `the sponge on a chosen silence changes nothing and says so, and lets the choice go`() {
        // The review of stage 2: it said erased, so the book was stored and flute.piano_erase logged for nothing.
        piano.select(3)
        assertTrue(piano.part.steps[3].notes.isEmpty())
        assertEquals(Erase(Dropped(), erased = false, selected = true), piano.erase())
        assertEquals(tune, piano.part)
        assertNull(piano.selected)
    }

    @Test
    fun `that silence can be chosen and filled again`() {
        piano.select(1)
        piano.tap(null, 0, hold(QUARTER))
        assertEquals(1, piano.select(1))
        piano.tap(3, 1000, hold(QUARTER), octave = 4) // F4
        assertEquals(key(65, UPPER, 48, 48), piano.part.notes.single { it.start == PianoTime(48) })
        assertEquals(key(48, LOWER, 0, 48), piano.part.notes.single { it.pitch.midi == 48 })
    }

    @Test
    fun `the choice ends when the key is let go, and a bounce of the key goes on with it`() {
        piano.chooseOctave(4)
        piano.select(1)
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
    fun `the rest key on a chosen step ends the choice at once, and its hold adds nothing`() {
        piano.select(1)
        piano.press(null, 0)
        assertNull(piano.selected)
        assertEquals(PianoHeld(null, null, key = null, replaces = true), piano.held)
        val silent = piano.part
        piano.grow(HALF)
        val ended = piano.release(2000)!!
        assertFalse(ended.added)
        assertTrue(ended.replaced)
        assertEquals(silent, piano.part)
    }

    @Test
    fun `a chosen step can be changed at the cap`() {
        val full = PianoPart.of((0 until ScoreWriter.MAX_ITEMS).map { key(60, UPPER, it * 12, 12) })
        val piano = PianoWriter(ScoreWriter(Score(piano = full)))
        piano.select(5)
        piano.tap(4, 0, hold(SIXTEENTH)) // G3
        assertEquals(key(55, LOWER, 60, 12), piano.part.notes.single { it.start == PianoTime(60) })
        assertEquals(ScoreWriter.MAX_ITEMS, piano.part.steps.size)
    }

    @Test
    fun `a waiting sign makes the chosen step's note black`() {
        piano.sign()
        piano.select(1)
        assertTrue(piano.signWaiting)
        piano.tap(0, 0, hold(QUARTER)) // C♯3
        assertEquals(key(49, LOWER, 48, 48), piano.part.notes.single { it.start == PianoTime(48) })
        assertFalse(piano.signWaiting)
    }

    @Test
    fun `another book lets the chosen step go`() {
        piano.select(1)
        writer.open(Score(piano = PianoPart.of(listOf(key(72, UPPER, 0, 96)))))
        assertNull(piano.selected)
    }

    @Test
    fun `no other note moves`() {
        repeat(500) { seed ->
            val random = Random(seed)
            val part = filePart(random)
            val piano = PianoWriter(ScoreWriter(Score(piano = part)))
            val index = random.nextInt(part.steps.size)
            val s = part.steps[index].start
            piano.select(index)
            val change = random.nextInt(3)
            when (change) {
                0 -> piano.tap(random.nextInt(7), 0, random.nextLong(20, 2500), octave = random.nextInt(2, 6))
                1 -> piano.tap(null, 0, random.nextLong(20, 2500))
                else -> piano.erase().also { assertEquals("seed $seed: erased when the part changed", piano.part != part, it.erased) }
            }
            val silenced = change != 0
            val struck = piano.part.notes.filter { it.start == s }
            // A letter's note cuts only a note of its own key in its own hand still sounding there (one key cannot sound
            // twice); a silence cuts everything sounding there (the review of stage 2: the test allowed any cut).
            val written = struck.singleOrNull().takeIf { !silenced }
            for (note in part.notes.filter { it.start != s }) {
                val now = piano.part.notes.singleOrNull { it.start == note.start && it.hand == note.hand && it.pitch == note.pitch }
                val cut = note.start < s && note.end > s && now?.length == s - note.start
                val mayCut = silenced || (written != null && note.hand == written.hand && note.pitch.midi == written.pitch.midi)
                assertTrue("seed $seed: $note became $now", now == note || (cut && mayCut))
                if (silenced && note.start < s && note.end > s) assertTrue("seed $seed: $note sounds on into the silence", cut)
            }
            if (silenced) assertTrue("seed $seed: $struck", struck.isEmpty()) else assertEquals("seed $seed", 1, struck.size)
            assertEquals("seed $seed: no note added elsewhere", part.notes.count { it.start != s }, piano.part.notes.count { it.start != s })
            assertTrue("seed $seed: the end stays", piano.part.end >= part.end)
            if (silenced) assertEquals("seed $seed", part.end, piano.part.end)
        }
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
