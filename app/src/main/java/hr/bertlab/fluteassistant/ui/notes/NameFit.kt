// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

/** A shrunk name a little under the measure, so rounding in the text never costs it its last pixel. */
private const val NAME_FIT_MARGIN = 0.97f

/**
 * The size a measured name [width] wide at [font] is drawn at in [room]: [font] where it fits, else lowered by room ÷ width, a little
 * under the measure ([NAME_FIT_MARGIN]). The notes tab's one rule for a name too long for its picture (2026-12-17, four more
 * languages): a balloon's ([HoldGeometry.nameFont]), a scale's pill's and a bead's. Each keeps its own room, its floor and what it
 * does under the floor. The three in any one unit.
 */
internal fun fittedFont(font: Float, width: Float, room: Float): Float = if (width <= room) font else font * room / width * NAME_FIT_MARGIN
