// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.tour

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where the robot and its bubble stand: right beside the lit part and never over it. Every number in dp. */
class TourGeometryTest {

    private fun room(lit: Rect, window: Size) = TourGeometry.room(lit, window)

    private fun assertClear(case: String, lit: Rect, window: Size) {
        val room = room(lit, window)
        assertFalse("$case: over the lit part, $room", room.rect.overlaps(lit))
        assertTrue("$case: past the window, $room", room.rect.left >= 0 && room.rect.top >= 0 && room.rect.right <= window.width && room.rect.bottom <= window.height)
        assertTrue("$case: no room for a line, $room", room.rect.height >= (if (room.compact) TourGeometry.COMPACT_HEIGHT else TourGeometry.SAY_HEIGHT) || room.side == TourSide.BESIDE)
        assertFalse("$case: over the ✕, $room", room.rect.overlaps(TourGeometry.closeKey(window)))
    }

    @Test
    fun `under a part in the upper half, over one in the lower`() {
        val window = Size(411f, 858f)
        assertEquals(TourSide.OVER, room(Rect(20f, 642f, 199f, 734f), window).side)
        assertEquals(TourSide.UNDER, room(Rect(34f, 280f, 377f, 452f), window).side)
        assertEquals(TourSide.UNDER, room(Rect(34f, 206f, 377f, 564f), window).side)
        assertEquals(TourSide.OVER, room(Rect(236f, 530f, 284f, 658f), window).side)
        assertEquals(TourSide.UNDER, room(Rect(20f, 36f, 68f, 84f), window).side)
    }

    @Test
    fun `the other side where the near one is too low`() {
        // The lines low on a short window: nothing under them, room over them.
        assertEquals(TourSide.OVER, room(Rect(30f, 170f, 330f, 340f), Size(360f, 400f)).side)
    }

    @Test
    fun `beside a part as tall as a phone on its side`() {
        val window = Size(640f, 360f)
        val room = room(Rect(110f, 60f, 470f, 340f), window)
        assertEquals(TourSide.BESIDE, room.side)
        assertTrue(room.rect.left >= 470f)
        val left = room(Rect(260f, 60f, 630f, 340f), window)
        assertTrue(left.rect.right <= 260f)
    }

    @Test
    fun `in the row beside the ✕ where the lines fill a phone on its side`() {
        for (window in listOf(Size(640f, 360f), Size(800f, 360f))) {
            // The page as the flute draws it there: wide, low sides, its top under the row of the knob.
            val room = room(Rect(110f, 92f, window.width - 130f, 320f), window)
            assertEquals(TourSide.OVER, room.side)
            assertTrue(room.compact)
            assertTrue("$room", room.rect.right <= TourGeometry.closeKey(window).left && room.rect.width >= 400f)
        }
        // The tabs at its side leave a wide room beside them, which is nearer.
        assertEquals(TourSide.BESIDE, room(Rect(6f, 100f, 78f, 300f), Size(640f, 360f)).side)
    }

    @Test
    fun `the ✕ stands beside a part that has its corner`() {
        val window = Size(800f, 360f)
        // Settings and the letter keys at the top end of a phone on its side.
        for (lit in listOf(Rect(690f, 12f, 784f, 100f), Rect(690f, 16f, 790f, 340f), Rect(440f, 12f, 790f, 348f))) {
            val key = TourGeometry.closeKey(window, lit)
            assertFalse("$key over $lit", key.overlaps(lit))
            assertTrue("$key", key.left >= 0f && key.right <= lit.left)
            assertFalse("the bubble over it", room(lit, window).rect.overlaps(key))
        }
        val corner = TourGeometry.closeKey(window)
        assertEquals(corner, TourGeometry.closeKey(window, Rect(690f, 200f, 784f, 300f)))
        assertEquals("no room beside a part as wide as the window", corner, TourGeometry.closeKey(window, Rect(20f, 12f, 790f, 300f)))
    }

    @Test
    fun `the low hand only touches the part from below`() {
        val window = Size(411f, 800f)
        val line = Rect(70f, 80f, 391f, 132f)
        val hand = TourGeometry.hand(TourHand.TAP_LOW, line, window)
        assertEquals(line.center.x, hand.center.x, 0.1f)
        assertTrue("$hand", hand.top >= line.bottom - 20f && hand.top < line.bottom)
        assertTrue("the bubble leaves it room", room(TourGeometry.withHand(TourHand.TAP_LOW, line, window), window).rect.top >= hand.bottom)
    }

    @Test
    fun `at the window's foot it stands at the part's end, on a tall part in its middle`() {
        val window = Size(800f, 360f)
        val yes = Rect(684f, 240f, 796f, 354f)
        val hand = TourGeometry.hand(TourHand.TAP_LOW, yes, window)
        assertTrue("$hand", hand.bottom <= window.height && hand.right <= window.width && hand.left > yes.center.x)
        val keys = Rect(684f, 8f, 796f, 352f)
        assertEquals(keys.center.x, TourGeometry.hand(TourHand.TAP_LOW, keys, window).center.x, 0.1f)
    }

    @Test
    fun `never over the lit part, the edge or the ✕`() {
        for (window in listOf(Size(360f, 640f), Size(411f, 858f), Size(412f, 915f), Size(800f, 1280f))) {
            val w = window.width
            val h = window.height
            assertClear("Play $window", Rect(20f, h - 216f, w / 2 - 6, h - 124f), window)
            assertClear("lines $window", Rect(34f, 200f, w - 34, 372f), window)
            assertClear("band $window", Rect(34f, 200f, w - 34, minOf(560f, h - 224f)), window)
            assertClear("tabs $window", Rect(w / 5, h - 90f, w - 6, h - 6f), window)
            assertClear("robot $window", Rect(20f, 36f, 68f, 84f), window)
        }
        for (window in listOf(Size(915f, 411f), Size(800f, 360f), Size(640f, 360f))) {
            val w = window.width
            val h = window.height
            assertClear("Play $window", Rect(w - 160f, 84f, w - 16, h / 2), window)
            assertClear("band $window", Rect(100f, 84f, w - 180, h - 20f), window)
            assertClear("tabs $window", Rect(6f, 100f, 78f, h - 60f), window)
            assertClear("robot $window", Rect(20f, 10f, 64f, 54f), window)
        }
    }
}
