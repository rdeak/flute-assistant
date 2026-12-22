// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.engrave.EngraverMarksTest
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Articulation.ACCENT
import hr.bertlab.fluteassistant.domain.score.Articulation.STACCATO
import hr.bertlab.fluteassistant.domain.score.Articulation.TENUTO
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Where the marks stand on the staff and the room they need under it (spec `2026-12-09-flute-marks-and-dynamics-design.md`,
 * "The staff", "The room under the staff"), in the staff's dp at scale 1.
 */
class MarkGeometryTest {
    private fun note(midi: Int, vararg articulations: Articulation, loud: Loudness? = null, hairpin: Hairpin? = null, fermata: Boolean = false) =
        n(midi, 4).copy(marks = Marks(articulations.toSet(), fermata, loud, hairpin))

    private val staffLines = StaffNotes.LINE_POSITIONS.map(StaffGeometry::yOf)

    private fun randomTune(random: Random, marked: Boolean): List<LineItem> = List(1 + random.nextInt(30)) {
        when (random.nextInt(8)) {
            0 -> Breath
            1 -> s(1 + random.nextInt(16)).copy(marks = if (marked) EngraverMarksTest.randomMarks(random, rest = true) else Marks.NONE)
            else -> n(FluteRange.midiRange.random(random), 1 + random.nextInt(16))
                .copy(marks = if (marked) EngraverMarksTest.randomMarks(random, rest = false) else Marks.NONE)
        }
    }

    @Test
    fun `a tune with no marks needs no room under`() {
        val random = Random(51)
        repeat(300) { assertEquals(0f, MarkGeometry.under(randomTune(random, marked = false))) }
        // Marks under a note from g1 up, and fermatas, stay over the names with no room.
        for (midi in 67..96) {
            assertEquals("$midi", 0f, MarkGeometry.under(listOf(note(midi, STACCATO, TENUTO, ACCENT, fermata = true))))
        }
    }

    @Test
    fun `c1 with staccato accent and loudness needs the most, 24`() {
        assertEquals(MarkGeometry.UNDER_MOST, MarkGeometry.under(listOf(note(60, STACCATO, ACCENT, loud = Loudness.F))))
        assertEquals(24f, MarkGeometry.UNDER_MOST)
        val random = Random(52)
        repeat(500) {
            val under = MarkGeometry.under(randomTune(random, marked = true))
            assertTrue("$under", under in 0f..MarkGeometry.UNDER_MOST)
        }
    }

    @Test
    fun `a tune at e1 and above with only loudness needs a little, and at g1 and above none`() {
        // Spec: "a tune that stays at e¹ and above needs a few dp": the tall marks (mf, f, ff) do; p, pp and mp fit.
        for (loud in Loudness.entries) {
            val e1 = MarkGeometry.under(listOf(note(64, loud = loud), n(67, 4)))
            val tall = loud in setOf(Loudness.MF, Loudness.F, Loudness.FF)
            assertTrue("$loud at e1: $e1", if (tall) e1 in 1f..12f else e1 == 0f)
            assertEquals("$loud at g1", 0f, MarkGeometry.under(listOf(note(67, loud = loud), n(72, 4))))
        }
        // A hairpin under c1 needs room; one under g1 none.
        assertTrue(MarkGeometry.under(listOf(note(60, hairpin = Hairpin.CRESCENDO), n(62, 4))) in 1f..12f)
        assertEquals(0f, MarkGeometry.under(listOf(note(67, hairpin = Hairpin.CRESCENDO), n(72, 4))))
    }

    @Test
    fun `nothing under the staff comes within NAMES_AIR of the names`() {
        val random = Random(53)
        repeat(2_000) { round ->
            val tune = randomTune(random, marked = true)
            val under = MarkGeometry.under(tune)
            val floor = StaffGeometry.NAMES_TOP + under - MarkGeometry.NAMES_AIR
            val baseline = MarkGeometry.loudBaseline(under)
            for (item in tune) {
                for ((articulation, center) in MarkGeometry.underMarks(item)) {
                    assertTrue("round $round, $articulation of $item: ${center + MarkGeometry.markHeight(articulation) / 2} over $floor",
                        center + MarkGeometry.markHeight(articulation) / 2 <= floor + 0.001f)
                }
                val loud = item.marks.loudness ?: continue
                assertTrue("round $round, $loud", baseline + MarkGeometry.loudDrop(loud) <= floor + 0.001f)
                // A loudness mark clears its note and the note's marks, but where the room is the most there is.
                if (under < MarkGeometry.UNDER_MOST) {
                    assertTrue("round $round, $loud under $item", baseline - MarkGeometry.loudRise(loud) >= MarkGeometry.lowest(item) + MarkGeometry.MARK_AIR - 0.001f)
                }
            }
        }
        // The one known overlap: c1 with a staccato, an accent and a loudness mark needs more than the most, and its
        // loudness mark stands over the foot of the accent.
        val c1 = note(60, STACCATO, ACCENT, loud = Loudness.P)
        val accentFoot = MarkGeometry.underMarks(c1).single { it.first == ACCENT }.second + MarkGeometry.markHeight(ACCENT) / 2
        val loudTop = MarkGeometry.loudBaseline(MarkGeometry.under(listOf(c1))) - MarkGeometry.loudRise(Loudness.P)
        assertTrue("$loudTop $accentFoot", loudTop < accentFoot)
    }

    @Test
    fun `a staccato inside the staff stands in a space`() {
        val shapes = listOf(setOf(STACCATO), setOf(TENUTO), setOf(STACCATO, TENUTO), setOf(STACCATO, TENUTO, ACCENT))
        for (midi in FluteRange.midiRange) for (shape in shapes) {
            val item = n(midi, 4).copy(marks = Marks(shape))
            val marks = MarkGeometry.underMarks(item)
            assertEquals(shape.size, marks.size)
            // Staccato nearest the head, then tenuto, then accent.
            assertEquals(Articulation.entries.filter { it in shape }.sortedBy { listOf(STACCATO, TENUTO, ACCENT).indexOf(it) }, marks.map { it.first })
            var above = StaffGeometry.yOf(item.pitch.place) + StaffGeometry.HEAD_RY
            for ((articulation, center) in marks) {
                val half = MarkGeometry.markHeight(articulation) / 2
                assertTrue("$midi $articulation under what is over it", center - half >= above + MarkGeometry.MARKS_APART - 0.001f)
                above = center + half
                if (articulation == ACCENT) continue
                for (line in staffLines) {
                    val clear = center + half <= line - StaffGeometry.LINE_WIDTH / 2 || center - half >= line + StaffGeometry.LINE_WIDTH / 2
                    assertTrue("$midi $shape: $articulation at $center crosses the line at $line", clear)
                }
            }
        }
    }

    @Test
    fun `an accent stands under the staff or under a lower head`() {
        for (midi in FluteRange.midiRange) {
            val item = note(midi, ACCENT)
            val (articulation, center) = MarkGeometry.underMarks(item).single()
            assertEquals(ACCENT, articulation)
            val top = center - MarkGeometry.markHeight(ACCENT) / 2
            val head = StaffGeometry.yOf(item.pitch.place) + StaffGeometry.HEAD_RY + MarkGeometry.MARK_AIR
            assertEquals("$midi", maxOf(StaffGeometry.BOTTOM_LINE_Y + MarkGeometry.ACCENT_UNDER_STAFF, head), top, 0.001f)
        }
        // Under a staccato it stands under the staccato where that is lower than the staff.
        val c1 = MarkGeometry.underMarks(note(60, STACCATO, ACCENT))
        assertTrue(c1[1].second - MarkGeometry.markHeight(ACCENT) / 2 >= c1[0].second + MarkGeometry.markHeight(STACCATO) / 2 + MarkGeometry.MARKS_APART - 0.001f)
    }

    @Test
    fun `a fermata stands over the stem or the staff, the higher`() {
        val staffTop = StaffGeometry.TOP_LINE_Y - StaffGeometry.LINE_WIDTH / 2
        for (midi in FluteRange.midiRange) {
            val item = note(midi, fermata = true)
            val stemTop = StaffGeometry.yOf(item.pitch.place) - StaffGeometry.STEM_REACH - StaffGeometry.STEM_WIDTH / 2
            val foot = minOf(stemTop, staffTop) - MarkGeometry.FERMATA_AIR
            assertEquals("$midi", foot - MarkGeometry.fermataHeight(), MarkGeometry.fermataTop(item)!!, 0.001f)
        }
        // A rest's stands over the staff; none without a fermata, and none on a breath.
        assertEquals(staffTop - MarkGeometry.FERMATA_AIR - MarkGeometry.fermataHeight(), MarkGeometry.fermataTop(s(4).copy(marks = Marks(fermata = true)))!!, 0.001f)
        assertNull(MarkGeometry.fermataTop(n(60, 4)))
        assertNull(MarkGeometry.fermataTop(Breath))
        assertEquals(MarkGeometry.fermataTop(note(96, fermata = true)), MarkGeometry.highestFermata(listOf(note(60, fermata = true), note(96, fermata = true), n(62, 4))))
        assertNull(MarkGeometry.highestFermata(listOf(n(60, 4))))
    }

    /** Under a beam the stem is drawn up to the beam: the fermata stands over that, never under a beam higher than the note's own stem (the review of 2026-12-22). */
    @Test
    fun `a fermata over a beamed note stands over its beam`() {
        val item = note(67, fermata = true)
        val own = MarkGeometry.fermataTop(item)!!
        val stem = StaffGeometry.yOf(item.pitch.place) - StaffGeometry.STEM_REACH
        val beam = stem - 40f // the beam of a group with a note far higher
        assertEquals(beam - MarkGeometry.FERMATA_AIR - MarkGeometry.fermataHeight(), MarkGeometry.fermataTop(item, beam)!!, 0.001f)
        assertEquals("a beam no higher than its own stem changes nothing", own, MarkGeometry.fermataTop(item, stem + 5f)!!, 0.001f)
        assertNull(MarkGeometry.fermataTop(note(67), beam))
    }

    @Test
    fun `a slur under marked notes takes its room under the staff, and none without marks`() {
        val marks = Marks(setOf(STACCATO, ACCENT))
        val plain = listOf(n(62, 4).copy(marks = marks), n(64, 4).copy(marks = marks))
        val slurred = listOf(n(62, 4).copy(marks = marks), n(64, 4, slurred = true).copy(marks = marks))
        assertEquals(MarkGeometry.SLUR_ROOM + StaffGeometry.SLUR_PILL_AIR - MarkGeometry.NAMES_AIR, MarkGeometry.under(slurred) - MarkGeometry.under(plain), 0.01f)
        // A loudness mark under a slurred note stands under the slur.
        val forte = Marks(loudness = Loudness.F)
        assertTrue(MarkGeometry.under(listOf(n(62, 4).copy(marks = forte), n(64, 4, slurred = true))) > MarkGeometry.under(listOf(n(62, 4).copy(marks = forte), n(64, 4))))
        // A slur with no mark under the staff takes nothing.
        assertEquals(0f, MarkGeometry.under(listOf(n(60, 4), n(62, 4, slurred = true))))
    }
}
