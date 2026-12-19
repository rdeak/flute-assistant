// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Sounding

/**
 * The part of the tune a child has chosen on the flute's first screen (since 2026-12-15, spec
 * `2026-12-15-flute-play-a-part-design.md`, "The part and its band"): the run of steps from [first] to [last], indexes
 * into `Line.items`, both included. A rest counts as a step. An end is never a [Breath]: [of] moves one off a breath, and
 * [PartEdit] does after writing. That a step is no breath cannot be checked here, without the line; a part is only ever
 * made by those two.
 */
data class ChosenPart(val first: Int, val last: Int) {
    init {
        require(first in 0..last) { "a part runs from a step to the same or a later one: $first..$last" }
    }

    /** The steps it holds, in order. */
    val steps: IntRange get() = first..last

    /** Whether step [index] is in the part. */
    operator fun contains(index: Int): Boolean = index in first..last

    /** Its steps of [line], in order: those the line has (a part that reaches past its end stops there). */
    fun items(line: List<LineItem>): List<LineItem> = line.slice(first..last.coerceAtMost(line.lastIndex))

    /**
     * Whether Play of this part goes on to the tune's end: no note or rest of [items], the child's own line, follows it, a
     * trailing [Breath] not counting. A part never ends on a breath and the breath key can write one last, so this reads
     * what follows [last] and never whether [last] is the line's last index (a breath's, when the line ends on one). Play's
     * own line is the wrong one to ask: it carries the rest `Performance.scoreToPlay` adds up to the piano's end, which
     * would always follow.
     */
    fun throughEnd(items: List<LineItem>): Boolean = items.drop(last + 1).all { it is Breath }

    companion object {
        /**
         * The part two touches choose in [items]: the step held, [from], and the step under the finger, [to], in either
         * order (a step past the line's end is its last step, one before its start the first). An end on a breath moves to
         * the next step inward; two touches that leave only breaths choose the step after them, else the one before (so a
         * single breath held alone chooses the step after it, at the line's end the one before). Null when [items] has no
         * [Sounding]: a line of rests has no part.
         */
        fun of(items: List<LineItem>, from: Int, to: Int): ChosenPart? {
            if (items.none { it is Sounding }) return null
            val low = minOf(from, to).coerceIn(0, items.lastIndex)
            val high = maxOf(from, to).coerceIn(0, items.lastIndex)
            items.withoutBreathEnds(low, high)?.let { return ChosenPart(it.first, it.last) }
            val step = (high + 1..items.lastIndex).firstOrNull { items[it] !is Breath }
                ?: (low - 1 downTo 0).firstOrNull { items[it] !is Breath }
            return step?.let { ChosenPart(it, it) }
        }
    }
}

/**
 * Where the part stands once writing has changed the line (since 2026-12-15, spec "What keeps and what clears the
 * part", "Writing moves it with its notes"): a note put before the part moves it on, one put inside it (after its
 * first step, up to its last) joins it, one put right after its last stays out, a changed note stays in it, and an
 * erased one leaves it. Plain Kotlin on the line's items, as the keys left them (`ScoreWriter`'s line).
 */
object PartEdit {
    /**
     * Where an edit was made, as [after]'s `near` wants it, from what the caller knew before it: the chosen step ([selected]),
     * else the caret ([caret], null for the end of the line, [beforeSize]), less one when the line got shorter ([afterSize]
     * under [beforeSize]). This mirrors the step `ScoreWriter.erase` takes out, the chosen one else the one before the caret
     * (a key writes at the caret and a step chosen in its place, so those need no less one): a change to erase's target
     * changes it here (`PartEditTest` drives a real writer to pin that). All the line's own sizes and places: plain ints.
     */
    fun near(selected: Int?, caret: Int?, beforeSize: Int, afterSize: Int): Int =
        selected ?: ((caret ?: beforeSize) - if (afterSize < beforeSize) 1 else 0)

    /**
     * [part] after the line went from [before] to [after], or null when the part is gone: all its steps were erased, or
     * it held a note and holds none now, or only a breath is left of it, or [after] has no note at all (a line of rests has no
     * part, as in [ChosenPart.of]). [near] is where the edit was made, as the line stood before it: the chosen step; else
     * the caret, less one when the line got shorter (the caller works it out). A run of equal steps leaves the edit's place
     * open, and [near] says which one of them was meant.
     *
     * The edit is the steps that differ between the two lines, and a step's slur is not part of what differs: the writer
     * unslurs the note after an erased one, or after a rest or a note put in front of it, so such a neighbour is no part of
     * the edit (a slur put on a step or taken off it changes nothing here). With `p` the steps they share at the start and
     * `s` at the end (counted so that they never overlap), the edit starts at [near] kept between the end of the shared
     * start and where the shared end begins, and takes `removed` steps of [before] for `put` steps of [after]. A step of the
     * part before the edit stays, one after it moves by what was put less what was taken, and one the edit took goes
     * to where it put its own, so an end falls at the edit's start or on the last step it put.
     */
    fun after(part: ChosenPart, before: List<LineItem>, after: List<LineItem>, near: Int): ChosenPart? {
        if (after.none { it is Sounding }) return null
        val shared = minOf(before.size, after.size)
        val p = (0 until shared).firstOrNull { !sameStep(before[it], after[it]) } ?: shared
        val s = (0 until shared).firstOrNull { !sameStep(before[before.lastIndex - it], after[after.lastIndex - it]) } ?: shared
        val common = minOf(p + s, shared)
        val start = near.coerceIn(common - s, p)
        val removed = before.size - common
        val put = after.size - common
        val first = when {
            part.first < start -> part.first
            part.first >= start + removed -> part.first - removed + put
            else -> start
        }
        val last = when {
            part.last < start -> part.last
            part.last >= start + removed -> part.last - removed + put
            else -> start + put - 1
        }
        val kept = after.withoutBreathEnds(first, minOf(last, after.lastIndex)) ?: return null
        val held = part.steps.any { before.getOrNull(it) is Sounding }
        if (held && kept.none { after[it] is Sounding }) return null
        return ChosenPart(kept.first, kept.last)
    }
}

/** [first] to [last] of these less the breaths at its two ends, as a part begins and ends on a step; null when nothing is left. */
private fun List<LineItem>.withoutBreathEnds(first: Int, last: Int): IntRange? {
    var from = first
    var to = last
    while (from <= to && this[from] is Breath) from++
    while (to >= from && this[to] is Breath) to--
    return if (from <= to) from..to else null
}

/** Whether two steps are the same but for a slur: a [Sounding]'s `slurred` is the writer's to change on a neighbour. */
private fun sameStep(x: LineItem, y: LineItem): Boolean = x == y || x.unslurred() == y.unslurred()

private fun LineItem.unslurred(): LineItem = if (this is Sounding && slurred) copy(slurred = false) else this
