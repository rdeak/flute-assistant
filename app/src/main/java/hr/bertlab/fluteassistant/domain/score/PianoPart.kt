// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

/**
 * A time in the piano part, from where the flute's line starts ([Score.startAt]): its own unit, [PER_QUARTER] to the
 * quarter note, so a sixteenth is 12 and a triplet eighth 16 (spec `2026-12-08-flute-piano-design.md`, "The piano part").
 * A flute [Duration] turns into it exactly ([of]); [Duration] itself does not change.
 */
@JvmInline
value class PianoTime(val ticks: Int) : Comparable<PianoTime> {
    operator fun plus(other: PianoTime): PianoTime = PianoTime(ticks + other.ticks)

    operator fun minus(other: PianoTime): PianoTime = PianoTime(ticks - other.ticks)

    override operator fun compareTo(other: PianoTime): Int = ticks.compareTo(other.ticks)

    override fun toString(): String = "PianoTime($ticks)"

    /** This time as a written length when it is whole sixteenths, the flute's unit; null for a time between two (a triplet's). */
    fun wholeDuration(): Duration? = if (ticks % PER_SIXTEENTH == 0) Duration(ticks / PER_SIXTEENTH) else null

    /** This time as a written length, to the nearest sixteenth. */
    fun durationNearest(): Duration = Duration((ticks + PER_SIXTEENTH / 2) / PER_SIXTEENTH)

    /** This time as a written length, a part of a sixteenth counted as a whole one. */
    fun durationUp(): Duration = Duration((ticks + PER_SIXTEENTH - 1) / PER_SIXTEENTH)

    companion object {
        /** The ticks in a quarter note. */
        const val PER_QUARTER = 48

        /** The ticks in a sixteenth, the flute's unit ([Duration.SIXTEENTH]). */
        const val PER_SIXTEENTH = PER_QUARTER / 4

        val ZERO = PianoTime(0)

        /** [duration] in the piano's time, exactly. */
        fun of(duration: Duration): PianoTime = PianoTime(duration / Duration.SIXTEENTH * PER_SIXTEENTH)
    }
}

/** Which of the piano's two lines a note is written on: the upper (treble) or the lower (bass). */
enum class Hand { UPPER, LOWER }

/** One piano note: its [pitch], when it is struck and how long it is held, and the [hand] that plays it. */
data class PianoNote(val pitch: Pitch, val start: PianoTime, val length: PianoTime, val hand: Hand) {
    /** When it is let go. */
    val end: PianoTime get() = start + length
}

/**
 * A step of the piano, what the child can tap: the [notes] struck at [start], in both hands, sounding until [end] (the
 * next step's start, or when all that sounds has ended); with no notes, a silence: a time when nothing sounds.
 */
data class PianoStep(val start: PianoTime, val end: PianoTime, val notes: List<PianoNote>)

/**
 * A tune's piano part (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`, "The piano part"): what sounds, its
 * [notes] in order (by start, the upper hand first, low to high), and where the part [end]s, so a silence at its end is
 * kept. A value: made only by [of], which keeps a piano's notes only and never lets one hand hold one key twice. Its
 * [steps] are worked out from the notes, never stored. Empty when it has no length: no note and no silence.
 */
class PianoPart private constructor(val notes: List<PianoNote>, val end: PianoTime) {

    /** True when there is nothing in it, not even a silence: what a book keeps and a file writes is asked by this. */
    val isEmpty: Boolean get() = end == PianoTime.ZERO

    /** True when it has a note: what is heard and shown as a piano is asked by this (a part of silence alone is none there). */
    val hasNotes: Boolean get() = notes.isNotEmpty()

    /**
     * Its steps in order: one wherever a note is struck, holding every note struck then, until the next is struck or all
     * that sounds has ended; a silence from there to the next strike or the part's end, and before the first strike.
     */
    val steps: List<PianoStep> by lazy { stepsOf(notes, end) }

    override fun equals(other: Any?): Boolean = other is PianoPart && other.notes == notes && other.end == end

    override fun hashCode(): Int = 31 * notes.hashCode() + end.hashCode()

    override fun toString(): String = "PianoPart(notes=$notes, end=$end)"

    companion object {
        /** A piano's lowest key, A0. */
        const val LOWEST = 21

        /** A piano's highest key, C8. */
        const val HIGHEST = 108

        val EMPTY = PianoPart(emptyList(), PianoTime.ZERO)

        /**
         * The most quarters of the tune in which a piano's note or silence may begin (since 2026-12-10; the file reader's
         * alone from 2026-12-09): the reader keeps no note that begins later, and the keys begin nothing there
         * (`PianoWriter`). Play's rest after the flute is one step of the staff's row, about 36 dp a quarter at most, and
         * Compose lays out no item over 262,143 px: at the running staff's 4/3 on a phone of 4 px a dp, a part that ends by
         * [MAX_END_QUARTERS] keeps it under 95% of that (`PianoTailWidthTest`; 1,600 quarters went over in every time
         * signature, the final review of 2026-12-09).
         */
        const val MAX_QUARTERS = 1_200

        /**
         * The latest a part ends, in quarters (since 2026-12-10, the review of the piano's keys): a note begun before
         * [MAX_QUARTERS] sounds at most a bar on, and the longest bar a file brings is sixteen whole notes. The reader keeps
         * no silence past it.
         */
        const val MAX_END_QUARTERS = MAX_QUARTERS + 64

        /** [MAX_QUARTERS] as a time: nothing begins at or after it. */
        val LIMIT = PianoTime(MAX_QUARTERS * PianoTime.PER_QUARTER)

        /** [MAX_END_QUARTERS] as a time. */
        val LATEST_END = PianoTime(MAX_END_QUARTERS * PianoTime.PER_QUARTER)

        /**
         * The part of [notes], ending at [end] or at its last note's end if that is later. A note off the piano (A0 to
         * C8), with no length or struck before the part starts is left out. One hand never holds one key twice: of two
         * struck together the longer stays, and one struck while the other still sounds cuts it there.
         */
        fun of(notes: List<PianoNote>, end: PianoTime = PianoTime.ZERO): PianoPart {
            val kept = mutableListOf<PianoNote>()
            val sounding = HashMap<Pair<Hand, Int>, Int>() // a hand's key: its last note's place in kept
            val played = notes
                .filter { it.pitch.midi in LOWEST..HIGHEST && it.length > PianoTime.ZERO && it.start >= PianoTime.ZERO }
                .sortedWith(compareBy<PianoNote> { it.start }.thenByDescending { it.length })
            for (note in played) {
                val key = note.hand to note.pitch.midi
                val before = sounding[key]?.let { kept[it] }
                if (before != null && before.end > note.start) {
                    if (before.start == note.start) continue
                    kept[sounding.getValue(key)] = before.copy(length = note.start - before.start)
                }
                sounding[key] = kept.size
                kept += note
            }
            val ordered = kept.sortedWith(compareBy<PianoNote> { it.start }.thenBy { it.hand }.thenBy { it.pitch.midi })
            val last = ordered.maxOfOrNull { it.end } ?: PianoTime.ZERO
            return if (ordered.isEmpty() && end <= PianoTime.ZERO) EMPTY else PianoPart(ordered, maxOf(end, last))
        }

        private fun stepsOf(notes: List<PianoNote>, end: PianoTime): List<PianoStep> {
            val steps = mutableListOf<PianoStep>()
            val struck = notes.groupBy { it.start }
            val starts = struck.keys.toList()
            var until = PianoTime.ZERO // when all struck so far has ended
            for ((i, start) in starts.withIndex()) {
                if (until < start) steps += PianoStep(until, start, emptyList())
                val group = struck.getValue(start)
                until = maxOf(until, group.maxOf { it.end })
                val next = starts.getOrNull(i + 1)
                steps += PianoStep(start, if (next != null) minOf(next, until) else until, group)
            }
            if (until < end) steps += PianoStep(until, end, emptyList())
            return steps
        }
    }
}
