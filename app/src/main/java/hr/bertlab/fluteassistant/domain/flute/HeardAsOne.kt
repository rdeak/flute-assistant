// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Sounding

/**
 * What Listen to me hears as one note (since 2026-11-16, the ⌒ key; `Joins` until the line, 2026-11-26): a note slurred
 * to a note of its letter, in any octave. A tie is that (and one sounding note once the line is in order); a slur to the
 * same letter in another octave is too, since Listen to me judges a letter in any octave and cannot hear that step. It
 * judges whether a note slurred to another letter was tongued ([fromOtherLetter]). Pure Kotlin.
 */
object HeardAsOne {
    /** Whether the note at [index] is slurred to a note of the same letter before it, in any octave: a tie, or an octave slur. */
    fun withBefore(items: List<LineItem>, index: Int): Boolean = slurredInLetter(items, index) == true

    /** The last step of the notes heard as one that start at [head]: [head] itself when none is slurred on in its letter. */
    fun last(items: List<LineItem>, head: Int): Int {
        var end = head
        while (withBefore(items, end + 1)) end++
        return end
    }

    /**
     * Where a walk [at] into the notes heard as one from [head] stands: the step among them it has reached, and how far
     * into that step. Listen to me walks a tie or an octave slur as one note, counted from
     * its first note's head ([last]); the staff draws the animal on the note it is over. Past the last of them it stays on
     * the last, however far.
     */
    fun placeOf(items: List<LineItem>, head: Int, at: Duration): Pair<Int, Duration> {
        var index = head
        var left = at
        while (withBefore(items, index + 1)) {
            val length = items[index].duration
            if (left < length) break
            left -= length
            index++
        }
        return index to left
    }

    /** Whether the note at [index] is slurred to a note of another letter before it: a slur Listen to me can hear. */
    fun fromOtherLetter(items: List<LineItem>, index: Int): Boolean = slurredInLetter(items, index) == false

    /** Whether the note at [index], slurred to the note before it, has that note's letter in any octave; null when it is not a note slurred to a note. */
    private fun slurredInLetter(items: List<LineItem>, index: Int): Boolean? {
        val note = items.getOrNull(index) as? Sounding ?: return null
        val before = items.getOrNull(index - 1) as? Sounding ?: return null
        return if (note.slurred) TuneCheck.samePitchClass(note.midi, before.midi) else null
    }
}

/** The note written at [index], which must be a sounding note. */
internal fun List<LineItem>.midiAt(index: Int): Int = (this[index] as Sounding).midi
