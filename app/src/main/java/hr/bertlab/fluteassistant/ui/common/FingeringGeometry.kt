// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import hr.bertlab.fluteassistant.domain.tuner.FluteKey

/**
 * Where everything in [FingeringDiagram] stands, in design units of a [WIDTH] x [HEIGHT] picture: the fingering chart
 * as the child's teacher draws it on her sheet (spec `2026-11-25-fingering-chart-teachers-way-design.md`, the user's
 * pick "A, the teacher's way"). The head end is on the left and there is no tube: the six finger keys in a row, the
 * thumb key one oval cut in two right under the first finger, G sharp a small drop by the third, a wide gap, the side B
 * flat lever and the two trill keys as ticks in the right hand's row, E flat an upright oval hanging after the third
 * finger, and the C sharp roller stacked under the C roller (her cis1 row fills the lower loop). All fifteen keys a finger touches are drawn. Plain numbers,
 * so the JVM tests pin them. From 2026-11-24 to 2026-11-25 the chart was a strip on a tube line, and from 2026-11-17 the
 * whole flute before that.
 */
internal object FingeringGeometry {
    const val WIDTH = 340f
    const val HEIGHT = 56f

    /** The finger keys' row (not the picture's middle: the thumb key hangs under it). */
    const val ROW_Y = 22f

    /**
     * How a key is drawn: a rounded rectangle, an oval, or one half of an oval. A half's box is the half's own; its
     * straight edge is the box's right side for [LEFT_HALF] and its left side for [RIGHT_HALF], and its curve is half an
     * ellipse centered on the middle of that edge, of radii the box's width and half its height.
     */
    enum class Shape { ROUNDED, OVAL, LEFT_HALF, RIGHT_HALF }

    /** A key: the center of its box, the box's size, how far it is turned (degrees, clockwise) and its [Shape]. */
    data class Spot(
        val x: Float,
        val y: Float,
        val width: Float,
        val height: Float,
        val turn: Float = 0f,
        val shape: Shape = Shape.ROUNDED,
    )

    private fun fingerKey(x: Float) = Spot(x, ROW_Y, 26f, 26f, shape = Shape.OVAL)

    /** A tick in the right hand's row: the side B flat lever and the two trill keys, as the sheet draws the trill keys. */
    private fun tick(x: Float) = Spot(x, ROW_Y + 4f, 6f, 15f)

    /**
     * The fifteen keys a finger touches, in the order they are drawn (`strip_a()` in the mockup,
     * `.superpowers/brainstorm/6964-1795595271/gen_teacher.py`, local, not in the repository). The thumb's B flat half comes before its B half, so a
     * pressed B's ink line wins the straight edge they share (B flat is never pressed).
     */
    val KEYS: Map<FluteKey, Spot> = mapOf(
        FluteKey.THUMB_B_FLAT to Spot(22.5f, ROW_Y + 24f, 15f, 12f, shape = Shape.LEFT_HALF),
        FluteKey.THUMB to Spot(37.5f, ROW_Y + 24f, 15f, 12f, shape = Shape.RIGHT_HALF),
        FluteKey.L1 to fingerKey(30f),
        FluteKey.L2 to fingerKey(74f),
        FluteKey.L3 to fingerKey(118f),
        FluteKey.G_SHARP to Spot(140f, ROW_Y - 13f, 11f, 16f, turn = 35f, shape = Shape.OVAL),
        FluteKey.B_FLAT_LEVER to tick(160f),
        FluteKey.R1 to fingerKey(182f),
        FluteKey.D_TRILL to tick(204f),
        FluteKey.R2 to fingerKey(226f),
        FluteKey.D_SHARP_TRILL to tick(248f),
        FluteKey.R3 to fingerKey(270f),
        FluteKey.E_FLAT to Spot(295f, ROW_Y + 8f, 12f, 24f, shape = Shape.OVAL),
        FluteKey.C_SHARP to Spot(317f, ROW_Y + 10f, 16f, 10f, shape = Shape.OVAL),
        FluteKey.LOW_C to Spot(317f, ROW_Y - 5f, 16f, 10f, shape = Shape.OVAL),
    )

    /**
     * Where the Fingers tab brackets each hand under the chart: the left hand's keys (the thumb key to the G sharp
     * lever) and the right hand's (the side B flat lever to the rollers), 8 apart so the brackets' round ends stay
     * clear of each other on a 360 dp phone. The names stand inside these.
     */
    val LEFT_HAND_SPAN: ClosedFloatingPointRange<Float> = 8f..148f
    val RIGHT_HAND_SPAN: ClosedFloatingPointRange<Float> = 156f..334f
}

/** Width over height of [FingeringDiagram]. */
const val FINGERING_ASPECT_RATIO = FingeringGeometry.WIDTH / FingeringGeometry.HEIGHT
