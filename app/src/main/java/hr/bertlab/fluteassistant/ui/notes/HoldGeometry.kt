// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.geometry.Rect
import kotlin.math.sqrt

/**
 * Where everything of Hold's balloon stands, in dp at scale 1 (spec "The screen, upright" and "A phone on its side"; the
 * mockups' `gen_balloons.py` drew every number): plain numbers, so the JVM tests pin them. The knot stands [KNOT_RISE]
 * over the card's foot at any scale, and the picture keeps [TOP_ROOM] over a full balloon. Before a breath the balloon is
 * [RX0] by [RY0] each way from its middle; every beat adds the same to its scale (one steady speed, however loud), so
 * after four it is [RX_FULL] each side, 200 x 238.
 */
internal object HoldGeometry {
    const val RX0 = 26f
    const val RY0 = 31f
    const val RX_FULL = 100f
    const val KNOT_RISE = 46f
    const val TOP_ROOM = 30f
    const val MAX_SCALE_SIDEWAYS = 1.2f

    /** The fingering's least width beside the balloon on a phone on its side: the tuner's. */
    const val CHART_LEAST = 205f

    /** Room either side of a full balloon upright, for the heard note's bubble. */
    const val SIDE_ROOM = 60f

    /** The beats of a full balloon: the longest a balloon asks. */
    private const val FULL_BEATS = 4

    /** What a beat adds to the balloon's scale. */
    private const val STEP = (RX_FULL / RX0 - 1f) / FULL_BEATS

    /** On a phone on its side, the card's width right of the balloon: its box's 16, the gap of 16 and the chart at its least. */
    private const val SIDEWAYS_BESIDE = 16f + 16f + CHART_LEAST

    /** Half the height of a full balloon: 119.2. */
    val RY_FULL: Float = RY0 * (1f + FULL_BEATS * STEP)

    /** The balloon's scale [beats] full (fractions too): 1 before a breath. */
    fun scaleAt(beats: Double): Float = 1f + beats.toFloat() * STEP

    /** The half width and half height of a balloon [beats] full (fractions too). */
    fun radii(beats: Double): Pair<Float, Float> = scaleAt(beats).let { RX0 * it to RY0 * it }

    /** Upright: the picture's scale in a card [width] x [height] inside: 1 at most, less where a full balloon would not fit. */
    fun uprightScale(width: Float, height: Float): Float =
        minOf(1f, (height - TOP_ROOM - KNOT_RISE) / (2 * RY_FULL), width / (2 * (RX_FULL + SIDE_ROOM)))

    /** On its side: the least of 1.2, (height - 76) / 238 and (width - 237) / 200, the card's inside [width] x [height]. */
    fun sidewaysScale(width: Float, height: Float): Float =
        minOf(MAX_SCALE_SIDEWAYS, (height - TOP_ROOM - KNOT_RISE) / (2 * RY_FULL), (width - SIDEWAYS_BESIDE) / (2 * RX_FULL))

    /** The balloon's outline, drawn over its edge. */
    const val OUTLINE = 3f

    /** Nunito's capitals' height, in ems. */
    private const val CAP_HEIGHT = 0.7f

    /** A shrunk name a little under the measure, so rounding in the text never costs it its last pixel. */
    private const val NAME_FIT_MARGIN = 0.97f

    /**
     * The room a name has across an oval [rx] by [ry] each way inside its [outline] (drawn over the edge, half of it in), at the
     * height of the capitals of a name [font] tall standing on the oval's middle: the oval's chord there. In any one unit.
     */
    fun nameRoom(font: Float, rx: Float, ry: Float, outline: Float): Float {
        val wide = rx - outline / 2
        val tall = ry - outline / 2
        val up = minOf(font * CAP_HEIGHT / 2, tall)
        return 2 * wide * sqrt(1 - (up / tall) * (up / tall))
    }

    /**
     * The size a name [width] wide at [font] is drawn at in an oval [rx] by [ry] inside its [outline]: [font] where it has the
     * room ([nameRoom]), else lowered by room ÷ width (2026-12-17, four more languages: Hold's "Sol⁴" ran over its balloon's
     * outline, a flown balloon's "Sol" over its small one). A smaller name's capitals are nearer the middle, so it fits.
     */
    fun nameFont(font: Float, width: Float, rx: Float, ry: Float, outline: Float): Float {
        val room = nameRoom(font, rx, ry, outline)
        return if (width <= room) font else font * room / width * NAME_FIT_MARGIN
    }

    /** A flown balloon's size in the round's row, as a share of its place: 0.62, 0.8, 1 for two, three, four beats. */
    fun placeShare(beats: Int): Float = when {
        beats <= 2 -> 0.62f
        beats == 3 -> 0.8f
        else -> 1f
    }

    /** The ring of a balloon [beats] full in a stage [width] x [height] at [scale], its knot in the middle [KNOT_RISE] over the foot. */
    fun ring(width: Float, height: Float, scale: Float, beats: Double): Rect {
        val (rx, ry) = radii(beats)
        val knot = height - KNOT_RISE
        return Rect(width / 2 - rx * scale, knot - 2 * ry * scale, width / 2 + rx * scale, knot)
    }
}
