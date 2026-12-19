// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Where the chosen part stands once writing has changed the line (since 2026-12-15, spec "What keeps and what clears the
 * part", "Writing moves it with its notes"). Unless a test builds its own line, the part is 2..4 of a line of eight
 * different notes (MIDI 60 to 67), and `near` is the step the edit was made at.
 */
class PartEditTest {
    private val part = ChosenPart(2, 4)
    private val eight: List<LineItem> = List(8) { n(60 + it, 4) }
    private val put = n(70, 4)

    private fun List<LineItem>.inserted(at: Int, item: LineItem = put) = take(at) + item + drop(at)

    private fun List<LineItem>.erased(at: Int) = take(at) + drop(at + 1)

    private fun List<LineItem>.replaced(at: Int, item: LineItem = put) = take(at) + item + drop(at + 1)

    private fun edit(part: ChosenPart, before: List<LineItem>, after: List<LineItem>, near: Int) =
        PartEdit.after(part, before, after, near)

    @Test
    fun `a note put before the part moves it on`() {
        assertEquals(ChosenPart(3, 5), edit(part, eight, eight.inserted(1), near = 1))
        assertEquals(ChosenPart(3, 5), edit(part, eight, eight.inserted(0), near = 0))
    }

    @Test
    fun `a note put at the part's first step goes before it`() {
        assertEquals(ChosenPart(3, 5), edit(part, eight, eight.inserted(2), near = 2))
    }

    @Test
    fun `a note put inside the part joins it`() {
        assertEquals(ChosenPart(2, 5), edit(part, eight, eight.inserted(3), near = 3))
        assertEquals(ChosenPart(2, 5), edit(part, eight, eight.inserted(4), near = 4))
    }

    @Test
    fun `a note put right after the part stays out`() {
        assertEquals(ChosenPart(2, 4), edit(part, eight, eight.inserted(5), near = 5))
        assertEquals(ChosenPart(2, 4), edit(part, eight, eight.inserted(8), near = 8))
    }

    @Test
    fun `a changed note stays in the part`() {
        assertEquals(ChosenPart(2, 4), edit(part, eight, eight.replaced(3), near = 3))
        assertEquals(ChosenPart(2, 4), edit(part, eight, eight.replaced(2), near = 2))
        assertEquals(ChosenPart(2, 4), edit(part, eight, eight.replaced(4), near = 4))
    }

    @Test
    fun `a note erased inside leaves it, before moves it back`() {
        assertEquals(ChosenPart(2, 3), edit(part, eight, eight.erased(3), near = 3))
        assertEquals(ChosenPart(1, 3), edit(part, eight, eight.erased(0), near = 0))
    }

    @Test
    fun `a note erased after the part leaves it as it was`() {
        assertEquals(ChosenPart(2, 4), edit(part, eight, eight.erased(5), near = 5))
    }

    @Test
    fun `the part goes when all its steps go`() {
        // Erasing step 2 three times takes the part's three notes in turn: 2..4, then 2..3, then 2..2, then none.
        val once = eight.erased(2)
        val twice = once.erased(2)
        val thrice = twice.erased(2)
        assertEquals(ChosenPart(2, 3), edit(part, eight, once, near = 2))
        assertEquals(ChosenPart(2, 2), edit(ChosenPart(2, 3), once, twice, near = 2))
        assertNull(edit(ChosenPart(2, 2), twice, thrice, near = 2))
    }

    @Test
    fun `a note erased between two rests leaves the part when it was the part's one note`() {
        // b - a - , c: the line joins the two rests into one, and the part (a) held a note and holds none now. Only the held
        // rule catches this one: the line still has a note, b.
        val before = listOf(n(62, 4), s(4), n(60, 4), s(4), Breath, n(64, 4))
        val after = listOf(n(62, 4), s(8), Breath, n(64, 4))
        assertNull(edit(ChosenPart(2, 2), before, after, near = 2))
        // - a - , with no other note: the held rule says it, and so does the next test's (no note is left).
        assertNull(edit(ChosenPart(1, 1), listOf(s(4), n(60, 4), s(4), Breath), listOf(s(8), Breath), near = 1))
    }

    @Test
    fun `a line left with no note has no part`() {
        // The part is a rest, which held no note, so only the rule that a line with no note has no part says it is gone:
        // `a -` with the part on the rest, `- a` with the part on the rest before the note, and the note erased in each.
        assertNull(edit(ChosenPart(1, 1), listOf(n(60, 4), s(4)), listOf(s(4)), near = 0))
        assertNull(edit(ChosenPart(0, 0), listOf(s(4), n(60, 4)), listOf(s(4)), near = 1))
    }

    @Test
    fun `in a run of equal notes the caret says where the note went`() {
        val c = n(60, 4)
        val before = listOf(c, c, c)
        val after = listOf(c, c, c, c)
        assertEquals(ChosenPart(1, 1), edit(ChosenPart(0, 0), before, after, near = 0))
        assertEquals(ChosenPart(0, 0), edit(ChosenPart(0, 0), before, after, near = 1))
        assertEquals(ChosenPart(0, 0), edit(ChosenPart(0, 0), before, after, near = 3))
    }

    @Test
    fun `in a run of equal notes a note put at the part's last step joins or stays out as the caret says`() {
        val c = n(60, 4)
        val before = listOf(c, c, c)
        val after = listOf(c, c, c, c)
        // The part is the middle c; the new c went before it (caret 1) or after it (caret 2).
        assertEquals(ChosenPart(2, 2), edit(ChosenPart(1, 1), before, after, near = 1))
        assertEquals(ChosenPart(1, 1), edit(ChosenPart(1, 1), before, after, near = 2))
    }

    @Test
    fun `a near outside the edit's room is kept to it`() {
        // Inserting at 1 can only have been at 1: the steps either side of it are the same as before.
        for (near in listOf(6, -4, 99)) {
            assertEquals(ChosenPart(3, 5), edit(part, eight, eight.inserted(1), near = near))
        }
        assertEquals(ChosenPart(2, 4), edit(part, eight, eight.inserted(6), near = 0))
    }

    @Test
    fun `a part growing in a run of equal notes grows where the caret was`() {
        val c = n(60, 4)
        val before = listOf(c, c, c)
        val after = listOf(c, c, c, c)
        assertEquals(ChosenPart(1, 2), edit(ChosenPart(0, 1), before, after, near = 0))
        assertEquals(ChosenPart(0, 2), edit(ChosenPart(0, 1), before, after, near = 1))
        assertEquals(ChosenPart(0, 1), edit(ChosenPart(0, 1), before, after, near = 2))
    }

    @Test
    fun `a part the line has no room for is gone`() {
        assertNull(edit(ChosenPart(5, 9), List(4) { n(60 + it, 4) }, List(4) { n(60 + it, 4) }, near = 2))
        // Every step erased: an empty line (the part's steps are all taken, whatever the rest of the rules say).
        assertNull(edit(part, eight, emptyList(), near = 0))
    }

    @Test
    fun `a note erased from a run of equal notes is the one at the caret`() {
        val c = n(60, 4)
        val before = listOf(c, c, c)
        val after = listOf(c, c)
        // The middle c is the part and the one erased (the view model's caret 2, less 1 for the shorter line): gone.
        assertNull(edit(ChosenPart(1, 1), before, after, near = 1))
        // The first c was erased: the part is the c that is now first.
        assertEquals(ChosenPart(0, 0), edit(ChosenPart(1, 1), before, after, near = 0))
        // The last c was erased: the part stays.
        assertEquals(ChosenPart(1, 1), edit(ChosenPart(1, 1), before, after, near = 2))
    }

    // The writer changes a neighbour's slur as well as the step it edits: `ScoreWriter.erase` unslurs the note after the erased
    // step, `withAdded` unslurs the next note when the new one has its pitch, and `Line.order` unslurs a note that follows a
    // rest. A step's slur is not part of what differs, so the neighbour is not part of the edit.
    private val a = n(60, 4)
    private val b = n(62, 4)
    private val joined = n(64, 4, slurred = true)
    private val d = n(65, 4)

    @Test
    fun `a note erased before a joined note does not take the joined note with it`() {
        // a b c(slurred) d: b is erased, and c comes back unslurred.
        val before = listOf(a, b, joined, d)
        val after = listOf(a, joined.copy(slurred = false), d)
        assertNull(edit(ChosenPart(1, 1), before, after, near = 1))
        assertEquals(ChosenPart(0, 0), edit(ChosenPart(0, 1), before, after, near = 1))
        assertEquals(ChosenPart(1, 2), edit(ChosenPart(2, 3), before, after, near = 1))
        assertEquals(ChosenPart(1, 1), edit(ChosenPart(1, 2), before, after, near = 1))
    }

    @Test
    fun `a rest put before a joined note puts the part's note after it`() {
        // a b(slurred): a rest goes between them, and b comes back unslurred.
        val before = listOf(a, b.copy(slurred = true))
        val after = listOf(a, s(4), b)
        assertEquals(ChosenPart(2, 2), edit(ChosenPart(1, 1), before, after, near = 1))
    }

    @Test
    fun `a note of the next note's pitch put before it goes before the part`() {
        // a b4(slurred): a b2 goes before b4, takes the slur, and b4 comes back unslurred.
        val before = listOf(a, n(62, 4, slurred = true))
        val after = listOf(a, n(62, 2, slurred = true), n(62, 4))
        assertEquals(ChosenPart(2, 2), edit(ChosenPart(1, 1), before, after, near = 1))
    }

    @Test
    fun `a slur put on a note or taken off leaves the part as it was`() {
        for (step in 1..6) {
            val slurred = (eight[step] as Sounding).copy(slurred = true)
            assertEquals(ChosenPart(2, 4), edit(part, eight, eight.replaced(step, slurred), near = step))
            assertEquals(ChosenPart(2, 4), edit(part, eight.replaced(step, slurred), eight, near = step))
        }
    }

    @Test
    fun `two notes tied into one leave the part on the one`() {
        // a b b: the second b is joined to the first, and the line makes one b of both.
        val before = listOf(a, b, b)
        val after = listOf(a, n(62, 8))
        assertEquals(ChosenPart(1, 1), edit(ChosenPart(2, 2), before, after, near = 2))
        assertEquals(ChosenPart(1, 1), edit(ChosenPart(1, 2), before, after, near = 2))
    }

    @Test
    fun `a write after the part or a sticker on it leaves it as it was`() {
        assertEquals(ChosenPart(2, 4), edit(part, eight, eight + put, near = 8))
        assertEquals(ChosenPart(2, 4), edit(part, eight, eight.replaced(6), near = 6))
        for (step in 2..4) {
            val stuck = (eight[step] as Sounding).copy(marks = Marks(loudness = Loudness.F))
            assertEquals(ChosenPart(2, 4), edit(part, eight, eight.replaced(step, stuck), near = step))
        }
        assertEquals(ChosenPart(2, 4), edit(part, eight, eight, near = 3))
    }

    @Test
    fun `a part never ends on a breath after an edit`() {
        // a b , c: the part is b to c, and c is erased, so the part's end falls on the breath and moves in to b.
        val before = listOf(n(60, 4), n(62, 4), Breath, n(64, 4))
        assertEquals(ChosenPart(1, 1), edit(ChosenPart(1, 3), before, before.erased(3), near = 3))
        // a b , c d: the part is b to c, and b is erased, so the part's start falls on the breath and moves on to c.
        val wide = listOf(n(60, 4), n(62, 4), Breath, n(64, 4), n(65, 4))
        assertEquals(ChosenPart(2, 2), edit(ChosenPart(1, 3), wide, wide.erased(1), near = 1))
    }

    @Test
    fun `a part left holding only a breath is gone`() {
        // The part is b , c, and one edit takes b and c both: a , d is left, and the breath is no part.
        val before = listOf(n(60, 4), n(62, 4), Breath, n(64, 4), n(65, 4))
        assertNull(edit(ChosenPart(1, 3), before, listOf(n(60, 4), Breath, n(65, 4)), near = 1))
        // The part is a rest alone (it held no note), and the rest becomes a breath.
        val rested = listOf(n(60, 4), s(4), n(62, 4))
        assertNull(edit(ChosenPart(1, 1), rested, listOf(n(60, 4), Breath, n(62, 4)), near = 1))
    }

    // Where the edit was ([PartEdit.near]): the chosen step, else the caret, less one when the line got shorter.

    @Test
    fun `near is the chosen step, whatever the caret and the length`() {
        assertEquals(3, PartEdit.near(selected = 3, caret = 4, beforeSize = 8, afterSize = 7))
        assertEquals(3, PartEdit.near(selected = 3, caret = null, beforeSize = 8, afterSize = 7))
        assertEquals(3, PartEdit.near(selected = 3, caret = 4, beforeSize = 8, afterSize = 8))
    }

    @Test
    fun `near is the step before the caret when the line got shorter`() {
        assertEquals(4, PartEdit.near(selected = null, caret = 5, beforeSize = 8, afterSize = 7))
        assertEquals(0, PartEdit.near(selected = null, caret = 1, beforeSize = 8, afterSize = 7))
    }

    @Test
    fun `a caret at the end is the line's size`() {
        assertEquals(7, PartEdit.near(selected = null, caret = null, beforeSize = 8, afterSize = 7))
        assertEquals(8, PartEdit.near(selected = null, caret = null, beforeSize = 8, afterSize = 9))
    }

    @Test
    fun `near is the caret itself when the line stayed or grew`() {
        assertEquals(5, PartEdit.near(selected = null, caret = 5, beforeSize = 8, afterSize = 8))
        assertEquals(5, PartEdit.near(selected = null, caret = 5, beforeSize = 8, afterSize = 9))
    }

    /**
     * The coupling: `near` mirrors the target of `ScoreWriter.erase` (the chosen step, else the step before the caret). Here a
     * real writer erases in each of the three ways, and the step `near` names in the line before is the one it took out; a
     * change to erase's target fails these, where `near` alone would not notice.
     */
    private fun assertNearNamesTheErasedStep(writer: ScoreWriter) {
        val before = writer.tune
        val selected = writer.selected
        val caret = writer.caret.takeIf { it < before.size }
        assertTrue(writer.erase().erased)
        val after = writer.tune
        val taken = before.single { it !in after } // the notes are all different: the one gone
        assertEquals(taken, before[PartEdit.near(selected, caret, before.size, after.size)])
    }

    @Test
    fun `near names the step the sponge takes with the caret in the middle`() {
        val writer = ScoreWriter(score(eight))
        assertTrue(writer.placeCaret(3))
        assertNearNamesTheErasedStep(writer)
    }

    @Test
    fun `near names the step the sponge takes with the caret at the end`() {
        assertNearNamesTheErasedStep(ScoreWriter(score(eight)))
    }

    @Test
    fun `near names the step the sponge takes with a step chosen`() {
        val writer = ScoreWriter(score(eight))
        assertTrue(writer.tapStep(5)) // the caret after step 5
        assertTrue(writer.tapStep(5)) // chosen
        assertEquals(5, writer.selected)
        assertNearNamesTheErasedStep(writer)
    }
}
