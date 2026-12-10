// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.PianoHeld
import hr.bertlab.fluteassistant.domain.engrave.PianoPage
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.bar

/** A room along the piano's writing row, in dp at rest from its first item: its left and its width. */
internal data class StepRoom(val x: Float, val width: Float)

/**
 * One item of the piano's writing row, [width] wide at [x]: a piece of piano step [step] (a step held over a bar line is a
 * piece in each bar, so no item is wider than a bar), of the yellow column where the next note goes ([next]), or of
 * neither (a bar line's room between steps, a piece of the flute's line past the piano). [first] is a step's or the
 * column's first piece. A bar line's room is a [slot]: inside a step or the column it is theirs, as the pill runs on over it
 * unbroken (the review of stage 2: a tap there chooses the step), between them it is no one's (a tap there is the stage's).
 */
internal data class RowCell(
    val x: Float,
    val width: Float,
    val step: Int? = null,
    val next: Boolean = false,
    val first: Boolean = true,
    val slot: Boolean = false,
)

/**
 * Where the piano's writing stage stands what it draws (since stage 2 of the piano, spec `2026-12-08-flute-piano-design.md`,
 * "The stage while 🎹 is chosen"): here the piano's steps set the spacing. Each has the room a flute step of its length has
 * ([StaffGeometry.BEAT_WIDTH] a quarter), never under a beat's; a bar line takes [StaffGeometry.BAR_SLOT] where it falls,
 * inside a step too; inside a step a time stands by its share of the step's room; past the piano's end, and where it is
 * empty, time runs at a beat a quarter. The row is as long as the longer part, so under a flute longer than its piano the
 * child scrolls on to read the flute's names. Along the row, in dp at rest from its first item, as the flute's row counts.
 */
internal class PianoWritingGeometry private constructor(
    /** Each piano step's room, its bar lines inside it included. */
    val steps: List<StepRoom>,
    /** The yellow column: where the next note goes, a beat wide at the piano's end, or the held note's room while it grows. */
    val next: StepRoom,
    /** Each bar line's middle. */
    val bars: List<Float>,
    /** The row's whole width. */
    val width: Float,
    /** The row's items, end to end from 0 to [width]. */
    val cells: List<RowCell>,
    private val fluteEnds: IntArray,
    private val froms: IntArray,
    private val tos: IntArray,
    private val lefts: FloatArray,
    private val rooms: FloatArray,
    private val endX: Float,
) {
    /** Each flute line item's pill room, from its start's place to its end's (before a bar line there); none for a breath. */
    val flute: List<StepRoom> by lazy {
        List(fluteEnds.size - 1) { i ->
            val left = after(fluteEnds[i])
            StepRoom(left, if (fluteEnds[i + 1] == fluteEnds[i]) 0f else before(fluteEnds[i + 1]) - left)
        }
    }

    /** The row's item whose room holds [x]: the last that begins at or before it (the first with none). */
    fun cellAt(x: Float): Int {
        var low = 0
        var high = cells.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (cells[middle].x <= x + 0.01f) low = middle + 1 else high = middle
        }
        return maxOf(0, low - 1)
    }

    /** Where [time]'s head stands: [StaffGeometry.HEAD_X] into its room, after a bar line that falls on it. */
    fun xOf(time: PianoTime): Float = after(time.ticks) + StaffGeometry.HEAD_X

    /** Where the room of [t] begins: after a bar line there. */
    private fun after(t: Int): Float {
        if (froms.isEmpty() || t >= tos.last()) return endX + (t - (tos.lastOrNull() ?: 0)) * PER_TICK
        val found = froms.binarySearch(t)
        val i = if (found >= 0) found else maxOf(0, -found - 2)
        return lefts[i] + (t - froms[i]).toFloat() / (tos[i] - froms[i]) * rooms[i]
    }

    /** Where the room of what ends at [t] ends: before a bar line there. */
    private fun before(t: Int): Float {
        if (froms.isEmpty() || t <= 0) return 0f
        if (t > tos.last()) return endX + (t - tos.last()) * PER_TICK
        val found = froms.binarySearch(t)
        val i = if (found >= 0) found - 1 else -found - 2
        return lefts[i] + (t - froms[i]).toFloat() / (tos[i] - froms[i]) * rooms[i]
    }

    /**
     * Where the row stands to follow the column ([next]) in a row [rowWidth] dp wide whose items start [pad] dp in: the item
     * at its start and how far past that item's start, in dp. The item is the last piece of a step before the column (of a
     * sounding one while a key grows a note, [holding], [silent]), as the flute's writing staff keeps its line's last mark or
     * the note before the held one (`StaffLine.anchor`), never a long step whole; the row goes on by as much as the column's
     * end, [COLUMN_AIR] after it, needs to stand in view, as the flute's held head does (`StaffGeometry.followScroll`).
     */
    fun follow(rowWidth: Float, pad: Float, holding: Boolean, silent: (Int) -> Boolean): Pair<Int, Float> {
        if (cells.isEmpty()) return 0 to 0f
        // The column's first cell: the first at or past its place (cells are in order; a binary search).
        var low = 0
        var high = cells.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (cells[middle].x < next.x - 0.01f) low = middle + 1 else high = middle
        }
        val column = minOf(low, cells.lastIndex)
        // Back from it, the last piece of a step (of a sounding one while a key grows a note); the column if none.
        var kept = column
        var any = -1
        for (i in column - 1 downTo 0) {
            val step = cells[i].step ?: continue
            if (cells[i].slot) continue
            if (any < 0) any = i
            if (!holding || !silent(step)) {
                kept = i
                break
            }
        }
        if (kept == column && any >= 0) kept = any
        val into = maxOf(0f, pad + next.x + next.width + COLUMN_AIR - cells[kept].x - rowWidth)
        return kept to into
    }

    companion object {
        /** The flute's names' pills, the piano's, and the block of the two with the staves between them, at full spacing. */
        const val FLUTE_PILL = 23f
        const val PIANO_PILL = 36f
        const val BLOCK = 206f

        /** The staves' room between the two rows of pills. */
        const val STAVES = BLOCK - FLUTE_PILL - PIANO_PILL

        /**
         * The least room, in spaces, over the upper staff (under the flute's names), between the staves and under the lower
         * (over the piano's names): the drawing's, the top lines 98 and 164 dp into the A55's box.
         */
        const val TOP_ROOM = 1.5f
        const val MIDDLE_ROOM = 2.6f
        const val BOTTOM_ROOM = 2.6f

        /** How far the yellow column reaches over the flute's names and under the piano's. */
        const val COLUMN_AIR = 6f

        private const val PER_TICK = StaffGeometry.BEAT_WIDTH / PianoTime.PER_QUARTER

        /**
         * Where the block's top stands in a box [box] tall: centred between the toggle's shadow and the box's bottom while
         * the [toggle] stands in the box (on its side), and in the whole box where it stands over it (upright, since
         * 2026-12-10, the writing screen's top row).
         */
        fun blockTop(box: Float, toggle: Boolean = true): Float {
            val over = if (toggle) StaffGeometry.TOGGLE_SHADOW_END else 0f
            return over + (box - over - BLOCK) / 2
        }

        /** Where the book's top stands in a box [box] tall: its middle on the piano's names' middle. */
        fun bookTop(box: Float): Float = blockTop(box) + BLOCK - PIANO_PILL / 2 - StaffGeometry.BOOK_BUTTON_HEIGHT / 2

        /** The staves that hold [page] between the two rows of pills: as Play's card spaces them, in the drawing's rooms. */
        fun lines(page: PianoPage): PianoGeometry.Lines = PianoGeometry.fit(page, STAVES, TOP_ROOM, MIDDLE_ROOM, BOTTOM_ROOM)

        /** [score]'s row, with [held] the key a finger holds on the piano (a note or a silence growing at the end, or not). */
        fun of(score: Score, held: PianoHeld?): PianoWritingGeometry = Builder(score, held).build()
    }

    private class Builder(private val score: Score, held: PianoHeld?) {
        private val bar = PianoTime.of(score.time.bar).ticks
        private val firstBar = bar - PianoTime.of(score.startAt).ticks
        private val steps = score.piano.steps
        private val heldStep = held?.takeIf { !it.replaces }?.start?.let { at -> steps.indexOfFirst { it.start == at }.takeIf { it >= 0 } }

        private var x = 0f
        private var slotAt = -1
        private val froms = mutableListOf<Int>()
        private val tos = mutableListOf<Int>()
        private val lefts = mutableListOf<Float>()
        private val rooms = mutableListOf<Float>()
        private val cells = mutableListOf<RowCell>()
        private val bars = mutableListOf<Float>()

        private fun isBar(t: Int) = t >= firstBar && (t - firstBar) % bar == 0

        /** The first bar line after [t]. */
        private fun nextBar(t: Int) = if (t < firstBar) firstBar else firstBar + ((t - firstBar) / bar + 1) * bar

        /** A bar line's room at [t], once, where one falls: inside [step] or the column ([next]), theirs. */
        private fun slot(t: Int, step: Int? = null, next: Boolean = false) {
            if (!isBar(t) || slotAt == t) return
            cells += RowCell(x, StaffGeometry.BAR_SLOT, step, next, first = false, slot = true)
            bars += x + StaffGeometry.BAR_SLOT / 2
            x += StaffGeometry.BAR_SLOT
            slotAt = t
        }

        /** [from] to [to] laid out in [room] (and the bar lines that fall in it), in a piece a bar. */
        private fun place(from: Int, to: Int, room: Float, step: Int? = null, next: Boolean = false): StepRoom {
            slot(from)
            val start = x
            var at = from
            while (at < to) {
                val cut = minOf(to, nextBar(at))
                val piece = room * (cut - at) / (to - from)
                froms += at
                tos += cut
                lefts += x
                rooms += piece
                cells += RowCell(x, piece, step, next, first = at == from)
                x += piece
                if (cut < to) slot(cut, step, next)
                at = cut
            }
            return StepRoom(start, x - start)
        }

        fun build(): PianoWritingGeometry {
            val stepRooms = steps.mapIndexed { i, step ->
                val ticks = (step.end - step.start).ticks
                place(step.start.ticks, step.end.ticks, maxOf(StaffGeometry.BEAT_WIDTH, ticks * PER_TICK), step = i)
            }
            val end = score.piano.end.ticks
            val next = heldStep?.let { stepRooms[it] } ?: place(end, end + PianoTime.PER_QUARTER, StaffGeometry.BEAT_WIDTH, next = true)
            val line = score.line.items
            val ends = line.runningFold(0) { sum, item -> sum + PianoTime.of(item.duration).ticks }
            var at = if (heldStep != null) end else end + PianoTime.PER_QUARTER
            while (at < ends.last()) {
                val cut = minOf(ends.last(), nextBar(at))
                place(at, cut, (cut - at) * PER_TICK)
                at = cut
            }
            slot(maxOf(at, ends.last()))
            return PianoWritingGeometry(
                stepRooms, next, bars, x, cells, ends.toIntArray(),
                froms.toIntArray(), tos.toIntArray(), lefts.toFloatArray(), rooms.toFloatArray(), x,
            )
        }
    }
}
