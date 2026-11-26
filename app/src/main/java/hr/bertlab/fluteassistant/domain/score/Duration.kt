// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature

/**
 * A length of written time as MusicXML's `<duration>` counts it: in divisions, [PER_QUARTER] to the quarter note, so a
 * sixteenth is one. Also a place in a bar or in a note, counted from its start. Never milliseconds: a pulse turns one into
 * the other (`Pulse.ms`). The one type for every written length since 2026-11-26 (the user: "so everything is unified
 * and has same logic for duration"); a written note's own length is its [NoteValue], a hold's its `HoldLength`.
 */
@JvmInline
value class Duration(val divisions: Int) : Comparable<Duration> {
    operator fun plus(other: Duration): Duration = Duration(divisions + other.divisions)

    operator fun minus(other: Duration): Duration = Duration(divisions - other.divisions)

    operator fun times(count: Int): Duration = Duration(divisions * count)

    /** How many whole [other] fit. */
    operator fun div(other: Duration): Int = divisions / other.divisions

    /** What is left after them. */
    operator fun rem(other: Duration): Duration = Duration(divisions % other.divisions)

    override operator fun compareTo(other: Duration): Int = divisions.compareTo(other.divisions)

    /** In quarter notes: 1.5 for a dotted quarter. */
    val quarters: Double get() = divisions.toDouble() / PER_QUARTER

    /** In half beats, eighth notes: the unit Your turn's rules count their slack in (`ListenRun.Rules`). */
    val halfBeats: Double get() = divisions / (PER_QUARTER / 2.0)

    override fun toString(): String = "Duration($divisions)"

    companion object {
        /** MusicXML's divisions to a quarter note, as the app writes them. */
        const val PER_QUARTER = 4

        val ZERO = Duration(0)
        val SIXTEENTH = Duration(1)
        val EIGHTH = Duration(2)
        val QUARTER = Duration(PER_QUARTER)
        val HALF = Duration(2 * PER_QUARTER)
        val WHOLE = Duration(4 * PER_QUARTER)
    }
}

/** The sum of [this] lengths. */
fun Iterable<Duration>.sum(): Duration = Duration(sumOf { it.divisions })

/** How long one click of this bar lasts: a quarter in x/4, an eighth in x/8, a half in 2/2. */
val TimeSignature.click: Duration get() = Duration(Duration.WHOLE.divisions / noteValue)

/** How long a bar of this time signature is: a whole note for 4/4, a dotted half for 6/8. */
val TimeSignature.bar: Duration get() = click * beatsPerBar
