// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.PianoChord
import hr.bertlab.fluteassistant.domain.engrave.PianoPage
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.engrave.StepPart
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.randomKey
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where Play's piano card draws: under the flute's row ([PianoGeometry.RowTimes]), and inside its card ([PianoGeometry.fit]). */
class PianoGeometryTest {

    @Test
    fun `a piano note under a flute note stands at its head's x`() {
        val random = Random(8)
        for (time in TimeSignature.entries) repeat(40) {
            val score = randomScore(random, time, randomKey(random), randomPickup(random, time))
            val tune = score.line.items
            val marks = StaffLine.of(score).marks
            val scale = listOf(1f, 0.96f, 1.2f, 4f / 3f).random(random)
            val starts = StaffGeometry.itemStarts(marks, scale, listOf(1f, 2.625f, 3.5f).random(random))
            val times = PianoGeometry.RowTimes(tune, marks, starts)
            for ((i, mark) in marks.withIndex()) {
                if (mark !is LineMark.Step) continue
                var at = tune.take(mark.index).fold(Duration.ZERO) { sum, item -> sum + item.duration }
                val heads = StaffGeometry.layout(mark).heads
                for ((k, piece) in mark.parts.filterIsInstance<StepPart.Length>().withIndex()) {
                    val head = starts[i] + heads[k]
                    assertEquals("$time, the head of $mark's piece $k", head, times.x(PianoTime.of(at)), 0.001f)
                    // Halfway into a piece is halfway into its room.
                    val half = PianoTime(PianoTime.of(at).ticks + PianoTime.of(piece.length.duration).ticks / 2)
                    val room = StaffGeometry.slotWidth(piece.length)
                    assertEquals("$time, halfway into $mark's piece $k", head + room / 2, times.x(half), 0.001f)
                    at += piece.length.duration
                }
            }
        }
    }

    /** Spaces from a staff's top line down to a note [place]s off its bottom line. */
    private fun down(place: Int) = (8 - place) / 2f

    /**
     * The ink of [places] struck together in one hand, in spaces from its staff's top line: each head half a space over and
     * under its place, and a stem three and a half spaces on from the farthest head, down when the notes stand as far or
     * farther over the middle line as under it, up otherwise; none on a whole note.
     */
    private fun ink(places: List<Int>, stem: Boolean): ClosedFloatingPointRange<Float> {
        val top = down(places.max()) - 0.5f
        val bottom = down(places.min()) + 0.5f
        if (!stem) return top..bottom
        return if (places.max() + places.min() >= 8) top..(down(places.min()) + 3.5f) else (down(places.max()) - 3.5f)..bottom
    }

    @Test
    fun `Play's card keeps the numbers it had before the writing stage shared its code`() {
        // Stage 2 gave fit a room and three airs and PianoPage.of a nearest apart, for the writing stage; Play's card calls
        // them with neither, and must draw as stage 1 did (the review of stage 2): its numbers, and the defaults are them.
        assertEquals(150f, PianoGeometry.CARD)
        assertEquals(2.1f, PianoGeometry.MIN_TOP)
        assertEquals(2.8f, PianoGeometry.MIN_MIDDLE)
        assertEquals(2.1f, PianoGeometry.MIN_BOTTOM)
        assertEquals(12f, PianoPage.MIN_APART)
        val random = Random(3)
        val tune = score(List(20) { rest(HoldLength.WHOLE) })
        val xOf: (PianoTime) -> Float = { it.ticks * 0.6f }
        repeat(100) {
            val notes = List(1 + random.nextInt(30)) { n ->
                val hand = if (random.nextBoolean()) Hand.UPPER else Hand.LOWER
                PianoNote(Pitch.of(random.nextInt(PianoPart.LOWEST, PianoPart.HIGHEST + 1)), PianoTime(24 * n), PianoTime(listOf(12, 16, 24, 48, 96).random(random)), hand)
            }
            val score = tune.copy(piano = PianoPart.of(notes))
            val page = PianoPage.of(score, xOf)
            val apart = PianoPage.of(score, xOf, PianoPage.MIN_APART)
            assertEquals(apart.chords, page.chords)
            assertEquals(apart.rests, page.rests)
            assertEquals(
                PianoGeometry.fit(page, PianoGeometry.CARD, PianoGeometry.MIN_TOP, PianoGeometry.MIN_MIDDLE, PianoGeometry.MIN_BOTTOM),
                PianoGeometry.fit(page),
            )
        }
    }

    @Test
    fun `whatever is drawn is inside the card, and the lines 10 apart where it can be`() {
        val random = Random(9)
        val tune = score(List(60) { rest(HoldLength.WHOLE) })
        val wide: (PianoTime) -> Float = { it.ticks.toFloat() }
        repeat(400) { round ->
            // Single notes within the staves, or chords of two anywhere on the piano.
            val inside = round % 2 == 0
            val notes = List(1 + random.nextInt(60)) { n ->
                val hand = if (random.nextBoolean()) Hand.UPPER else Hand.LOWER
                val midi = when {
                    !inside -> random.nextInt(PianoPart.LOWEST, PianoPart.HIGHEST + 1)
                    hand == Hand.UPPER -> listOf(64, 65, 67, 69, 71, 72, 74, 76, 77).random(random)
                    else -> listOf(43, 45, 47, 48, 50, 52, 53, 55, 57).random(random)
                }
                val start = 48 * if (inside) n else n / 2
                val length = listOf(12, 24, 48, 96, 192).random(random)
                // Inside, each note ends in its bar: one held over a bar line is a second head there, tied in (a chord).
                PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(if (inside) minOf(length, 192 - start % 192) else length), hand)
            }
            val page = PianoPage.of(tune.copy(piano = PianoPart.of(notes)), wide)
            val lines = PianoGeometry.fit(page)
            assertTrue("the gap ${lines.gap}", lines.gap in PianoGeometry.LEAST_GAP..PianoGeometry.LINE_GAP)
            for (chord in page.chords) {
                val top = if (chord.hand == Hand.UPPER) lines.upper else lines.lower
                val places = chord.notes.map { PianoGeometry.place(it) }
                val stem = chord.notes.minOf { it.length.ticks } < PianoTime.PER_QUARTER * 4
                val reach = ink(places, stem)
                val from = top + reach.start * lines.gap
                val to = top + reach.endInclusive * lines.gap
                // With air to the card's edge, which its border takes.
                val air = 6f
                assertTrue("$chord reaches $from to $to in a card of ${PianoGeometry.CARD}", from >= air - 0.01f && to <= PianoGeometry.CARD - air + 0.01f)
                for (y in tiesReach(chord, top, lines.gap)) {
                    assertTrue("$chord: its tie reaches $y in a card of ${PianoGeometry.CARD}", y >= air - 0.01f && y <= PianoGeometry.CARD - air + 0.01f)
                }
            }
            if (inside) {
                assertEquals(PianoGeometry.LINE_GAP, lines.gap, 0.001f)
                assertEquals(21f, lines.upper, 0.001f)
                assertEquals(89f, lines.lower, 0.001f)
            }
        }
    }

    /** Where [chord]'s ties reach, in dp from the card's top: the far side of each arc, its line's half width too. */
    private fun tiesReach(chord: PianoChord, top: Float, gap: Float): List<Float> {
        val side = if (PianoGeometry.stemDown(chord)) -1 else 1
        return chord.notes.filter { it.pitch.midi in chord.tiedIn }.map { note ->
            top + (down(PianoGeometry.place(note)) + side * (PianoGeometry.TIE_OFF + PianoGeometry.TIE_RISE / 2)) * gap + side * PianoGeometry.TIE_WIDTH / 2
        }
    }

    @Test
    fun `a tie's arc is inside the card with its air, as the heads are`() {
        // The lowest note drawn, G1, held over a bar line (its arc under it), and the highest, F6 (its arc over it).
        val tune = score(List(4) { rest(HoldLength.WHOLE) })
        for (note in listOf(PianoNote(Pitch.of(31), PianoTime(96), PianoTime(192), Hand.LOWER), PianoNote(Pitch.of(89), PianoTime(96), PianoTime(192), Hand.UPPER))) {
            val page = PianoPage.of(tune.copy(piano = PianoPart.of(listOf(note))), { it.ticks.toFloat() })
            val lines = PianoGeometry.fit(page)
            val tied = page.chords.filter { it.tiedIn.isNotEmpty() }
            assertEquals(1, tied.size)
            for (chord in tied) {
                for (y in tiesReach(chord, if (chord.hand == Hand.UPPER) lines.upper else lines.lower, lines.gap)) {
                    assertTrue("$chord: its tie reaches $y in a card of ${PianoGeometry.CARD}", y >= PianoGeometry.EDGE - 0.01f && y <= PianoGeometry.CARD - PianoGeometry.EDGE + 0.01f)
                }
            }
        }
    }

    /** Stage 3: Play's own `duetScale` went with its card; the cap it had stays the page's, a high tune no taller than one to c³. */
    @Test
    fun `duetCap is 1_2, and 0_96 for c4`() {
        assertEquals(1.2f, StaffGeometry.duetCap(0f), 0.001f)
        assertEquals(0.96f, StaffGeometry.duetCap(StaffGeometry.HIGH_ROOM), 0.005f)
        assertEquals(1.2f * 257f / (257f + 27f), StaffGeometry.duetCap(27f), 0.001f)
    }

    // ---- On a phone on its side (stage 5, ruling R1) ----

    @Test
    fun `the piano's least lines are 112_5 tall`() {
        assertEquals(112.5f, PianoGeometry.LEAST_CARD, 0.001f)
    }

    @Test
    fun `a plain piano on its side is 112_5`() {
        val tune = score(List(8) { rest(HoldLength.WHOLE) })
        val notes = List(16) { n ->
            val hand = if (n % 2 == 0) Hand.UPPER else Hand.LOWER
            val midi = if (hand == Hand.UPPER) listOf(64, 67, 71, 74).random(Random(n)) else listOf(43, 47, 50, 53).random(Random(n))
            // Whole notes, no stem: the heads alone, inside the staves.
            PianoNote(Pitch.of(midi), PianoTime(192 * (n / 2)), PianoTime(192), hand)
        }
        val page = PianoPage.of(tune.copy(piano = PianoPart.of(notes)), { it.ticks.toFloat() })
        assertEquals(112.5f, PianoGeometry.sidewaysHeight(page), 0.001f)
        assertEquals(PianoGeometry.LEAST_GAP, PianoGeometry.fit(page, PianoGeometry.sidewaysHeight(page)).gap, 0.001f)
    }

    /**
     * A part reaching far over or under its staves takes what its lines need at the least gap, never more than Play's card:
     * whatever is drawn is inside with its air, and, short of the card, the staves keep their room between them.
     */
    @Test
    fun `a piano reaching far over and under its staves takes what its lines need, never more than the card`() {
        val random = Random(11)
        val tune = score(List(60) { rest(HoldLength.WHOLE) })
        val wide: (PianoTime) -> Float = { it.ticks.toFloat() }
        var under = 0
        var over = 0
        repeat(400) {
            val notes = List(1 + random.nextInt(30)) { n ->
                val hand = if (random.nextBoolean()) Hand.UPPER else Hand.LOWER
                PianoNote(Pitch.of(random.nextInt(PianoPart.LOWEST, PianoPart.HIGHEST + 1)), PianoTime(48 * n), PianoTime(listOf(12, 24, 48, 96).random(random)), hand)
            }
            val page = PianoPage.of(tune.copy(piano = PianoPart.of(notes)), wide)
            val height = PianoGeometry.sidewaysHeight(page)
            assertTrue("$height", height >= PianoGeometry.LEAST_CARD - 0.001f && height <= PianoGeometry.CARD + 0.001f)
            val lines = PianoGeometry.fit(page, height)
            assertTrue("the gap ${lines.gap}", lines.gap >= PianoGeometry.LEAST_GAP - 0.001f)
            for (chord in page.chords) {
                val top = if (chord.hand == Hand.UPPER) lines.upper else lines.lower
                val stem = chord.notes.minOf { it.length.ticks } < PianoTime.PER_QUARTER * 4
                val reach = ink(chord.notes.map { PianoGeometry.place(it) }, stem)
                val from = top + reach.start * lines.gap
                val to = top + reach.endInclusive * lines.gap
                assertTrue("$chord reaches $from to $to in $height", from >= 6f - 0.01f && to <= height - 6f + 0.01f)
            }
            if (height < PianoGeometry.CARD) {
                under++
                assertTrue("the staves keep their room", lines.lower - lines.upper >= (4f + PianoGeometry.MIN_MIDDLE) * lines.gap - 0.01f)
            } else {
                over++
            }
        }
        assertTrue("some pages short of the card ($under) and some at it ($over)", under > 20 && over > 20)
    }

    /**
     * The height asked before the row is laid out counts every note, one the row may leave out too (rule 1, two moments of a
     * hand under 12 dp apart): the row's own spacing may draw it. Counted at a dp a tick, a note under a sixteenth after another
     * was left out, and three ledger lines over the staff it was drawn out of the room its lines were given (the review of 2026-12-22).
     */
    @Test
    fun `a scores lines on its side hold a note closer than a sixteenth to the one before it`() {
        val tune = score(List(4) { rest(HoldLength.WHOLE) })
        val notes = listOf(
            PianoNote(Pitch.of(72), PianoTime(0), PianoTime(8), Hand.UPPER),
            PianoNote(Pitch.of(88), PianoTime(8), PianoTime(8), Hand.UPPER), // a triplet sixteenth on, e3
        )
        val duet = tune.copy(piano = PianoPart.of(notes))
        val drawn = PianoPage.of(duet, { it.ticks * 2.5f })
        assertEquals("a row this wide draws both", 2, drawn.chords.size)
        val needed = PianoGeometry.sidewaysHeight(drawn)
        assertTrue("the high note needs more than the least: $needed", needed > PianoGeometry.LEAST_CARD + 10f)
        assertTrue("asked ${PianoGeometry.sidewaysHeight(duet)}, drawn in $needed", PianoGeometry.sidewaysHeight(duet) >= needed - 0.001f)
    }

    /** A fast high note in a duet of four bars of rests, and its page on a row [perTick] dp a tick at a scale. */
    private val fastHigh = score(List(4) { rest(HoldLength.WHOLE) }).copy(
        piano = PianoPart.of(
            listOf(
                PianoNote(Pitch.of(72), PianoTime(0), PianoTime(8), Hand.UPPER),
                PianoNote(Pitch.of(88), PianoTime(8), PianoTime(8), Hand.UPPER), // a triplet sixteenth on, e3
            ),
        ),
    )
    private fun fastHighAt(perTick: Float): (Float) -> PianoPage = { scale -> PianoPage.of(fastHigh, { it.ticks * perTick * scale }) }

    /** The page's scale for lines a height tall, as the first screen's goes: the taller the lines, the smaller the page. */
    private fun scaleFor(height: Float): Float = (200f - height) / 100f

    /**
     * Counting every note is enough at any scale, and too much where the row leaves the note out: the page was drawn smaller
     * for a note it did not draw. The first screen asks with its own scale and row: what that row draws is what the lines need.
     */
    @Test
    fun `a scores lines on its side take no room for a note its row leaves out`() {
        val every = PianoGeometry.sidewaysHeight(fastHigh)
        assertTrue("the high note alone makes them taller: $every", every > PianoGeometry.LEAST_CARD + 10f)
        // A dp a tick at the page's full size: 8 ticks on is under 12 dp at every scale here, and the note is left out.
        assertEquals(PianoGeometry.LEAST_CARD, PianoGeometry.sidewaysHeight(fastHigh, ::scaleFor, fastHighAt(1f)), 0.001f)
    }

    /** Where the row draws the note, the lines hold it: at the scale that leaves, and at the larger one fewer lines would leave. */
    @Test
    fun `a scores lines on its side hold a note its row draws`() {
        val every = PianoGeometry.sidewaysHeight(fastHigh)
        // 4 dp a tick: 8 ticks on is 32 dp at the page's size, drawn at every scale here.
        assertEquals(every, PianoGeometry.sidewaysHeight(fastHigh, ::scaleFor, fastHighAt(4f)), 0.001f)
        // 1.9 dp a tick: left out on the page the taller lines leave (15.2 dp x 0.71 is under 12), drawn on the larger page
        // lower lines would leave (x 0.875 is over 12): the lower lines would not hold it, so the taller are kept.
        val small = scaleFor(every)
        val large = scaleFor(PianoGeometry.LEAST_CARD)
        assertTrue("left out at $small", fastHighAt(1.9f)(small).chords.size == 1)
        assertTrue("drawn at $large", fastHighAt(1.9f)(large).chords.size == 2)
        assertEquals(every, PianoGeometry.sidewaysHeight(fastHigh, ::scaleFor, fastHighAt(1.9f)), 0.001f)
    }

    // The fixed part: the clefs and the time's figures (the review of 2026-12-22).

    /**
     * The figures stand at the flute's place for them, which shrinks with the page, and the notes begin at the flute's clip,
     * while the piano's lines never stand closer than [PianoGeometry.LEAST_GAP]. On a phone on its side, the page drawn down to
     * [PageGeometry.SIDEWAYS_LEAST], the clefs sized by the lines alone stood under the figures (at 0.38 by 5.6 dp). They are
     * drawn smaller there, the figures with them: clear of each other and of the notes at every size of the page.
     */
    @Test
    fun `the piano's time figures stand clear of its clefs and of the notes at every size of the page`() {
        for (fifths in -7..7) for (gap in listOf(PianoGeometry.LEAST_GAP, 8.6f, PianoGeometry.LINE_GAP)) {
            val key = KeySignature(fifths)
            var scale = PageGeometry.SIDEWAYS_LEAST
            while (scale <= StaffGeometry.DUET_SCALE + 0.001f) {
                val x = StaffGeometry.signatureX(key) * scale
                val clip = StaffGeometry.notesClip(key) * scale
                val signs = PianoGeometry.signGap(gap, x, clip)
                val says = "$fifths signs, lines $gap apart, the page at $scale, drawn as for $signs"
                assertTrue(says, signs > 3f && signs <= gap)
                val clefAir = x - PianoGeometry.figureHalf(signs) - PianoGeometry.clefRight(signs, gap)
                assertTrue("$says: $clefAir dp between the clef and the figures", clefAir >= PianoGeometry.FIGURE_AIR - 0.001f)
                val notesAir = clip - x - PianoGeometry.figureHalf(signs)
                assertTrue("$says: $notesAir dp between the figures and the notes", notesAir >= PianoGeometry.NOTES_AIR - 0.001f)
                scale += 0.01f
            }
        }
    }

    /** Upright the page is never under [PageGeometry.LEAST_SCALE], and the writing stage is at 1: there nothing is smaller than it was. */
    @Test
    fun `the piano's clefs and figures keep their size wherever the page is upright`() {
        for (fifths in -7..7) for (gap in listOf(PianoGeometry.LEAST_GAP, 8.6f, PianoGeometry.LINE_GAP)) {
            val key = KeySignature(fifths)
            var scale = PageGeometry.LEAST_SCALE
            while (scale <= StaffGeometry.DUET_SCALE + 0.001f) {
                assertEquals(gap, PianoGeometry.signGap(gap, StaffGeometry.signatureX(key) * scale, StaffGeometry.notesClip(key) * scale), 0f)
                scale += 0.01f
            }
        }
    }

    /**
     * Where the row draws every note (here a quarter apart, 18 dp at the closest spacing), the lines are as tall whatever the
     * row's spacing: the every-note height, and what the first screen asks with its scale and row is the same. Since
     * 2026-12-22 the height goes by the row where it leaves a note out (the tests of a fast high note above); until then
     * this was the whole rule, asked before the row was laid out (stage 5).
     */
    @Test
    fun `a scores lines on its side are as tall whatever the rows spacing, where the row draws every note`() {
        val random = Random(5)
        val tune = score(List(20) { rest(HoldLength.WHOLE) })
        repeat(100) {
            val notes = List(1 + random.nextInt(20)) { n ->
                val hand = if (random.nextBoolean()) Hand.UPPER else Hand.LOWER
                PianoNote(Pitch.of(random.nextInt(PianoPart.LOWEST, PianoPart.HIGHEST + 1)), PianoTime(48 * n), PianoTime(listOf(12, 24, 48, 96).random(random)), hand)
            }
            val duet = tune.copy(piano = PianoPart.of(notes))
            for (spacing in listOf(0.37f, 1f, 2.5f)) {
                assertEquals(
                    PianoGeometry.sidewaysHeight(PianoPage.of(duet, { it.ticks * spacing })),
                    PianoGeometry.sidewaysHeight(duet),
                    0.001f,
                )
                assertEquals(
                    "asked with the scale and the row",
                    PianoGeometry.sidewaysHeight(duet),
                    PianoGeometry.sidewaysHeight(duet, ::scaleFor) { PianoPage.of(duet, { it.ticks * spacing }) },
                    0.001f,
                )
            }
        }
    }
}
