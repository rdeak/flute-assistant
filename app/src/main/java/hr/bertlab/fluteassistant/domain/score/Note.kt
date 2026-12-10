// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.tuner.Accidental

/**
 * One written note of the page, MusicXML's `note`: a [Pitched] note or a [Rest], with its written [value] (its type
 * and dots), a [breath] mark after it (`notations/articulations/breath-mark`) and its [marks] (since 2026-12-09: a rest's
 * have no articulations).
 */
sealed interface Note {
    val value: NoteValue
    val breath: Boolean
    val marks: Marks
}

/**
 * A written note with a [pitch]. [tieStop] and [tieStart]: tied from the written note before it and to the one after it
 * (`tie`, `notations/tied`), over a bar line too. [slurStop] and [slurStart]: a slur ends at it, or begins at it
 * (`notations/slur number="1"`; stop is read before start). [beams]: its beams, level 1 first (`beam number="1"`, `"2"`).
 * [accidental]: the sign printed before it (`accidental`), which is what is shown, not what sounds ([Pitch.alter] is).
 */
data class Pitched(
    val pitch: Pitch,
    override val value: NoteValue,
    val tieStop: Boolean = false,
    val tieStart: Boolean = false,
    val slurStop: Boolean = false,
    val slurStart: Boolean = false,
    val beams: List<BeamValue> = emptyList(),
    val accidental: Accidental? = null,
    override val breath: Boolean = false,
    override val marks: Marks = Marks.NONE,
) : Note

/** A written rest (`rest`). */
data class Rest(override val value: NoteValue, override val breath: Boolean = false, override val marks: Marks = Marks.NONE) : Note
