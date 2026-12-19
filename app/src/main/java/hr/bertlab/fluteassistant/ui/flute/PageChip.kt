// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * The page's round chip about the drawing's middle (the piano's ▴ and ▾, a chosen part's ✕): a [PageGeometry.CHIP] dp circle
 * in [fill] with a [PageGeometry.CHIP_RING] dp ring in [ring] inside its edge. Each chip gives its own ring's colour and
 * draws its sign over it. One drawing since 2026-12-19: the ▴▾ was a background and a border until then and the ✕ two
 * circles, the same size and ring built two ways.
 */
internal fun DrawScope.drawPageChip(fill: Color, ring: Color) {
    val radius = (PageGeometry.CHIP / 2).dp.toPx()
    val width = PageGeometry.CHIP_RING.dp.toPx()
    drawCircle(fill, radius)
    drawCircle(ring, radius - width / 2, style = Stroke(width))
}
