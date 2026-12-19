// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.ui.common.OutlineWidth

/**
 * The air a measured name keeps in the room made for it, in dp: the room is rounded to whole pixels and the text is not. The
 * staff's steps' ([nameRooms]) and the heard bubble's (`StaffMarks`).
 */
internal const val MEASURED_NAME_AIR = 1f

/**
 * What a measured name keeps clear inside its pill, in dp: the outline's inset either side and [MEASURED_NAME_AIR]. The
 * staff's steps' ([nameRooms]) and the piano's writing pills'.
 */
internal val NAME_INSET = 2 * OutlineWidth.value + MEASURED_NAME_AIR

/**
 * [line] with each sounding step's [LineMark.Step.nameRoom] set to what its name lacks (since 2026-12-17, four more
 * languages, the user's pick B): [nameWidthDp] is the name's width in dp at the names' floor ([StaffGeometry.NAME_FLOOR]),
 * which keeps [NAME_INSET] in a box the step's first beat's room and the room before
 * its first head wide, less the gap between pills ([StepPill]). The floor and the inset are dp at any [scale], the room
 * staff units, so a staff drawn smaller asks for more of them. A name that fits, a rest and a breath ask for nothing, and a
 * line where nothing asks is handed back as it is. The beams and the slurs are the line's own.
 */
fun nameRooms(line: StaffLine, items: List<LineItem>, scale: Float, nameWidthDp: (Pitch) -> Float): StaffLine {
    var changed = false
    val marks = line.marks.map { mark ->
        val pitch = (mark as? LineMark.Step)?.let { (items.getOrNull(it.index) as? Sounding)?.pitch } ?: return@map mark
        val need = (nameWidthDp(pitch) + NAME_INSET) / scale
        val has = StaffGeometry.BEAT_WIDTH + StaffGeometry.signRoom(mark) - StaffGeometry.PILL_GAP
        val room = maxOf(0f, need - has)
        if (room == mark.nameRoom) {
            mark
        } else {
            changed = true
            mark.copy(nameRoom = room)
        }
    }
    return if (changed) StaffLine(marks, line.beams, line.slurs) else line
}
