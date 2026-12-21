// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import hr.bertlab.fluteassistant.domain.tuner.FluteKey
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.B_FLAT_LEVER
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.C_SHARP
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.D_SHARP_TRILL
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.D_TRILL
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.E_FLAT
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.G_SHARP
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.L1
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.L2
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.L3
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.LOW_C
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.R1
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.R2
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.R3
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.THUMB
import hr.bertlab.fluteassistant.domain.tuner.FluteKey.THUMB_B_FLAT
import hr.bertlab.fluteassistant.ui.common.FingeringGeometry.Shape
import hr.bertlab.fluteassistant.ui.common.FingeringGeometry.Spot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** The chart's numbers, the teacher's way (spec `2026-11-25-fingering-chart-teachers-way-design.md`, "The design"). */
class FingeringGeometryTest {
    private val keys = FingeringGeometry.KEYS

    /** A pressed key's ink reaches 1.5 past its shape, so the shapes keep 1.5 inside the picture's edges. */
    @Test
    fun `every key is inside the 340 by 56 picture, ink and turns included`() {
        assertEquals(FluteKey.entries.toSet(), keys.keys)
        keys.forEach { (key, spot) ->
            outline(spot).forEach { (x, y) -> assertTrue("$key at ($x, $y)", x in 1.5f..338.5f && y in 1.5f..54.5f) }
        }
        assertEquals(340f / 56f, FINGERING_ASPECT_RATIO, 0.001f)
    }

    @Test
    fun `the six finger keys are in a row`() {
        listOf(L1 to 30f, L2 to 74f, L3 to 118f, R1 to 182f, R2 to 226f, R3 to 270f).forEach { (key, x) ->
            assertEquals(Spot(x, 22f, 26f, 26f, shape = Shape.OVAL), keys.getValue(key))
        }
    }

    /** As the sheet draws it: one oval cut in two, the B flat half toward the head, the B half toward the foot. */
    @Test
    fun `the thumb key is one oval cut in two, under the first finger`() {
        assertEquals(Spot(22.5f, 46f, 15f, 12f, shape = Shape.LEFT_HALF), keys.getValue(THUMB_B_FLAT))
        assertEquals(Spot(37.5f, 46f, 15f, 12f, shape = Shape.RIGHT_HALF), keys.getValue(THUMB))
        val first = keys.getValue(L1)
        assertEquals("the halves meet on L1's center line", first.x, keys.getValue(THUMB_B_FLAT).x + 7.5f, 0f)
        val thumb = keys.getValue(THUMB)
        assertTrue("the thumb key's top is under L1's bottom", thumb.y - thumb.height / 2 > first.y + first.height / 2)
        assertEquals("B flat is drawn first, so B's ink wins the edge they share", listOf(THUMB_B_FLAT, THUMB), keys.keys.take(2))
    }

    @Test
    fun `the other keys are where the spec puts them`() {
        assertEquals(Spot(140f, 9f, 11f, 16f, turn = 35f, shape = Shape.OVAL), keys.getValue(G_SHARP))
        listOf(B_FLAT_LEVER to 160f, D_TRILL to 204f, D_SHARP_TRILL to 248f).forEach { (key, x) ->
            assertEquals(Spot(x, 26f, 6f, 15f), keys.getValue(key))
        }
        assertEquals(Spot(295f, 30f, 12f, 24f, shape = Shape.OVAL), keys.getValue(E_FLAT))
        assertEquals(Spot(317f, 32f, 16f, 10f, shape = Shape.OVAL), keys.getValue(C_SHARP))
        assertEquals(Spot(317f, 17f, 16f, 10f, shape = Shape.OVAL), keys.getValue(LOW_C))
    }

    @Test
    fun `the keys stand where the teacher's sheet puts them`() {
        val gSharp = keys.getValue(G_SHARP)
        assertTrue("G sharp above the row", gSharp.y < 22f - 3f)
        assertTrue("G sharp between the hands, by L3", gSharp.x in 118f..182f)
        listOf(Triple(B_FLAT_LEVER, 118f, 182f), Triple(D_TRILL, 182f, 226f), Triple(D_SHARP_TRILL, 226f, 270f)).forEach { (key, from, to) ->
            val spot = keys.getValue(key)
            assertTrue("$key is a tick in the row between $from and $to", abs(spot.y - 22f) <= 6f && spot.x > from && spot.x < to)
        }
        val eFlat = keys.getValue(E_FLAT)
        assertTrue("E flat hangs after R3", eFlat.y > 22f && eFlat.x > 270f)
        // The sheet's cis1 row fills the lower of the two loops: C sharp is under C.
        assertTrue("C sharp stacked under C", keys.getValue(C_SHARP).y > keys.getValue(LOW_C).y)
        assertEquals(keys.getValue(C_SHARP).x, keys.getValue(LOW_C).x, 0f)
    }

    @Test
    fun `the hands' brackets span their keys`() {
        assertEquals(8f..148f, FingeringGeometry.LEFT_HAND_SPAN)
        assertEquals(156f..334f, FingeringGeometry.RIGHT_HAND_SPAN)
        // 8 apart, as before 2026-11-25, so the two brackets' round ends stay clear of each other on a 360 dp phone
        assertEquals(8f, FingeringGeometry.RIGHT_HAND_SPAN.start - FingeringGeometry.LEFT_HAND_SPAN.endInclusive, 0f)
        val left = setOf(THUMB_B_FLAT, THUMB, L1, L2, L3, G_SHARP)
        keys.forEach { (key, spot) ->
            val span = if (key in left) FingeringGeometry.LEFT_HAND_SPAN else FingeringGeometry.RIGHT_HAND_SPAN
            assertTrue("$key at ${spot.x} is in $span", spot.x in span)
        }
    }

    /**
     * The real outlines, not their boxes: two pressed keys' outlines are 1.5 a side, so the shapes stand at least 3.25
     * apart. The thumb key's two halves are one key drawn in two parts: they meet on their straight edge.
     */
    @Test
    fun `no two keys touch, outlines included, but the thumb key's halves meet`() {
        val outlines = keys.mapValues { (_, spot) -> outline(spot) }
        val all = outlines.entries.toList()
        for (i in all.indices) for (j in i + 1 until all.size) {
            val apart = all[i].value.minOf { p -> all[j].value.minOf { q -> hypot(p.first - q.first, p.second - q.second) } }
            if (setOf(all[i].key, all[j].key) == setOf(THUMB_B_FLAT, THUMB)) {
                assertTrue("the thumb key's halves are $apart apart", apart < 0.3f)
            } else {
                assertTrue("${all[i].key} and ${all[j].key} are $apart apart", apart >= 3.25f)
            }
        }
    }

    /**
     * [spot] as points round its edge, a point every quarter unit: an oval; a rectangle with corners of radius 0.42 of
     * its shorter side; or half an oval, whose curve is half an ellipse of radii (width, height / 2) centered on the middle
     * of its straight edge (the box's right side for [Shape.LEFT_HALF], its left side for [Shape.RIGHT_HALF]). Then turned.
     */
    private fun outline(spot: Spot, points: Int = 400): List<Pair<Float, Float>> {
        val w = spot.width
        val h = spot.height
        fun arc(cx: Float, rx: Float, from: Double, to: Double) = List(points + 1) { i ->
            val a = from + (to - from) * i / points
            (cx + rx * cos(a)).toFloat() to (h / 2 * sin(a)).toFloat()
        }
        val local = when (spot.shape) {
            Shape.OVAL -> arc(0f, w / 2, 0.0, 2 * PI)
            Shape.LEFT_HALF -> arc(w / 2, w, PI / 2, 3 * PI / 2)
            Shape.RIGHT_HALF -> arc(-w / 2, w, -PI / 2, PI / 2)
            Shape.ROUNDED -> {
                val r = min(w, h) * 0.42f
                val (hw, hh) = w / 2 - r to h / 2 - r
                val corners = listOf(Triple(hw, hh, 0.0), Triple(-hw, hh, 90.0), Triple(-hw, -hh, 180.0), Triple(hw, -hh, 270.0))
                corners.flatMap { (cx, cy, from) ->
                    List(points / 4 + 1) { i ->
                        val a = Math.toRadians(from + 90.0 * i / (points / 4))
                        (cx + r * cos(a)).toFloat() to (cy + r * sin(a)).toFloat()
                    }
                }
            }
        }
        // The straight sides too (and a half's straight edge, which closes the loop): a point every quarter unit.
        val edge = (local + local.first()).zipWithNext().flatMap { (a, b) ->
            val steps = maxOf(1, (hypot(b.first - a.first, b.second - a.second) / 0.25f).toInt())
            List(steps) { k -> (a.first + (b.first - a.first) * k / steps) to (a.second + (b.second - a.second) * k / steps) }
        }
        val t = Math.toRadians(spot.turn.toDouble())
        return edge.map { (px, py) ->
            (spot.x + px * cos(t) - py * sin(t)).toFloat() to (spot.y + px * sin(t) + py * cos(t)).toFloat()
        }
    }
}
