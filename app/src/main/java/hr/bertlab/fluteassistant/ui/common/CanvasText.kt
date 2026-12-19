// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText

/**
 * Draws [layout], text measured for a picture (a balloon's name, a slot's ❓), with its middle on [centre]. Written once
 * since 2026-12-04: the notes tab's four pictures each worked the corner out themselves.
 */
fun DrawScope.drawTextCentred(layout: TextLayoutResult, centre: Offset) =
    drawText(layout, topLeft = Offset(centre.x - layout.size.width / 2f, centre.y - layout.size.height / 2f))

/** Draws [layout] centred across on [x] with its baseline at [baseline]: a figure on a staff, which stands by its baseline. */
fun DrawScope.drawTextOnBaseline(layout: TextLayoutResult, x: Float, baseline: Float, color: Color = Color.Unspecified) =
    drawText(layout, color = color, topLeft = Offset(x - layout.size.width / 2f, baseline - layout.firstBaseline))
