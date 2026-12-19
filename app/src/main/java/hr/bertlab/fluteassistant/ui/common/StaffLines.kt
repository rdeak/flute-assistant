// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import hr.bertlab.fluteassistant.domain.notes.StaffNotes

// What every staff in the app draws alike, written once (since 2026-12-04; each staff had its own loops): its five lines
// and a note's ledger lines, at the heights the staff itself gives its places, so each keeps its own sizes.

/**
 * Where [place] stands on a staff whose bottom line (e1) is at [bottomLine] and whose lines are [gap] apart: two places to
 * a line gap, counted as every staff in the app counts them (`NoteSpelling.placeOf`: c1 = 0, e1 = 2, f2 = 10). The Fingers
 * tab's small staff and the game tile's stand their notes by it; the larger staffs keep a frame of their own.
 */
fun staffY(place: Int, bottomLine: Float, gap: Float): Float = bottomLine - (place - StaffNotes.LINE_POSITIONS.first()) * gap / 2

/** A staff's five lines ([StaffNotes.LINE_POSITIONS]) from [left] to [right], [width] thick, each at the height [yOf] gives its place. */
fun DrawScope.drawStaffLines(color: Color, left: Float, right: Float, width: Float, yOf: (Int) -> Float) {
    for (place in StaffNotes.LINE_POSITIONS) {
        val y = yOf(place)
        drawLine(color, Offset(left, y), Offset(right, y), width)
    }
}

/**
 * The ledger lines a note at [place] needs ([StaffNotes.ledgerLinesFor]), [width] thick, from [left] before its head's
 * middle [cx] to [right] after it (the flute's stops short of a sign on the left), each at the height [yOf] gives its place.
 */
fun DrawScope.drawLedgerLines(color: Color, place: Int, cx: Float, left: Float, right: Float = left, width: Float, yOf: (Int) -> Float) =
    drawLedgerLinesBetween(color, place, from = cx - left, to = cx + right, width, yOf)

/**
 * The same lines [from] one x [to] another: a chord's, which reach from its leftmost head to its rightmost. Its own name, not
 * an overload: a call of [drawLedgerLines] that leaves `right` out would be read as this one.
 */
fun DrawScope.drawLedgerLinesBetween(color: Color, place: Int, from: Float, to: Float, width: Float, yOf: (Int) -> Float) {
    for (ledger in StaffNotes.ledgerLinesFor(place)) {
        val y = yOf(ledger)
        drawLine(color, Offset(from, y), Offset(to, y), width)
    }
}
