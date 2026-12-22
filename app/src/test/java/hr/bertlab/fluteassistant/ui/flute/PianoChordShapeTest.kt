// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.engrave.PianoChord
import hr.bertlab.fluteassistant.domain.engrave.PianoPage
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How a piano chord's heads and signs stand beside each other ([ChordShape], the review of 2026-12-22): every sign stood in
 * one column before the heads, so two signs less than a sign's height apart were drawn through each other, and two heads on
 * one place (C and C sharp struck together) one on the other.
 */
class PianoChordShapeTest {

    private fun chord(vararg pitches: Pitch, tiedIn: Set<Int> = emptySet()) = ChordShape(
        PianoChord(PianoTime(0), Hand.UPPER, pitches.map { PianoNote(it, PianoTime(0), PianoTime(PianoTime.PER_QUARTER), Hand.UPPER) }, tiedIn),
    )

    private val bFlat4 = Pitch.of(70)
    private val eFlat5 = Pitch.of(75)
    private val cSharp5 = Pitch.of(73)
    private val c5 = Pitch.of(72)

    @Test
    fun `two signs a fourth apart stand in two columns, the upper one nearer the heads`() {
        val shape = chord(bFlat4, eFlat5)
        assertEquals("the pitches are spelled with flats", listOf(-1, -1), shape.notes.map { it.pitch.alter })
        assertEquals(listOf(1, 0), shape.signColumn.toList())
    }

    @Test
    fun `signs an octave apart share the column`() {
        val shape = chord(Pitch.of(70), Pitch.of(82))
        assertEquals(listOf(0, 0), shape.signColumn.toList())
    }

    /** C sharp, F sharp and B flat, a fourth between each two: the top one nearest, the middle one further out, the lowest clear of the top one and back in its column. */
    @Test
    fun `three signs in fourths take turns`() {
        val shape = chord(Pitch.of(73), Pitch.of(78), Pitch.of(82))
        assertEquals(listOf(0, 1, 0), shape.signColumn.toList())
    }

    @Test
    fun `a sign tied in from the bar before takes no column`() {
        val shape = chord(bFlat4, eFlat5, tiedIn = setOf(75))
        assertEquals("the one sign written stands nearest the heads", 0, shape.signColumn[0])
    }

    @Test
    fun `the chord reaches as far left as its farthest sign`() {
        val g = 10f
        val one = chord(eFlat5).reach(g)
        val two = chord(bFlat4, eFlat5).reach(g)
        val flat = MusicSymbols.widthOf(hr.bertlab.fluteassistant.domain.tuner.Accidental.FLAT) * g * 0.8f
        assertTrue("a second column reaches a sign further: ${one.start} then ${two.start}", two.start <= one.start - flat)
        assertEquals(one.endInclusive, two.endInclusive, 0.001f)
    }

    /**
     * The flute's line alone sets the spacing, so a chord has the room it is given: its further columns of signs close up
     * where that room is short (the row's start, where the clip cut a second column's sign to a sliver in the review's
     * pictures; a chord close after another), down to the one column every sign stood in before.
     */
    @Test
    fun `a chord's further columns of signs close up where it has no room for them`() {
        val g = 10f
        val one = chord(eFlat5).reach(g)
        val two = chord(bFlat4, eFlat5)
        val wide = two.reach(g)
        assertEquals("room to spare changes nothing", wide.start, two.reach(g, room = -wide.start + 5f).start, 0.001f)
        val between = (-one.start - wide.start) / 2
        assertEquals("half the room, half as far apart", -between, two.reach(g, room = between).start, 0.001f)
        assertEquals("no room but the first column's: one column", one.start, two.reach(g, room = -one.start).start, 0.001f)
        assertEquals("less than the first column takes: still that column, as before", one.start, two.reach(g, room = 2f).start, 0.001f)
        assertEquals("the heads stay", wide.endInclusive, two.reach(g, room = 2f).endInclusive, 0.001f)
    }

    /** The room is the row's from its start to the first chord of a hand, and after that from the chord before in the same hand, past its heads. */
    @Test
    fun `a chord's signs have the room back to the chord before it in its hand, or to the row's start`() {
        fun note(midi: Int, at: Int, hand: Hand) = PianoNote(Pitch.of(midi), PianoTime(at), PianoTime(PianoTime.PER_QUARTER), hand)
        val q = PianoTime.PER_QUARTER
        val score = score(listOf(rest(HoldLength.WHOLE)))
            .copy(piano = PianoPart.of(listOf(note(72, 0, Hand.UPPER), note(48, q, Hand.LOWER), note(74, 2 * q, Hand.UPPER))))
        val xOf = { at: PianoTime -> 20f + at.ticks } // a dp a tick, the first moment 20 dp into the row
        val drawing = PianoDrawing(PianoPage.of(score, xOf), score, xOf, emptyList())
        assertEquals(3, drawing.shapes.size)
        val head = 8f
        val upper = drawing.page.chords.indices.filter { drawing.page.chords[it].hand == Hand.UPPER }
        val lower = drawing.page.chords.indices.single { drawing.page.chords[it].hand == Hand.LOWER }
        assertEquals("the first of a hand: to the row's start", 20f * 0.5f, drawing.signRoom(upper[0], 0.5f, head), 0.001f)
        assertEquals("the other hand's first too, whatever stands before it in the other hand", (20f + q) * 0.5f, drawing.signRoom(lower, 0.5f, head), 0.001f)
        assertEquals("then to the right edge of the chord before it in its hand", 2 * q * 0.5f - head / 2, drawing.signRoom(upper[1], 0.5f, head), 0.001f)
    }

    /**
     * A sign belongs to its bar: the room ends a fifth of a head short of the bar line before the chord where that is nearer
     * than the chord before it (the writing stage's pictures of 2026-12-22: a bar's first chord had its second column's sharp
     * left of the bar line, and, with the room to the line itself, on it).
     */
    @Test
    fun `a chord's signs have no room past the bar line before it`() {
        fun note(midi: Int, at: Int) = PianoNote(Pitch.of(midi), PianoTime(at), PianoTime(PianoTime.PER_QUARTER), Hand.UPPER)
        val q = PianoTime.PER_QUARTER
        val score = score(listOf(rest(HoldLength.WHOLE))).copy(piano = PianoPart.of(listOf(note(72, 0), note(74, 2 * q))))
        val xOf = { at: PianoTime -> 20f + at.ticks }
        val head = 8f
        fun room(bars: List<Float>) = PianoDrawing(PianoPage.of(score, xOf), score, xOf, bars).signRoom(1, 0.5f, head)
        val toChord = 2 * q * 0.5f - head / 2
        val air = head / 5
        assertEquals("a bar line 30 dp before it, less the air a sign keeps from it", 30f * 0.5f - air, room(listOf(20f + 2 * q - 30f)), 0.001f)
        assertEquals("the nearest of two", 10f * 0.5f - air, room(listOf(20f + 2 * q - 30f, 20f + 2 * q - 10f)), 0.001f)
        assertEquals("one before the chord before it is not in the way", toChord, room(listOf(10f)), 0.001f)
        assertEquals("nor one after it", toChord, room(listOf(20f + 2 * q + 15f)), 0.001f)
    }

    @Test
    fun `two heads on one place stand side by side`() {
        val shape = chord(c5, cSharp5)
        assertEquals("C and C sharp stand on one place", shape.places[0], shape.places[1])
        assertNotEquals(shape.side[0], shape.side[1])
        // And a chord of thirds stays one column of heads.
        assertEquals(listOf(0, 0, 0), chord(Pitch.of(72), Pitch.of(76), Pitch.of(79)).side.toList())
    }

    /**
     * With the stem down the second of two heads on one place stands right of the first, away from the chord before (the
     * user's pick B of 2026-12-22, from the app's own pictures of both looks: with a head on each side of the stem, a
     * second's way, the pair's sign stood a head further left and was drawn over the chord before it).
     */
    @Test
    fun `with the stem down the second of two heads on one place stands right of the first`() {
        val pair = chord(c5, cSharp5)
        assertTrue("C5 and C sharp 5 hang their stem down", pair.down)
        assertEquals("C sharp at the stem, C right of it", listOf(1, 0), pair.side.toList())
        assertEquals(0, pair.leftmost)
        assertEquals(1, pair.rightmost)
        val g = 10f
        val one = chord(cSharp5).reach(g)
        assertEquals("so its sign stands where one head's does", one.start, pair.reach(g).start, 0.001f)
        assertTrue("and the pair reaches a head further right", pair.reach(g).endInclusive > one.endInclusive + 5f)
    }

    /** A second keeps the book's way: with the stem down its lower head stands left of the stem. */
    @Test
    fun `with the stem down a second still has its lower head left of the stem`() {
        val second = chord(c5, Pitch.of(74))
        assertTrue(second.down)
        assertEquals(listOf(-1, 0), second.side.toList())
    }

    @Test
    fun `with the stem up the second of two heads on one place stands right of the stem`() {
        val low = chord(Pitch.of(60), Pitch.of(61))
        assertFalse("C4 and C sharp 4 stand their stem up", low.down)
        assertEquals(listOf(0, 1), low.side.toList())
    }

    /** C5, C sharp 5 and D5, the stem down: D at the stem, C sharp left of it as a second's lower head, C right of the heads. */
    @Test
    fun `a head on the place of the one left of a stem down stands right of the heads`() {
        assertEquals(listOf(1, -1, 0), chord(c5, cSharp5, Pitch.of(74)).side.toList())
    }
}
