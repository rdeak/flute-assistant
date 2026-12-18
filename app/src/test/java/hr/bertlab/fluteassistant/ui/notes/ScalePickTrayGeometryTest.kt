// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.notes.ScalePickTrayGeometry.Cell
import hr.bertlab.fluteassistant.ui.notes.ScalePickTrayGeometry.KindMark
import hr.bertlab.fluteassistant.ui.notes.ScalePickTrayGeometry.More
import hr.bertlab.fluteassistant.ui.notes.ScalePickTrayGeometry.Thing
import hr.bertlab.fluteassistant.ui.notes.ScalePickTrayGeometry.Tray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which bead stands in which row of the scales game's Pick button (2026-12-08, spec
 * `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The tray" and "A phone on its side"): the rows of the tray upright
 * and of the corner button on a phone's side, as plain lists of cells.
 */
class ScalePickTrayGeometryTest {

    private val scales = ScaleItems.of(ScaleKind.SCALE)
    private val arpeggios = ScaleItems.of(ScaleKind.ARPEGGIO)
    private val chromatic = ScaleItems.of(ScaleKind.CHROMATIC)
    private val sevenths = ScaleItems.of(ScaleKind.SEVENTH)
    private fun marks(row: List<Cell>) = row.filterIsInstance<KindMark>().map { it.kind }
    private fun things(tray: Tray) = tray.rows.flatten().filterIsInstance<Thing>().map { it.item }

    /**
     * A corner tray's rows by kind: a kind's first row begins with its mark and no other row does, a kind's further rows begin with
     * one of its things, and every thing stands in its own kind's rows. [kinds] are the kinds' marks in the order they stand.
     */
    private fun assertKindsLedByTheirMark(tray: Tray, kinds: List<ScaleKind>) {
        var current: ScaleKind? = null
        val marked = mutableListOf<ScaleKind>()
        tray.rows.forEach { row ->
            val first = row.first()
            if (first is KindMark) {
                current = first.kind
                marked += first.kind
            } else {
                assertTrue("a further row begins with a thing", first is Thing)
            }
            assertTrue("a mark only begins a row", row.drop(1).none { it is KindMark })
            row.filterIsInstance<Thing>().forEach { assertEquals(current, it.item.kind) }
        }
        assertEquals(kinds, marked)
    }

    /** A 12 dp bead widened into a pill (fixed do's "Sol" at its label's floor, 2026-12-17) counts its own width in its row. */
    @Test
    fun `a bead widened into a pill takes its own width`() {
        val row = listOf(KindMark(ScaleKind.SCALE), Thing(scales[0]), Thing(scales[1]))
        val squares = Tray(12f, 2f, 3f, indent = true, rows = listOf(row))
        val widened = squares.copy(wide = mapOf(scales[1] to 14.6f))
        assertEquals(squares.widthOf(row) + 2.6f, widened.widthOf(row), 0.001f)
    }

    /** Every row the corner and the tray lay out with beads widened into pills keeps to its room, and every thing is in them. */
    @Test
    fun `rows of widened beads keep to their room`() {
        val chosen = scales + arpeggios + chromatic + sevenths
        val pills: (ScaleItem, Float) -> Float = { item, bead -> if (scales.indexOf(item) % 3 == 0) bead * 1.4f else bead }
        val corner = ScalePickTrayGeometry.corner(chosen, 82f, 1000f, pills)
        corner.rows.forEach { assertTrue("a corner row ${corner.widthOf(it)} in 82", corner.widthOf(it) <= 82f + 0.001f) }
        assertEquals(chosen, things(corner))
        assertKindsLedByTheirMark(corner, ScaleKind.entries)
        val tray = ScalePickTrayGeometry.tray(chosen, 176f, pills)
        tray.rows.forEach { assertTrue("a tray row ${tray.widthOf(it)} in 176", tray.widthOf(it) <= 176f + 0.001f) }
        assertEquals(chosen, things(tray))
    }

    @Test
    fun `one thing is its kind's mark and its bead`() {
        val tray = ScalePickTrayGeometry.tray(scales.take(1), 259f)
        assertEquals(listOf(listOf(KindMark(ScaleKind.SCALE), Thing(scales[0]))), tray.rows)
        assertEquals(20f, tray.bead, 0f); assertEquals(0f, ScalePickTrayGeometry.growth(tray), 0f)
        assertEquals(4f, tray.gap, 0f); assertEquals(5f, tray.rowGap, 0f); assertFalse(tray.indent)
    }

    @Test
    fun `seven things of three kinds are one row on a 411 dp phone and two in Croatian on a 360 dp one`() {
        val chosen = scales.take(4) + arpeggios.take(2) + chromatic.take(1)
        val wide = ScalePickTrayGeometry.tray(chosen, 259f)
        assertEquals(1, wide.rows.size); assertEquals(252f, wide.widthOf(wide.rows[0]), 0.01f)
        val narrow = ScalePickTrayGeometry.tray(chosen, 176f)
        assertEquals(listOf(listOf(ScaleKind.SCALE), listOf(ScaleKind.ARPEGGIO, ScaleKind.CHROMATIC)), narrow.rows.map(::marks))
        assertEquals(20f, narrow.bead, 0f); assertEquals(0f, ScalePickTrayGeometry.growth(narrow), 0f)
    }

    /**
     * Given a pixel's size, a row is counted as the screen draws it: every cell and gap a whole number of pixels, each rounded up
     * (2026-12-17, four more languages: at 2.625 pixels a dp a French tray's second row, 186 dp counted, was drawn 186.67 and ran
     * past its room). The beads keep their sizes; only where a row breaks changes.
     */
    @Test
    fun `with a pixel's size a row is counted in whole pixels`() {
        val chosen = scales.take(7) + arpeggios.take(4) + chromatic.take(1) + sevenths.take(1)
        val inDp = ScalePickTrayGeometry.tray(chosen, 186.3f)
        assertEquals(listOf(listOf(ScaleKind.SCALE), listOf(ScaleKind.ARPEGGIO, ScaleKind.CHROMATIC, ScaleKind.SEVENTH)), inDp.rows.map(::marks))
        val inPixels = ScalePickTrayGeometry.tray(chosen, 186.3f, pixel = 1 / 2.625f)
        assertEquals(listOf(listOf(ScaleKind.SCALE), listOf(ScaleKind.ARPEGGIO, ScaleKind.CHROMATIC), listOf(ScaleKind.SEVENTH)), inPixels.rows.map(::marks))
        assertEquals(16f, inPixels.bead, 0f)
        assertEquals(3f, inPixels.gap, 0f)
    }

    /**
     * The beads' room less the tray's insets as drawn at 2.625 pixels a dp: 17 dp of outline and side 45 px each end, the backpack 53, its
     * gap 11, the rule's air 29 each side and the rule 4, 82.29 dp where the plain dp make 81.5.
     */
    @Test
    fun `with a pixel's size the beads' room takes the insets in whole pixels`() {
        assertEquals(320f - 62f - 81.5f, ScalePickTrayGeometry.beadsRoom(320f, 62f), 0.001f)
        assertEquals(320f - 62f - (2 * 45 + 53 + 11 + 2 * 29 + 4) / 2.625f, ScalePickTrayGeometry.beadsRoom(320f, 62f, pixel = 1 / 2.625f), 0.001f)
    }

    @Test
    fun `a kind that fits a row starts the next one whole`() {
        val tray = ScalePickTrayGeometry.tray(scales.take(7) + arpeggios.take(4) + chromatic.take(1) + sevenths.take(1), 259f)
        assertEquals(listOf(listOf(ScaleKind.SCALE), listOf(ScaleKind.ARPEGGIO, ScaleKind.CHROMATIC, ScaleKind.SEVENTH)), tray.rows.map(::marks))
    }

    @Test
    fun `a kind that fits a row is never split, at any width`() {
        val chosen = scales.take(4) + arpeggios.take(2) + chromatic.take(1) + sevenths.take(1)
        (150..400 step 3).forEach { width ->
            val tray = ScalePickTrayGeometry.tray(chosen, width.toFloat())
            ScaleKind.entries.forEach { kind ->
                val rowsOfKind = tray.rows.indices.filter { r ->
                    tray.rows[r].any { (it is KindMark && it.kind == kind) || (it is Thing && it.item.kind == kind) }
                }
                assertEquals("$width: $kind stands in one row", 1, rowsOfKind.size)
            }
            assertEquals("$width: everything, in order", chosen, things(tray))
        }
    }

    @Test
    fun `a kind of one thing whose mark ends the row goes to the next row with its mark`() {
        // Eight scales are a mark and eight beads, 9 x 20 + 8 x 4 = 212 dp of 259. The arpeggio's mark would still fit after them
        // (212 + 12 + 20 = 244) but not its bead (244 + 4 + 20 = 268), so its mark and bead start the next row.
        val tray = ScalePickTrayGeometry.tray(scales.take(8) + arpeggios.take(1), 259f)
        assertEquals(
            listOf(
                listOf<Cell>(KindMark(ScaleKind.SCALE)) + scales.take(8).map(::Thing),
                listOf(KindMark(ScaleKind.ARPEGGIO), Thing(arpeggios[0])),
            ),
            tray.rows,
        )
    }

    @Test
    fun `a kind longer than a row goes on in the next and no mark ends a row`() {
        val tray = ScalePickTrayGeometry.tray(scales, 259f)                 // seventeen: a mark and nine, then eight
        assertEquals(listOf(10, 8), tray.rows.map { it.size }); assertEquals(20f, tray.bead, 0f)
        (150..400 step 3).forEach { width ->
            val any = ScalePickTrayGeometry.tray(ScaleItems.ALL, width.toFloat())
            any.rows.forEach { row ->
                assertFalse("$width: a mark ends a row", row.last() is KindMark)
                assertTrue("$width: a row fits", any.widthOf(row) <= width + 0.01f)
            }
            assertEquals("$width: everything, in order", ScaleItems.ALL, things(any))
            assertTrue("$width: never the plain bead", any.rows.flatten().none { it is More })
        }
    }

    @Test
    fun `more than two rows makes the beads 16 dp and the tray taller`() {
        val tray = ScalePickTrayGeometry.tray(scales + arpeggios, 259f)
        assertEquals(16f, tray.bead, 0f); assertEquals(3, tray.rows.size)
        assertEquals(13f, ScalePickTrayGeometry.growth(tray), 0.01f)       // 3 x 16 + 2 x 5 = 58, over 45
        assertEquals(3f, tray.gap, 0f); assertEquals(5f, tray.rowGap, 0f); assertFalse(tray.indent)
        val all = ScalePickTrayGeometry.tray(ScaleItems.ALL, 259f)
        assertEquals(16f, all.bead, 0f); assertEquals(4, all.rows.size); assertEquals(34f, ScalePickTrayGeometry.growth(all), 0.01f)
    }

    @Test
    fun `beads of 16 dp can be two rows and the tray no taller`() {
        // Seventeen scales and the four chromatic scales in 259 dp. At 20 dp the scales are a mark and nine, then eight, 188 dp, and the
        // chromatic kind (116 dp) does not fit what is left: a third row. At 16 dp they are a mark and twelve, then five, 92 dp, and the
        // chromatic kind (5 x 16 + 4 x 3 = 92 dp, after 12 dp of air) fits: two rows, 2 x 16 + 5 = 37 dp, under the 45 of the home height.
        val tray = ScalePickTrayGeometry.tray(scales + chromatic, 259f)
        assertEquals(2, tray.rows.size); assertEquals(16f, tray.bead, 0f)
        assertEquals(0f, ScalePickTrayGeometry.growth(tray), 0f)
    }

    @Test
    fun `the corner gives each kind its row`() {
        val chosen = scales.take(4) + arpeggios.take(2) + chromatic.take(1)
        val wide = ScalePickTrayGeometry.corner(chosen, 98f, 228f)          // the 116 dp column: three beads a row
        assertEquals(listOf(4, 1, 3, 2), wide.rows.map { it.size }); assertEquals(20f, wide.bead, 0f); assertTrue(wide.indent)
        assertEquals(4f, wide.gap, 0f); assertEquals(4f, wide.rowGap, 0f)
        assertKindsLedByTheirMark(wide, listOf(ScaleKind.SCALE, ScaleKind.ARPEGGIO, ScaleKind.CHROMATIC))
        val short = ScalePickTrayGeometry.corner(chosen, 82f, 228f)         // the 100 dp column: two a row
        assertEquals(listOf(3, 2, 3, 2), short.rows.map { it.size })
        short.rows.forEach { assertTrue(short.widthOf(it) <= 82f + 0.01f) }
        // A mark and two beads are 3 x 20 + 2 x 4 = 68 dp; the next row's two beads stand under theirs, 24 dp in: 24 + 2 x 20 + 4 = 68.
        assertEquals(68f, short.widthOf(short.rows[0]), 0.01f); assertEquals(68f, short.widthOf(short.rows[1]), 0.01f)
        assertKindsLedByTheirMark(short, listOf(ScaleKind.SCALE, ScaleKind.ARPEGGIO, ScaleKind.CHROMATIC))
    }

    @Test
    fun `the corner takes the largest beads that fit its room and shows everything where it can`() {
        val all = ScalePickTrayGeometry.corner(ScaleItems.ALL, 82f, 228f)   // the question, a 360 dp window
        assertEquals(12f, all.bead, 0f); assertEquals(ScaleItems.ALL, things(all)); assertTrue(all.height <= 228f)
        assertEquals(2f, all.gap, 0f); assertEquals(4f, all.rowGap, 0f); assertTrue(all.indent)
        assertKindsLedByTheirMark(all, ScaleKind.entries)
        val thirteen = scales.take(7) + arpeggios.take(4) + chromatic.take(1) + sevenths.take(1)
        assertEquals(20f, ScalePickTrayGeometry.corner(thirteen, 98f, 228f).bead, 0f)        // seven rows of three, 164 dp
        assertEquals(16f, ScalePickTrayGeometry.corner(thirteen, 82f, 150f).bead, 0f)        // eight rows at 20 are 188 dp; seven at 16 are 136
        assertEquals(12f, ScalePickTrayGeometry.corner(thirteen, 82f, 77f).bead, 0f)          // the summary: five rows, 76 dp
        assertEquals(thirteen, things(ScalePickTrayGeometry.corner(thirteen, 82f, 77f)))
    }

    @Test
    fun `where even the smallest beads do not fit the corner ends in the plain bead`() {
        val tray = ScalePickTrayGeometry.corner(ScaleItems.ALL, 82f, 77f)   // the summary on its side, everything chosen
        assertEquals(12f, tray.bead, 0f); assertTrue(tray.height <= 77f)
        assertEquals(More, tray.rows.last().last())
        assertEquals(1, tray.rows.flatten().count { it is More })
        assertEquals(ScaleItems.ALL.take(things(tray).size), things(tray))  // what fits, from the start, in order
        assertTrue(ScalePickTrayGeometry.corner(ScaleItems.ALL, 82f, 5f).rows.size == 1)   // never no row
        // 77 dp keeps five rows of 12 dp (5 x 12 + 4 x 4 = 76): the scales' four and the arpeggios' first. Its mark and five beads are
        // 6 x 12 + 5 x 2 = 82 dp, the whole width, so no cell is left for the plain bead: it takes the fifth bead's place.
        assertEquals(5, tray.rows.size)
        assertEquals(listOf<Cell>(KindMark(ScaleKind.ARPEGGIO)) + arpeggios.take(4).map(::Thing) + More, tray.rows.last())
        assertEquals(scales + arpeggios.take(4), things(tray))              // twenty-one things
        // The cut is at 76 dp exactly: 76 keeps five rows too, 75 keeps four. The fourth row is the scales' last two beads, 14 + 2 x 12 + 2
        // = 40 dp with the indent, and 54 dp with a third cell, so the plain bead follows them and no scale is left out.
        assertEquals(5, ScalePickTrayGeometry.corner(ScaleItems.ALL, 82f, 76f).rows.size)
        val four = ScalePickTrayGeometry.corner(ScaleItems.ALL, 82f, 75f)
        assertEquals(4, four.rows.size)
        assertEquals(listOf(Thing(scales[15]), Thing(scales[16]), More), four.rows.last())
        assertEquals(scales, things(four))
    }

    @Test
    fun `the plain bead stands after the last thing kept where its row has room for one more cell`() {
        // Six scales, six arpeggios, the four chromatic scales and one seventh at 12 dp in 82 are six rows (a mark and five, one, a mark
        // and five, one, a mark and four, a mark and one), 6 x 12 + 5 x 4 = 92 dp, over 77: five are kept. The fifth, the chromatic scales',
        // is five cells, 5 x 12 + 4 x 2 = 68 dp, and a sixth is 6 x 12 + 5 x 2 = 82 dp, which fits: the plain bead follows the fourth
        // chromatic scale, and the seventh is the one thing left out.
        val chosen = scales.take(6) + arpeggios.take(6) + chromatic + sevenths.take(1)
        val tray = ScalePickTrayGeometry.corner(chosen, 82f, 77f)
        assertEquals(12f, tray.bead, 0f); assertEquals(5, tray.rows.size)
        assertEquals(listOf<Cell>(KindMark(ScaleKind.CHROMATIC)) + chromatic.map(::Thing) + More, tray.rows.last())
        assertEquals(chosen.dropLast(1), things(tray))
        assertEquals(82f, tray.widthOf(tray.rows.last()), 0.01f)
    }

    @Test
    fun `the plain bead stands only where a thing is hidden`() {
        // Two scales are one row of 12 dp, a mark and two beads, taller than 5 dp. The cut keeps that row, the only one there is, and
        // drops nothing, so there is no plain bead. Everything chosen in the same room does drop things and ends in one.
        val one = ScalePickTrayGeometry.corner(scales.take(2), 82f, 5f)
        assertEquals(listOf(listOf(KindMark(ScaleKind.SCALE), Thing(scales[0]), Thing(scales[1]))), one.rows)
        assertEquals(12f, one.bead, 0f)
        assertTrue(one.rows.flatten().none { it is More })
        val all = ScalePickTrayGeometry.corner(ScaleItems.ALL, 82f, 5f)
        assertEquals(1, all.rows.size); assertEquals(More, all.rows.last().last())
    }

    @Test
    fun `the beads' room is the row less the tray's insets and its word`() {
        // Both ends' 3 dp outline and 14 dp of air, the 20 dp backpack, 4 to the word, 11 either side of the 1.5 dp rule.
        assertEquals(81.5f, ScalePickTrayGeometry.INSETS, 0.001f)
        assertEquals("a 411 dp phone in English: its row 371 dp, \"Pick\" 33", 256.5f, ScalePickTrayGeometry.beadsRoom(371f, 33f), 0.001f)
        assertEquals("a 360 dp phone in Croatian: its row 320 dp, \"Odaberi\" 62", 176.5f, ScalePickTrayGeometry.beadsRoom(320f, 62f), 0.001f)
        // Each part counts: a tray whose word were 10 dp wider would have 10 dp less for the beads.
        assertEquals(246.5f, ScalePickTrayGeometry.beadsRoom(371f, 43f), 0.001f)
    }

    @Test
    fun `the tray is the name button's face and shadow and costs 72 dp under the hero row`() {
        assertEquals(60f, ScalePickTrayGeometry.FACE, 0f); assertEquals(4f, ScalePickTrayGeometry.DEPTH, 0f)
        assertEquals("half the 60 dp face, whatever the tray's height", 30f, ScalePickTrayGeometry.FACE_CORNER, 0f)
        assertEquals("the hero row's 76 dp less a 60 dp face and its shadow, halved", 6f, ScalePickTrayGeometry.HERO_FOOT, 0f)
        // Over the face: what is left of the 8 dp under the name button's shadow once the hero row's own foot is counted; under the
        // shadow the same foot again, so the card stands as far under the tray as under the notes' Pick.
        val over = ScalePickTrayGeometry.UNDER_NAME - ScalePickTrayGeometry.HERO_FOOT
        assertEquals(2f, over, 0f)
        assertEquals(72f, over + ScalePickTrayGeometry.FACE + ScalePickTrayGeometry.DEPTH + ScalePickTrayGeometry.HERO_FOOT, 0f)
        // The ring reaches 3.5 dp past a 20 dp bead: the widths of the 20 dp bead, which a smaller bead's ring takes the same share of.
        assertEquals(3.5f, ScalePickTrayGeometry.RING_SUN + ScalePickTrayGeometry.RING_INK, 0f)
    }

    /**
     * The ring's two widths are the same share of every bead (2026-12-08: a 12 dp bead's ring of 3.5 dp lay 1.5 dp over each neighbour across
     * the corner's 2 dp gap): 2 dp of the sun's yellow and 1.5 of ink round a 20 dp bead, 1.6 and 1.2 round a 16 dp one, 1.2 and 0.9 round a
     * 12 dp one. Each ring reaches no more than a tenth of a dp past the gap it stands in: 3.5 in 4, 2.8 in 3, 2.1 in 2.
     */
    @Test
    fun `the ring is the same share of the bead at 20, 16 and 12 dp`() {
        listOf(
            Triple(ScalePickTrayGeometry.BEAD, 2f to 1.5f, ScalePickTrayGeometry.BEAD_GAP),
            Triple(ScalePickTrayGeometry.BEAD_SMALL, 1.6f to 1.2f, ScalePickTrayGeometry.BEAD_SMALL_GAP),
            Triple(ScalePickTrayGeometry.BEAD_LEAST, 1.2f to 0.9f, ScalePickTrayGeometry.BEAD_LEAST_GAP),
        ).forEach { (bead, widths, gap) ->
            assertEquals("the sun's yellow round a $bead dp bead", widths.first, ScalePickTrayGeometry.ringSun(bead), 0.001f)
            assertEquals("the ink round a $bead dp bead", widths.second, ScalePickTrayGeometry.ringInk(bead), 0.001f)
            val reach = ScalePickTrayGeometry.ringSun(bead) + ScalePickTrayGeometry.ringInk(bead)
            // A tenth of a dp past the gap at the most (the 12 dp bead's 2.1 over its 2), with room for the floats' rounding.
            assertTrue("the ring of a $bead dp bead reaches $reach dp, its gap is $gap", reach <= gap + 0.11f)
        }
    }

    // ---- The corner button on a phone's side (2026-12-08, "A phone on its side"): its face, its air, the room its rows get ----

    private val sevenThings = scales.take(4) + arpeggios.take(2) + chromatic.take(1)
    private val thirteenThings = scales.take(7) + arpeggios.take(4) + chromatic.take(1) + sevenths.take(1)

    /**
     * The column's room as the screen has it, which a test must restate: the page's margin twice and the column's padding, 6 above and 8
     * below (`SidewaysPage`'s own figures), less the ⬅️ (`BackRowHeight`) and, on the summary, Again, which `SidewaysPage`'s
     * `SidewaysActionButton` makes 104 dp tall. `NotesSidewaysTest` measures both rooms on the screen at the four phones.
     */
    private fun columnInside(window: Float) = window - 2 * SidewaysGeometry.MARGIN - 6f - 8f
    private fun roomOnTheQuestion(window: Float) = columnInside(window) - BackRowHeight.value
    private fun roomOnTheSummary(window: Float) = roomOnTheQuestion(window) - 104f

    /** What the corner button's face may be tall in a [room] the caller's box gives it, where it stands on the foot or is [centred]. */
    private fun faceRoom(room: Float, centred: Boolean) =
        room - ScalePickTrayGeometry.cornerAirOver(centred) - ScalePickTrayGeometry.cornerAirUnder(centred)

    private fun cornerIn(chosen: List<ScaleItem>, window: Float, centred: Boolean): Tray {
        val room = if (centred) roomOnTheSummary(window) else roomOnTheQuestion(window)
        return ScalePickTrayGeometry.corner(
            chosen,
            ScalePickTrayGeometry.cornerRowsRoom(SidewaysGeometry.columnWidth(window)),
            ScalePickTrayGeometry.cornerBeadsRoom(faceRoom(room, centred)),
        )
    }

    @Test
    fun `the corner button is Pick's 84 dp face at the least and grows by its rows past it`() {
        // One thing is a mark and a bead, 20 dp, which with the word, its gap and the face's edges (64) is 84: the least face exactly.
        val one = ScalePickTrayGeometry.corner(scales.take(1), 98f, 228f)
        assertEquals(84f, ScalePickTrayGeometry.cornerFaceHeight(one), 0f)
        // Seven things in 98 dp are four rows of 20 dp, 4 apart: 92, and 64 more.
        val seven = ScalePickTrayGeometry.corner(sevenThings, 98f, 228f)
        assertEquals(4, seven.rows.size); assertEquals(92f, seven.height, 0f)
        assertEquals(156f, ScalePickTrayGeometry.cornerFaceHeight(seven), 0f)
        // No rows: the least face, never less.
        assertEquals(84f, ScalePickTrayGeometry.cornerFaceHeight(ScalePickTrayGeometry.corner(emptyList(), 98f, 228f)), 0f)
    }

    /**
     * The corner button keeps its rows 9 dp from the column's sides as the dots are (2026-12-08): 98 dp across in the 116 column and 82 in the
     * 100 one. A column is a whole number of dp, and a layout that reports it a pixel off (99.98) is the same column: the rows' width rounds to
     * the dp, so a row that exactly fills 82 dp (a mark and five beads of 12 dp) is not one bead short.
     */
    @Test
    fun `the corner's rows have the column less 9 dp either side, a column being whole dp`() {
        assertEquals(9f, SidewaysGeometry.PICK_DOT_INSET, 0f)
        assertEquals(98f, ScalePickTrayGeometry.cornerRowsRoom(116f), 0f)
        assertEquals(82f, ScalePickTrayGeometry.cornerRowsRoom(100f), 0f)
        assertEquals(82f, ScalePickTrayGeometry.cornerRowsRoom(99.97f), 0f)
        assertEquals(98f, ScalePickTrayGeometry.cornerRowsRoom(116.03f), 0f)
    }

    @Test
    fun `the corner button spends 64 dp besides its rows`() {
        // The word row's 33 dp (the backpack's text box on a phone, 1.37 of its 24 dp, which a row of 29 cut; 2026-12-08), the 4 dp under it
        // and the face's edge over the word and under the last row, 13.5 dp each: the content is centred, so it is a share of what is spent,
        // and it is the edge one 20 dp row leaves in the least face (84 less 57, halved).
        assertEquals(33f, ScalePickTrayGeometry.CORNER_WORD, 0f)
        assertEquals(4f, SidewaysGeometry.PICK_WORD_GAP, 0f)
        assertEquals(13.5f, ScalePickTrayGeometry.CORNER_EDGE, 0f)
        assertEquals((84f - (33f + 4f + 20f)) / 2, ScalePickTrayGeometry.CORNER_EDGE, 0f)
        assertEquals(64f, ScalePickTrayGeometry.cornerFaceHeight(ScalePickTrayGeometry.corner(sevenThings, 98f, 228f)) - 92f, 0f)
    }

    @Test
    fun `the corner keeps 8 dp from the back key and Again, and the shadow's 5 under the face before Again`() {
        assertEquals("on the foot: 8 under the back key, the foot on the column's", 8f, ScalePickTrayGeometry.cornerAirOver(centred = false), 0f)
        assertEquals(0f, ScalePickTrayGeometry.cornerAirUnder(centred = false), 0f)
        // Centred between its neighbours the face has the shadow's room taken from both sides, so the shadow stays 8 dp from Again where the
        // face is as tall as its room lets it be: 8 and the 5 dp shadow.
        assertEquals(13f, ScalePickTrayGeometry.cornerAirOver(centred = true), 0f)
        assertEquals(13f, ScalePickTrayGeometry.cornerAirUnder(centred = true), 0f)
    }

    @Test
    fun `the beads' room at the four phones is what the column leaves less the air and the 64 dp`() {
        // 915 x 411 has the 116 dp column, the others the 100 dp one.
        assertEquals(261f, ScalePickTrayGeometry.cornerBeadsRoom(faceRoom(roomOnTheQuestion(411f), centred = false)), 0f)
        assertEquals(210f, ScalePickTrayGeometry.cornerBeadsRoom(faceRoom(roomOnTheQuestion(360f), centred = false)), 0f)
        assertEquals(139f, ScalePickTrayGeometry.cornerBeadsRoom(faceRoom(roomOnTheSummary(411f), centred = true)), 0f)
        assertEquals(88f, ScalePickTrayGeometry.cornerBeadsRoom(faceRoom(roomOnTheSummary(360f), centred = true)), 0f)
    }

    @Test
    fun `on the question seven things are 20 dp and all forty-two are shown, at 16 dp on the 411 dp phone and 12 on the 360 dp ones`() {
        listOf(411f, 360f).forEach { window ->
            val seven = cornerIn(sevenThings, window, centred = false)
            assertEquals("$window: seven", 20f, seven.bead, 0f); assertEquals(sevenThings, things(seven))
            val thirteen = cornerIn(thirteenThings, window, centred = false)
            assertEquals("$window: thirteen", 20f, thirteen.bead, 0f); assertEquals(thirteenThings, things(thirteen))
            val all = cornerIn(ScaleItems.ALL, window, centred = false)
            assertEquals("$window: forty-two", if (window > 400f) 16f else 12f, all.bead, 0f)
            assertEquals(ScaleItems.ALL, things(all)); assertTrue(all.rows.flatten().none { it is More })
        }
    }

    @Test
    fun `on the summary seven things are 20 dp at 411 dp tall and 16 at 360, thirteen are shown whole, and forty-two end in the plain bead at 360 dp tall`() {
        assertEquals(20f, cornerIn(sevenThings, 411f, centred = true).bead, 0f)
        assertEquals(16f, cornerIn(thirteenThings, 411f, centred = true).bead, 0f)
        assertEquals(thirteenThings, things(cornerIn(thirteenThings, 411f, centred = true)))
        val allTall = cornerIn(ScaleItems.ALL, 411f, centred = true)
        assertEquals("12 dp, eight rows, all shown", 12f, allTall.bead, 0f)
        assertEquals(ScaleItems.ALL, things(allTall)); assertTrue(allTall.rows.flatten().none { it is More })
        // 360 dp tall: 88 dp for the rows. Four rows of 20 dp are 92, so seven things are 16 dp (four rows, 76).
        assertEquals(16f, cornerIn(sevenThings, 360f, centred = true).bead, 0f)
        assertEquals(12f, cornerIn(thirteenThings, 360f, centred = true).bead, 0f)
        assertEquals(thirteenThings, things(cornerIn(thirteenThings, 360f, centred = true)))
        val allShort = cornerIn(ScaleItems.ALL, 360f, centred = true)
        assertEquals(5, allShort.rows.size); assertEquals(More, allShort.rows.last().last())
        assertEquals("what is shown is the first of Pick's order", ScaleItems.ALL.take(things(allShort).size), things(allShort))
    }

    @Test
    fun `the corner button's face never takes more than its room where its rows can be cut`() {
        // Whatever the room from the least face up, in either column, the face fits it: the rows are fitted to the room the face leaves
        // them. (A single row taller than its room is the one case the cut keeps whole, and no room of 84 dp or more has one.)
        val choices = listOf(scales.take(1), sevenThings, thirteenThings, ScaleItems.ALL)
        for (window in listOf(360f, 411f)) for (chosen in choices) {
            var room = SidewaysGeometry.PICK_FACE
            while (room <= 400f) {
                val tray = ScalePickTrayGeometry.corner(
                    chosen,
                    ScalePickTrayGeometry.cornerRowsRoom(SidewaysGeometry.columnWidth(window)),
                    ScalePickTrayGeometry.cornerBeadsRoom(room),
                )
                val face = ScalePickTrayGeometry.cornerFaceHeight(tray)
                assertTrue("${chosen.size} things at $window dp, room $room: the face is $face", face <= room + 0.001f)
                room += 3f
            }
        }
    }

    @Test
    fun `an empty choice is an empty layout in any room and never throws`() {
        val tray = ScalePickTrayGeometry.tray(emptyList(), 259f)
        assertEquals(emptyList<List<Cell>>(), tray.rows); assertEquals(0f, tray.height, 0f)
        assertEquals(0f, ScalePickTrayGeometry.growth(tray), 0f)
        listOf(228f, 0f, -1f, Float.NaN).forEach { height ->
            val corner = ScalePickTrayGeometry.corner(emptyList(), 82f, height)
            assertEquals("$height: no rows", emptyList<List<Cell>>(), corner.rows); assertEquals(0f, corner.height, 0f)
        }
    }
}
