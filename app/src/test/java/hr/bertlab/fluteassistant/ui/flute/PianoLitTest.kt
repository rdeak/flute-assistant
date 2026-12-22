// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.PianoPage
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The step Play lights on the piano's lines (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`, "Play's piano step"). */
class PianoLitTest {

    private val q = PianoTime.PER_QUARTER

    private fun pn(midi: Int, start: Int, length: Int) =
        PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(length), if (midi >= 60) Hand.UPPER else Hand.LOWER)

    /** What Play's card works out its lit step from, for a tune of eight flute quarters (two bars) with the piano's notes under them. */
    private class Card(tune: Score, val height: Float = PianoGeometry.CARD) {
        val marks = StaffLine.of(tune).marks
        val starts = StaffGeometry.itemStarts(marks, 1f, 1f)
        val times = PianoGeometry.RowTimes(tune.line.items, marks, starts)
        val page = PianoPage.of(tune, times::x)
        val lines = PianoGeometry.fit(page, height)
        val drawing = PianoDrawing(page, tune, times::x, emptyList())
        val steps = tune.piano.steps

        fun lit(index: Int) = PianoLit.of(steps[index], drawing, times, lines, height, scale = 1f)
    }

    private fun card(vararg notes: PianoNote) =
        Card(score(List(8) { note(67, HoldLength.QUARTER) }).copy(piano = PianoPart.of(notes.toList())))

    /** The card of [flute], the flute's own notes, with the piano's [notes] under them. */
    private fun cardOf(flute: List<LineItem>, vararg notes: PianoNote) =
        Card(score(flute).copy(piano = PianoPart.of(notes.toList())))

    private fun Card.stepAt(ticks: Int) = steps.indexOfFirst { it.start == PianoTime(ticks) }

    @Test
    fun `a step's rectangle begins where the flute's own does, a head's offset before its place`() {
        // C4 on each beat under the flute's quarters: a quarter's room each, the head HEAD_X into it.
        val card = card(pn(60, 0, q), pn(60, q, q), pn(60, 2 * q, q), pn(60, 3 * q, q))
        val lit = card.lit(1)!!
        assertEquals(card.times.x(PianoTime(q)) - StaffGeometry.HEAD_X, lit.roomLeft, 0.001f)
        assertEquals("the flute's second note's room: it starts there", card.starts[1], lit.roomLeft, 0.001f)
        assertEquals("a quarter's room", StaffGeometry.BEAT_WIDTH, lit.roomRight - lit.roomLeft, 0.001f)
        assertEquals("the heads stand at the step's place", card.times.x(PianoTime(q)), lit.at, 0.001f)
    }

    @Test
    fun `a silence is lit across its room, its rest the only thing it holds`() {
        val card = card(pn(60, q, q), pn(60, 2 * q, q))
        assertTrue(card.steps[0].notes.isEmpty())
        val lit = card.lit(0)!!
        val half = MusicSymbols.REST_QUARTER_WIDTH * card.lines.gap * 0.9f / 2
        assertNull("no head", lit.reach)
        assertEquals("one rest, a quarter's glyph centered on its place", listOf(-half..half), lit.rests.map { it.reach })
        assertEquals(card.times.x(PianoTime(0)), lit.rests.single().at, 0.001f)
        assertEquals(StaffGeometry.BEAT_WIDTH, lit.roomRight - lit.roomLeft, 0.001f)
        assertEquals("from over the upper staff to under the lower", card.lines.upper - 1.5f * card.lines.gap, lit.down.start, 0.001f)
        assertEquals(card.lines.lower + 5.5f * card.lines.gap, lit.down.endInclusive, 0.001f)
    }

    @Test
    fun `a step whose heads the page leaves out lights nothing`() {
        // D4 a sixteenth after C4 on beat 2: 7 dp on, under rule 1's 12, so its moment is left out.
        val card = card(pn(60, q, 12), pn(62, q + 12, q - 12), pn(64, 2 * q, q))
        assertEquals(listOf(0, 1, 1, 1), card.steps.map { it.notes.size })
        assertNotNull(card.lit(1))
        assertNull("D4 is not drawn", card.lit(2))
        assertNotNull(card.lit(3))
        // A note too far off its staff is not drawn either (rule 3).
        assertNull(card(pn(96, 0, q), pn(60, q, q)).lit(0))
    }

    @Test
    fun `a step whose only drawn heads are tied in from the bar before lights nothing`() {
        // C3 struck on beat 1 and held over the bar line (a head tied in on the second bar's first beat), and a C7 struck right
        // there, too far off its staff to be drawn (rule 3): at that bar the page draws a chord of the held bass alone.
        val card = card(pn(48, 0, 5 * q), pn(96, 4 * q, q), pn(60, 6 * q, q))
        val bar = card.steps.indexOfFirst { it.start == PianoTime(4 * q) }
        assertTrue("the step at the bar line has notes: ${card.steps[bar]}", card.steps[bar].notes.isNotEmpty())
        assertTrue("the page draws a chord of only tied heads there", card.page.chords.any { it.start == PianoTime(4 * q) && it.tiedIn.size == it.notes.size })
        assertNull("no struck head is drawn", card.lit(bar))
        assertNotNull("the next step's is", card.lit(bar + 1))
    }

    @Test
    fun `a head higher than the staff's room raises the rectangle, kept inside the card`() {
        // A5, three spaces and a half over the upper staff's top line: the rectangle LIT_AIR over its middle, or the card's top.
        val card = card(pn(81, 0, q), pn(60, q, q))
        val lit = card.lit(0)!!
        val head = card.lines.upper + PianoGeometry.down(PianoPage.place(card.steps[0].notes.single())) * card.lines.gap
        assertTrue("the head ($head) is over the room's top", head - StaffGeometry.LIT_AIR < card.lines.upper - 1.5f * card.lines.gap)
        assertEquals(maxOf(0f, head - StaffGeometry.LIT_AIR), lit.down.start, 0.001f)
        assertTrue("inside the card: ${lit.down}", lit.down.start >= 0f && lit.down.endInclusive <= PianoGeometry.CARD)
    }

    @Test
    fun `a black note's sign is inside what the rectangle holds`() {
        val plain = card(pn(60, 0, q), pn(60, q, q)).lit(0)!!.reach!!
        val sharp = card(pn(61, 0, q), pn(60, q, q)).lit(0)!!.reach!!
        assertEquals("the right side is the head's", plain.endInclusive, sharp.endInclusive, 0.001f)
        assertTrue("the sign adds to the left: ${sharp.start} against ${plain.start}", sharp.start < plain.start - 5f)
    }

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `the rectangle is never narrower than its heads`() {
        val heads = 6f..18f
        assertEquals("no heads: the room", 3f..9f, PianoGeometry.litAcross(3f, 9f, null))
        assertEquals("a room narrower than the heads gives way to them, centered on them", heads, PianoGeometry.litAcross(0f, 7f, heads))
        assertEquals("a room that holds them stands", 0f..30f, PianoGeometry.litAcross(0f, 30f, heads))
        assertEquals("a room wide enough that leaves some out is stretched", 6f..25f, PianoGeometry.litAcross(8f, 25f, heads))
        assertEquals("on either side", -2f..18f, PianoGeometry.litAcross(-2f, 12f, heads))
    }

    @Test
    fun `the rectangle reaches a gap and a half over and under the staves, or a head's air, and stays in the card`() {
        val lines = PianoGeometry.Lines(10f, 21f, 89f)
        assertEquals(6f..144f, PianoGeometry.litDown(lines, 150f, null, 16f))
        assertEquals("a head inside the staves' room changes nothing", 6f..144f, PianoGeometry.litDown(lines, 150f, 30f..120f, 16f))
        assertEquals("a higher head raises it and a lower lowers it", 4f..146f, PianoGeometry.litDown(lines, 150f, 20f..130f, 16f))
        val out = PianoGeometry.litDown(lines, 150f, -20f..200f, 16f)
        assertEquals("never out of the card", 0f, out.start, 0f)
        assertEquals(150f, out.endInclusive, 0f)
    }

    @Test
    fun `a step that ends at a bar line stops where the flute's room does and the next begins after the bar line`() {
        val card = card(pn(60, 0, q), pn(60, 3 * q, q), pn(60, 4 * q, q), pn(60, 5 * q, q))
        assertTrue("a bar line between the flute's fourth and fifth notes", card.marks[4] is LineMark.BarLine)
        val last = card.lit(card.stepAt(3 * q))!!
        val first = card.lit(card.stepAt(4 * q))!!
        assertEquals("the fourth step ends where the bar line's room begins", card.starts[4], last.roomRight, 0.001f)
        assertEquals("the next begins where the bar line's room ends", card.starts[5], first.roomLeft, 0.001f)
        assertEquals("the bar line's room lies between them", StaffGeometry.BAR_SLOT, first.roomLeft - last.roomRight, 0.001f)
    }

    @Test
    fun `under a flute note with a sign the rectangle begins at the note's room with its sign room in, and the step before ends there`() {
        // G4, F#4, G4, G4: the second note carries a sign, its room that much wider on the left.
        val flute = listOf(note(67, HoldLength.QUARTER), note(66, HoldLength.QUARTER), note(67, HoldLength.QUARTER), note(67, HoldLength.QUARTER))
        val card = cardOf(flute, pn(60, 0, q), pn(60, q, q), pn(60, 2 * q, q), pn(60, 3 * q, q))
        val signed = card.marks[1] as LineMark.Step
        assertTrue("the second note has a sign", signed.sign != null)
        val before = card.lit(0)!!
        val on = card.lit(1)!!
        assertEquals("the step under the signed note begins at its room, sign room in", card.starts[1], on.roomLeft, 0.001f)
        assertEquals("the step before ends there", card.starts[1], before.roomRight, 0.001f)
        assertEquals("the signed note's whole room", StaffGeometry.markWidth(signed), on.roomRight - on.roomLeft, 0.001f)
    }

    @Test
    fun `a step across a bar line inside a tied flute note covers that bar line and one that ends at it does not`() {
        // Three quarters and a half that runs over the bar line: one flute step, two pieces and the bar line between.
        val flute = List(3) { note(67, HoldLength.QUARTER) } + note(67, HoldLength.HALF) + List(3) { note(67, HoldLength.QUARTER) }
        val across = cardOf(flute, pn(60, 0, 3 * q), pn(60, 3 * q, 2 * q), pn(60, 5 * q, q))
        val tied = across.marks[3] as LineMark.Step
        assertTrue("a bar line inside the fourth step", tied.parts.contains(LineMark.BarLine))
        val over = across.lit(across.stepAt(3 * q))!!
        assertEquals(across.starts[3], over.roomLeft, 0.001f)
        assertEquals("the step's whole room, the bar line's in it", across.starts[4], over.roomRight, 0.001f)
        // The same note's two beats, one piano step each: the first ends where its piece's room does, the bar line's room is
        // between that and the second's.
        val halves = cardOf(flute, pn(60, 0, 3 * q), pn(60, 3 * q, q), pn(60, 4 * q, q))
        val one = halves.lit(halves.stepAt(3 * q))!!
        val two = halves.lit(halves.stepAt(4 * q))!!
        assertEquals(halves.starts[3] + StaffGeometry.BEAT_WIDTH, one.roomRight, 0.001f)
        assertEquals(StaffGeometry.BAR_SLOT, two.roomLeft - one.roomRight, 0.001f)
    }

    @Test
    fun `a silence shorter than its flute note holds its rest in the rectangle`() {
        // C4 for a quarter and an eighth, then an eighth's silence on the off-beat, then C4: the silence's rest stands at the
        // flute quarter's room end, half of it outside that room.
        val card = card(pn(60, 0, q + q / 2), pn(60, 2 * q, q))
        val silence = card.steps.indexOfFirst { it.notes.isEmpty() && it.start == PianoTime(q + q / 2) }
        assertTrue("the eighth's silence is a step", silence >= 0)
        val lit = card.lit(silence)!!
        val rest = card.drawing.restsX.last()
        assertEquals("its rest stands at the room's right edge", lit.roomRight, rest, 0.001f)
        val half = MusicSymbols.REST_EIGHTH_WIDTH * card.lines.gap * 0.9f / 2
        val across = lit.across(0f, 1f, 1f)
        assertEquals("the rectangle holds the rest's right half", rest + half, across.endInclusive, 0.01f)
        assertEquals("and begins where the room does", lit.roomLeft, across.start, 0.001f)
    }

    @Test
    fun `a silence of several rests holds each of them in the rectangle, wherever the page's scale puts them`() {
        // The same C4 before and after: a silence from the off-beat of beat 2 to the off-beat of beat 3 is two eighth rests, the
        // second standing on the next flute note's head, which is the rectangle's right edge.
        val card = card(pn(60, 0, q + q / 2), pn(60, 2 * q + q / 2, q))
        val silence = card.steps.indexOfFirst { it.notes.isEmpty() && it.start == PianoTime(q + q / 2) }
        val lit = card.lit(silence)!!
        val rests = card.drawing.page.rests.indices.filter { !card.drawing.page.rests[it].wholeBar }
        assertEquals("two rests, held", 2, lit.rests.size)
        val half = MusicSymbols.REST_EIGHTH_WIDTH * card.lines.gap * 0.9f / 2
        // At rest (scale 1) and at twice the row's scale with a drawn dp 1.5 px: a place scales, a glyph's reach does not.
        for ((origin, perDp, dpToPx) in listOf(Triple(0f, 1f, 1f), Triple(30f, 2f, 1.5f))) {
            val across = lit.across(origin, perDp, dpToPx)
            for (i in rests) {
                val x = origin + card.drawing.restsX[i] * perDp
                assertTrue(
                    "rest $i at $x +- ${half * dpToPx} stays in ${across.start}..${across.endInclusive} (perDp $perDp)",
                    x - half * dpToPx >= across.start - 0.01f && x + half * dpToPx <= across.endInclusive + 0.01f,
                )
            }
        }
    }

    /**
     * A flute step widened for its name (2026-12-17, four more languages, the user's pick B) keeps the piano under it: a
     * chord struck with G4 stands on G's head, and one struck with the note after it on that note's.
     */
    @Test
    fun `the piano stays under a widened flute step`() {
        val tune = score(listOf(note(65, HoldLength.QUARTER), note(67, HoldLength.QUARTER), note(69, HoldLength.QUARTER)))
            .copy(piano = PianoPart.of(listOf(pn(55, q, q), pn(62, q, q), pn(57, 2 * q, q))))
        // Sol's name wants more than its beat's room; the others fit.
        val line = nameRooms(StaffLine.of(tune), tune.line.items, 1f) { if (it.midi == 67) 22f else 14f }
        val marks = line.marks
        val starts = StaffGeometry.itemStarts(marks, 1f, 1f)
        val times = PianoGeometry.RowTimes(tune.line.items, marks, starts)
        val drawing = PianoDrawing(PianoPage.of(tune, times::x), tune, times::x, emptyList())
        fun headOf(index: Int): Float {
            val at = marks.indexOfFirst { it is LineMark.Step && it.index == index }
            return starts[at] + StaffGeometry.layout(marks[at] as LineMark.Step).heads[0]
        }
        // Each hand's chord is its own: every chord struck at a time stands on that time's flute head.
        fun chordsAt(ticks: Int) = drawing.page.chords.indices.filter { drawing.page.chords[it].start == PianoTime(ticks) }.map { drawing.chordsX[it] }
        assertTrue("G's step is widened", (marks[1] as LineMark.Step).nameRoom > 0f)
        assertEquals("both hands struck with G", 2, chordsAt(q).size)
        for (x in chordsAt(q)) assertEquals("a chord with G on G's head", headOf(1), x, 0.01f)
        assertEquals("the chord with A on A's head", listOf(headOf(2)), chordsAt(2 * q))
    }
}
