// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Pitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The writing staff's size ([StaffGeometry.fit]). Upright (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`,
 * "The writing screen (upright)") the box is the released 257 and the staff fills it; on its side (since stage 5, 2026-12-11)
 * the box is the writing card's inside, and the staff is as large as it lets, at most 1 (a tablet's cap), in its middle. The
 * instrument tabs stand over the card in both, so nothing keeps clear of them (the 🪈 | 🎹 toggle in the card on its side,
 * and its `belowToggle`, `Fit.drop` and this file's first name, `ToggleGeometryTest`, went with it).
 */
class WritingFitTest {

    private fun place(midi: Int) = Pitch.of(midi).place

    /** The room over the staff a tune whose highest note stands at [top] needs ([StaffGeometry.roomOver]'s rule). */
    private fun needed(top: Int) = ((top - 14) * StaffGeometry.STEP).coerceIn(0f, StaffGeometry.HIGH_ROOM)

    @Test
    fun `a tune up to c4 is drawn at full size when the box has its 63`() {
        val fit = StaffGeometry.fit(sideways = false, zoom = 1f, box = 320f, needed = needed(place(96)))
        assertEquals(1f, fit.scale, 0f)
        // In the writing screen's 257 the same tune is drawn at 0.80 (call 6's cost), a tune up to c3 at full size.
        assertEquals(0.80f, StaffGeometry.fit(false, 1f, 257f, needed(place(96))).scale, 0.005f)
        assertEquals(1f, StaffGeometry.fit(false, 1f, 257f, needed(place(84))).scale, 0f)
    }

    @Test
    fun `upright the staff fills its box`() {
        for (top in 0..21) for (box in 257..320) for (under in listOf(0f, 12f, 24f)) {
            val fit = StaffGeometry.fit(false, 1f, box.toFloat(), needed(top), under)
            assertEquals("upright top $top box $box under $under", box.toFloat(), (fit.room + StaffGeometry.TOTAL_HEIGHT + under) * fit.scale, 0.01f)
            assertTrue("upright top $top box $box: never over 1", fit.scale <= 1f)
        }
    }

    @Test
    fun `on its side the staff is the card's inside over its height, at most 1`() {
        // 640 and 800 x 360: the card's inside 245 (360 - 8 - 67 - 277's foot, less 16 above and under).
        assertEquals(245f / 257f, StaffGeometry.fit(true, 1f, 245f, 0f).scale, 0.0001f)
        assertEquals(245f / 320f, StaffGeometry.fit(true, 1f, 245f, needed(place(96))).scale, 0.0001f)
        assertEquals(245f / (257f + 24f), StaffGeometry.fit(true, 1f, 245f, 0f, under = 24f).scale, 0.0001f)
        // 915 x 411: 296, room for a plain tune at full size, never more.
        assertEquals(1f, StaffGeometry.fit(true, 1f, 296f, 0f).scale, 0f)
        assertEquals(296f / 320f, StaffGeometry.fit(true, 1f, 296f, needed(place(96))).scale, 0.0001f)
        // The staff keeps the room it needs and no more: it stands in the card's middle (the screen centres it).
        val fit = StaffGeometry.fit(true, 1f, 296f, needed(place(84)), under = 12f)
        assertEquals(needed(place(84)), fit.room, 0f)
        assertEquals(12f, fit.under, 0f)
    }

    @Test
    fun `on a tablet on its side the staff stops at the tablet's cap`() {
        // A zoom of 1.5: 0.91 (TabletGeometry.sidewaysStaffScale); a barely zoomed tab keeps a phone's real size, 1 / zoom.
        assertEquals(0.91f, StaffGeometry.fit(true, 1.5f, 500f, 0f).scale, 0.0001f)
        assertEquals(1f / 1.05f, StaffGeometry.fit(true, 1.05f, 500f, 0f).scale, 0.0001f)
        assertEquals(200f / 257f, StaffGeometry.fit(true, 1.5f, 200f, 0f).scale, 0.0001f)
    }

    @Test
    fun `the writing row starts no further left than 57 dp`() {
        assertEquals(StaffGeometry.NOTES_CLIP, StaffGeometry.writingClip(KeySignature.NONE, 1f), 0f)
        assertEquals(StaffGeometry.NOTES_CLIP, StaffGeometry.writingClip(KeySignature.NONE, 0.66f), 0f)
        assertEquals(StaffGeometry.notesClip(KeySignature(2)) * 0.9f, StaffGeometry.writingClip(KeySignature(2), 0.9f), 0.001f)
    }

    @Test
    fun `the smallest name, c4 in a 257 box, is 13_7 dp, over its floor of 11`() {
        val fit = StaffGeometry.fit(false, 1f, 257f, needed(place(96)))
        // TuneStaff's names are 17 dp at full size, never under 11 (11.3 while the toggle stood in the box).
        assertEquals(13.65f, 17 * fit.scale, 0.05f)
        assertTrue(17 * fit.scale >= 11f)
    }
}
