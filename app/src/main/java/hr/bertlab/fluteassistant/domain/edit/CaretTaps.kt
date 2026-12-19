// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

/** What a tap on a step left: the step [selected] (null: none) and the [caret] between steps. */
internal data class Tapped(val selected: Int?, val caret: Int)

/**
 * The taps' table of the two writing staves (the flute's: spec `2026-12-12-flute-writing-caret-and-length-round-design.md`,
 * "Taps on the writing staff"; the piano's is the same, `2026-12-15-piano-caret-design.md`), so [ScoreWriter] and
 * [PianoWriter] cannot disagree on it. A tap on a bar line is the tap on the step before it (each writer's `tapStep` is
 * given its index), so the table is the bar line's too. Plain numbers: what each writer does besides (the refusals, the
 * sticker face, a waiting join, the rejoin window) is its own.
 */
internal object CaretTaps {

    /**
     * The tap on the step at [index], with step [selected] chosen (null: none) and the caret at [caret]: the caret goes
     * right after the step; the step is chosen when the caret already stood after it with nothing chosen, and nothing is
     * chosen otherwise (the chosen step is let go, as is any other).
     */
    fun tap(index: Int, selected: Int?, caret: Int): Tapped =
        Tapped(selected = if (selected == null && caret == index + 1) index else null, caret = index + 1)
}
