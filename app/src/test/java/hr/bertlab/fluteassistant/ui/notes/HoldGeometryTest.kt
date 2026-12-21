// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HoldGeometryTest {

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `a beat adds 18,5 to the half width`() {
        assertEquals(26f to 31f, HoldGeometry.radii(0.0))
        val (rx, ry) = HoldGeometry.radii(4.0)
        assertEquals(100f, rx, 0.01f)
        assertEquals(119.2f, ry, 0.1f)
        assertEquals(63f, HoldGeometry.radii(2.0).first, 0.01f)
        assertEquals(18.5f, HoldGeometry.radii(1.0).first - HoldGeometry.radii(0.0).first, 0.01f)
    }

    @Test
    fun `upright it is full size where the card holds it`() {
        assertEquals(1f, HoldGeometry.uprightScale(366f, 360f), 0f)
        val scale = HoldGeometry.uprightScale(366f, 250f)
        assertTrue("$scale", scale < 1f)
        val ring = HoldGeometry.ring(366f, 250f, scale, 4.0)
        assertTrue("the full ring $ring keeps its room over it", ring.top >= HoldGeometry.TOP_ROOM - 0.01f)
        assertEquals(250f - HoldGeometry.KNOT_RISE, ring.bottom, 0.01f)
    }

    @Test
    fun `on its side it gives way to the card`() {
        assertEquals(1.2f, HoldGeometry.sidewaysScale(658.1f, 389f), 0.001f)
        assertEquals(1.1f, HoldGeometry.sidewaysScale(565.8f, 338f), 0.01f)
        assertEquals(0.84f, HoldGeometry.sidewaysScale(404.75f, 338f), 0.01f)
    }

    @Test
    fun `a place's balloon is as big as its note was long`() {
        assertEquals(listOf(0.62f, 0.8f, 1f), (2..4).map(HoldGeometry::placeShare))
    }
}
