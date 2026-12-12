// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The corners of every note-name pill, a note's name on its letter's colour: nearly square, the same share of the pill's
 * height everywhere, [CORNER] on the flute's names, which are [HEIGHT] tall (since 2026-12-12, the user's liking for the square
 * pills a throwaway build showed on 2026-12-11; 13 before, round). The flute's names row and its piano's pills took it that day,
 * Fingers' pill and the scales game's names the same evening (the user's pick A of three drawn on the emulator: this share
 * rather than [CORNER] on every pill, which looked rounder on their shorter pills, or keeping them round).
 *
 * Only the corner is shared: each pill stays its own drawing. The round things that carry a name (the bubbles, the beads, the
 * balloons) and every key and button keep their own shapes.
 */
object NamePill {
    const val HEIGHT = 36f
    const val CORNER = 7f

    /** The corner radius of a name pill [height] tall, in the unit [height] is in. Multiplied first, so a [HEIGHT] pill's is [CORNER] exactly. */
    fun corner(height: Float): Float = CORNER * height / HEIGHT

    /** A name pill [height] tall, as a shape. */
    fun shape(height: Dp): Shape = RoundedCornerShape(corner(height.value).dp)
}
