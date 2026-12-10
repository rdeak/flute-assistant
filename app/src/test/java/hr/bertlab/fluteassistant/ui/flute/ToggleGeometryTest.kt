// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 🪈 | 🎹 toggle over the writing staff (spec `2026-12-08-flute-piano-design.md`, "Writing it (stage 2)"): no flute note
 * goes under it, a smaller staff keeps its row and its book where they were. Since 2026-12-10 (spec
 * `2026-12-10-flute-tab-redesign-design.md`, "The writing screen (upright)") the toggle stands over the box upright, on the
 * writing screen's top row, so only the staff on its side keeps clear of it; upright the box's room alone sets the size.
 */
class ToggleGeometryTest {

    private fun place(midi: Int) = Pitch.of(midi).place

    /** The room over the staff a tune whose highest note stands at [top] needs ([StaffGeometry.roomOver]'s rule). */
    private fun needed(top: Int) = ((top - 14) * StaffGeometry.STEP).coerceIn(0f, StaffGeometry.HIGH_ROOM)

    /** How far under the toggle's shadow the highest thing a note at [top] draws stands, in a staff drawn as [fit] says, [staffTop] under the content's top. */
    private fun clearance(top: Int, fit: StaffGeometry.Fit, staffTop: Float): Float {
        val reach = staffTop + (fit.room + StaffGeometry.noteExtent(top).start) * fit.scale
        return reach - StaffGeometry.TOGGLE_SHADOW_END
    }

    @Test
    fun `belowToggle is the spec's table`() {
        // Its boxes are inputs: since 2026-12-10 it limits the staff on its side alone, in its card's inside.
        assertEquals(1f, StaffGeometry.belowToggle(292f, place(74)), 0f) // d2
        assertEquals(1f, StaffGeometry.belowToggle(292f, place(81)), 0f) // a2
        assertEquals(0.95f, StaffGeometry.belowToggle(292f, place(84)), 0.005f) // c3
        assertEquals(0.77f, StaffGeometry.belowToggle(292f, place(96)), 0.005f) // c4
        assertEquals(1f, StaffGeometry.belowToggle(257f, place(74)), 0f)
        assertEquals(0.88f, StaffGeometry.belowToggle(257f, place(81)), 0.005f)
        assertEquals(0.82f, StaffGeometry.belowToggle(257f, place(84)), 0.005f)
        assertEquals(0.66f, StaffGeometry.belowToggle(257f, place(96)), 0.005f)
        assertEquals("no note", 1f, StaffGeometry.belowToggle(257f, null), 0f)
    }

    @Test
    fun `a tune up to c4 is drawn at full size when the box has its 63`() {
        // Upright the toggle is over the box (since 2026-12-10): no note is drawn smaller to keep clear of it.
        val fit = StaffGeometry.fit(false, false, 1f, 681f, needed(place(96)), 320f, place(96))
        assertEquals(1f, fit.scale, 0f)
        // In the writing screen's 257 the same tune is drawn at 0.80 (call 6's cost), a tune up to c3 at full size.
        assertEquals(0.80f, StaffGeometry.fit(false, false, 1f, 651f, needed(place(96)), 257f, place(96)).scale, 0.005f)
        assertEquals(1f, StaffGeometry.fit(false, false, 1f, 651f, needed(place(84)), 257f, place(84)).scale, 0f)
    }

    @Test
    fun `upright the staff stays in its box`() {
        for (top in 0..21) for (box in 257..320) {
            val fit = StaffGeometry.fit(false, false, 1f, 618f + (box - 257), needed(top), box.toFloat(), top)
            assertTrue("upright top $top box $box: the staff in its box", (fit.room + StaffGeometry.TOTAL_HEIGHT) * fit.scale <= box + 0.01f)
        }
    }

    @Test
    fun `on its side nothing drawn comes within 2 dp of the toggle`() {
        val air = StaffGeometry.TOGGLE_AIR - 0.001f
        for (top in 0..21) {
            // On its side: the staff centred in the card, lower where the toggle needs it; a tablet's zoomed staff too.
            for (zoom in listOf(1f, 1.25f, 1.5f)) {
                for (height in 340..820 step 4) {
                    val fit = StaffGeometry.fit(false, true, zoom, height.toFloat(), needed(top), 0f, top)
                    val inner = SidewaysGeometry.innerHeight(height.toFloat())
                    val staff = (StaffGeometry.TOTAL_HEIGHT + fit.room) * fit.scale
                    val staffTop = (inner - staff) / 2 + fit.drop
                    assertTrue("side top $top h $height zoom $zoom: ${clearance(top, fit, staffTop)}", clearance(top, fit, staffTop) >= air)
                    assertTrue("side top $top h $height zoom $zoom: inside the card", staffTop >= -0.01f && staffTop + staff <= inner + 0.01f)
                }
            }
        }
    }

    @Test
    fun `on its side a tune the card has room for is not drawn smaller, only lower`() {
        // c3 on the lowest phone on its side: the card leaves the staff its full size when it stands low enough.
        val fit = StaffGeometry.fit(false, true, 1f, 360f, needed(place(84)), 0f, place(84))
        assertEquals(1f, fit.scale, 0f)
        assertTrue("it stands lower than the middle: ${fit.drop}", fit.drop > 0f)
        // A tune up to d2 stands where it stood.
        assertEquals(0f, StaffGeometry.fit(false, true, 1f, 360f, 0f, 0f, place(74)).drop, 0f)
    }

    @Test
    fun `a running staff has no toggle to keep clear of`() {
        // On its side alone since stage 3 of 2026-12-10 (upright a run is the first screen's page): the card's height sets it.
        val needed = needed(place(96))
        assertEquals(
            SidewaysGeometry.runningStaffScale(360f, StaffGeometry.TOTAL_HEIGHT + needed),
            StaffGeometry.fit(true, true, 1f, 360f, needed, 0f, place(96)).scale,
            0f,
        )
        assertThrows(IllegalArgumentException::class.java) { StaffGeometry.fit(true, false, 1f, 653f, 63f, 292f, 21) }
    }

    @Test
    fun `the writing row starts no further left than 57 dp, and the book no higher than the clef's foot`() {
        assertEquals(StaffGeometry.NOTES_CLIP, StaffGeometry.writingClip(KeySignature.NONE, 1f), 0f)
        assertEquals(StaffGeometry.NOTES_CLIP, StaffGeometry.writingClip(KeySignature.NONE, 0.66f), 0f)
        assertEquals(StaffGeometry.notesClip(KeySignature(2)) * 0.9f, StaffGeometry.writingClip(KeySignature(2), 0.9f), 0.001f)
        for (scale in listOf(0.6f, 0.66f, 0.77f, 0.8f, 0.91f, 1f)) {
            for (room in listOf(0f, 9f, 36f, 63f)) {
                val top = StaffGeometry.writingBookTop(scale, room)
                assertTrue("scale $scale room $room: $top", top >= (StaffGeometry.CLEF_BOTTOM + room) * scale - 0.001f)
                assertTrue(top >= StaffGeometry.bookButtonTop(scale, room))
            }
        }
        // Where the book stood lower than the clef's foot it stands where it stood.
        assertEquals(StaffGeometry.bookButtonTop(1f, 0f), StaffGeometry.writingBookTop(1f, 0f), 0f)
    }

    @Test
    fun `the smallest name, c4 in a 257 box, is 13_7 dp, over its floor of 11`() {
        val fit = StaffGeometry.fit(false, false, 1f, 618f, needed(place(96)), 257f, place(96))
        // TuneStaff's names are 17 dp at full size, never under 11 (11.3 while the toggle stood in the box).
        assertEquals(13.65f, 17 * fit.scale, 0.05f)
        assertTrue(17 * fit.scale >= 11f)
    }
}
