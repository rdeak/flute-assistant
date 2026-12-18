// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.engrave.PianoPage
import hr.bertlab.fluteassistant.domain.score.PianoStep
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.bar

/**
 * A room along the piano's writing row, in dp at rest from its first item: its left, its width and the room its names stand
 * in from its left ([nameWidth]): its first beat's, or more where its names need it at their floor (since 2026-12-17, four
 * more languages: B, a step widens for its name).
 */
internal data class StepRoom(val x: Float, val width: Float, val nameWidth: Float = minOf(width, StaffGeometry.BEAT_WIDTH))

/** Whose names a room holds, for [PianoWritingGeometry.of]: piano step [Piano.step]'s, or the flute line's item [Flute.item]'s. */
internal sealed class NameAt {
    data class Piano(val step: Int) : NameAt()
    data class Flute(val item: Int) : NameAt()
}

/**
 * One item of the piano's writing row, [width] wide at [x]: a piece of piano step [step] (a step held over a bar line is a
 * piece in each bar, so no item is wider than a bar), or of none (a bar line's room after a step, a piece of the flute's
 * line past the piano, the empty row's one beat). [first] is a step's first piece. A bar line's room is a [slot]: inside a
 * step it is the step's, as the pill runs on over it unbroken (the review of stage 2: a tap there is a tap on that step), after
 * a step, between two steps or at the piano's end, it is the bar's since 2026-12-15 (a tap there is the tap on the step before
 * it, [PianoWritingGeometry.stepBeforeBar]); one in the flute's time past the piano is no one's, and a tap there is the
 * stage's. The yellow column's piece (`next`) went on 2026-12-15 with the column.
 */
internal data class RowCell(
    val x: Float,
    val width: Float,
    val step: Int? = null,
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
 * A held note's room is its step's as it grows (since 2026-12-15, when the caret took the yellow column's place).
 */
internal class PianoWritingGeometry private constructor(
    /** Each piano step's room, its bar lines inside it included. */
    val steps: List<StepRoom>,
    /** Each bar line's middle. */
    val bars: List<Float>,
    /** The row's whole width. */
    val width: Float,
    /** The row's items, end to end from 0 to [width]. */
    val cells: List<RowCell>,
    /** Where each flute line item starts, in ticks, and the last one ends. */
    private val fluteEnds: IntArray,
    private val froms: IntArray,
    private val tos: IntArray,
    private val lefts: FloatArray,
    private val rooms: FloatArray,
    private val endX: Float,
    /** Each step's last piece among [cells] (a bar line's room inside it not), for [anchor] and [headX]. */
    private val lastPieces: IntArray,
    /** Where the caret at the piano's end stands ([caretX]). */
    private val endCaret: Float,
    /** What each flute line item's names need ([of]), none past its end. */
    private val fluteNeeds: FloatArray,
) {
    /**
     * Each flute line item's pill room, from its start's place to its end's (before a bar line there), and its names' room;
     * none for a breath.
     */
    val flute: List<StepRoom> by lazy {
        List(fluteEnds.size - 1) { i ->
            val left = after(fluteEnds[i])
            StepRoom(left, if (fluteEnds[i + 1] == fluteEnds[i]) 0f else before(fluteEnds[i + 1]) - left).named(fluteNeeds.getOrElse(i) { 0f })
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

    /**
     * The piano step before cell [cell] when it is a bar line's room after a step, else null: a room inside a step is that
     * step's, and one in the flute's time past the piano has no piano step before it (the stage's). The steps run from the
     * piano's start to its end, so a room with a step before it falls between two steps or at the piano's end, after a full
     * last bar, which is that last step's as the flute's last bar line is its last step's.
     */
    fun stepBeforeBar(cell: Int): Int? {
        if (!cells[cell].slot || cells[cell].step != null) return null
        return cells.getOrNull(cell - 1)?.step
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
     * The caret's x along the row (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`, "The stage"), for the caret at
     * [caret], a place between the piano's steps, 0 to their count, as the flute's (`StaffGeometry.caretX`): before the first
     * step at its start; between two steps on their boundary, or on the bar line between them, its middle; at the end
     * [StaffGeometry.CARET_END_X] past the last step, or [StaffGeometry.CARET_END_X_AFTER_BAR] past a bar line at the piano's
     * end; on an empty piano [StaffGeometry.CARET_END_X] into the row.
     */
    fun caretX(caret: Int): Float = when {
        caret >= steps.size -> endCaret
        caret <= 0 -> steps[0].x
        else -> {
            val room = steps[caret]
            val gap = room.x - steps[caret - 1].let { it.x + it.width }
            if (gap > 0.01f) room.x - StaffGeometry.BAR_SLOT / 2 else room.x
        }
    }

    /**
     * The item the row stands at its left edge when it goes to the caret at [caret] (`StaffGeometry.WritingMove.ToAnchor`):
     * the first before the first step, else the last piece of the step before the caret, so that step's end and the caret after
     * it stand in view and a long step is never kept whole, at the end too, where a flute longer than the piano would take the
     * last items past the caret.
     */
    fun anchor(caret: Int): Int = if (caret <= 0 || steps.isEmpty()) 0 else lastPieces[minOf(caret, steps.size) - 1]

    /**
     * Where the head of piano step [step] stands along the row, the one a key held on it grows: its last,
     * [StaffGeometry.HEAD_X] into its last piece, past the last bar line inside it (the flute's `heads.last()`).
     */
    fun headX(step: Int): Float = cells[lastPieces[step]].x + StaffGeometry.HEAD_X

    /**
     * Where the row goes while a key grows piano step [step] in a row [rowWidth] dp wide (`StaffGeometry.WritingMove.ToAnchor`
     * with a key held): to the caret just before the step, its [anchor], and on past that item's start, in dp, only as far as
     * the growing head ([headX]) needs ([StaffGeometry.followScroll]).
     */
    fun heldTarget(step: Int, rowWidth: Float): Pair<Int, Float> {
        val anchor = anchor(step)
        return anchor to StaffGeometry.followScroll(cells[anchor].x, headX(step), rowWidth, 1f)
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

        /**
         * How far the row reaches over the flute's names and under the piano's, and the caret and the lit rectangle under the
         * piano's names ([litSpan]); the yellow column reached as far over and under until 2026-12-15.
         */
        const val COLUMN_AIR = 6f

        /**
         * The least box that holds the block with the row's air over and under it: 218. The writing card on its side keeps its
         * inside no less (since stage 5 of the redesign, `WritingScreen`), as upright's 257 is more.
         */
        const val LEAST_BOX = BLOCK + 2 * COLUMN_AIR

        private const val PER_TICK = StaffGeometry.BEAT_WIDTH / PianoTime.PER_QUARTER

        /**
         * Where the block's top stands in a box [box] tall: centred in all of it, as the instrument tabs stand over the box
         * (upright since 2026-12-10, on its side since stage 5 of the redesign; on its side the 🪈 | 🎹 toggle stood in the box
         * until then, and the block was centred under its shadow).
         */
        fun blockTop(box: Float): Float = (box - BLOCK) / 2

        /** The staves that hold [page] between the two rows of pills: as Play's card spaces them, in the drawing's rooms. */
        fun lines(page: PianoPage): PianoGeometry.Lines = PianoGeometry.fit(page, STAVES, TOP_ROOM, MIDDLE_ROOM, BOTTOM_ROOM)

        /**
         * Where the caret and the lit rectangle stand up and down (since 2026-12-15, spec "The stage", the user's height 1), in
         * dp from the stage's top in a box [box] tall with the staves at [lines]: from 1.5 line gaps over the upper staff's top
         * line, or [StaffGeometry.LIT_AIR] over the lit step's [highestHead] where that is higher (the flute's `litTop`), never
         * over the flute's names' pills' foot, which are never lit (the keys' F5 to B5 would reach 1 to 5.3 dp over it); to
         * [COLUMN_AIR] under the piano's pills. The rectangle and
         * the caret share it, so while a key is held both have the held step's top.
         */
        fun litSpan(box: Float, lines: PianoGeometry.Lines, highestHead: Float?): ClosedFloatingPointRange<Float> {
            val top = blockTop(box)
            val staves = top + FLUTE_PILL
            val over = staves + lines.upper - PianoGeometry.LIT_ROOM * lines.gap
            val from = if (highestHead == null) over else minOf(over, highestHead - StaffGeometry.LIT_AIR)
            return maxOf(staves, from)..(top + BLOCK + COLUMN_AIR)
        }

        /**
         * The highest head of [page]'s chords that start at [at], of both hands (a note struck there, or one tied in at a bar line
         * there; not one held on from before), in dp from the stage's top in a box [box] tall with the staves at [lines]; null
         * with none there (a silence).
         */
        fun highestHead(page: PianoPage, lines: PianoGeometry.Lines, box: Float, at: PianoTime): Float? {
            val staves = blockTop(box) + FLUTE_PILL
            return PianoGeometry.headsAt(page.chords.filter { it.start == at }, staves + lines.upper, staves + lines.lower, lines.gap)?.start
        }

        /** What two rooms may differ by and be one, in dp. */
        private const val SAME = 0.01f

        /**
         * [score]'s row, each room as wide as its names need ([nameNeed], in dp, at their floor, the stage's measure; since
         * 2026-12-17, four more languages: B, a step widens for its name). A piano step is as wide as its names need, never
         * narrower than it is ([StaffGeometry.BEAT_WIDTH] a quarter, never under a beat); a flute item short of its need widens
         * the piano step it sounds in the most (by as much as its share of the step lacks, so the flute and the piano at one time
         * stay together; the one it starts in until the final review of 2026-12-18) or, struck past the piano's end, its own. Only a flute item a beat wide or more as it stands asks: a narrower
         * one keeps its room and its name is left out, in every language, as in English before. With no needs, the row as it
         * stands.
         */
        fun of(score: Score, nameNeed: (NameAt) -> Float = { 0f }): PianoWritingGeometry {
            val plain = Builder(score).build()
            val steps = score.piano.steps
            val pianoNeeds = FloatArray(steps.size) { nameNeed(NameAt.Piano(it)) }
            val fluteNeeds = FloatArray(plain.flute.size) { i ->
                if (plain.flute[i].width >= StaffGeometry.BEAT_WIDTH - SAME) nameNeed(NameAt.Flute(i)) else 0f
            }
            if (pianoNeeds.none { it > 0f } && fluteNeeds.none { it > 0f }) return plain
            val rooms = FloatArray(steps.size) { maxOf(stepRoom(steps[it]), pianoNeeds[it]) }
            val named = Builder(score, rooms, emptyMap(), pianoNeeds, fluteNeeds).build()
            // An item's room grows by its share of what the step it widens gains, and no room ever shrinks, so one round
            // gives every item its need.
            val widened = rooms.copyOf()
            val tail = HashMap<Int, Float>()
            val pianoEnd = score.piano.end.ticks
            for (i in fluteNeeds.indices) {
                val lack = fluteNeeds[i] - named.flute[i].width
                if (lack <= SAME) continue
                val start = named.fluteEnds[i]
                if (start >= pianoEnd) {
                    tail[start] = lack
                    continue
                }
                // The piano step it sounds in the most, the one that grows least for it (the final review, 2026-12-18: a quarter
                // struck in a whole note's last sixteenth stretched that whole note sixteen times its lack).
                val end = named.fluteEnds[i + 1]
                var s = -1
                var share = 0f
                for ((k, step) in steps.withIndex()) {
                    val sounds = minOf(end, step.end.ticks) - maxOf(start, step.start.ticks)
                    if (sounds <= 0) continue
                    val own = sounds.toFloat() / (step.end - step.start).ticks
                    if (own > share + SAME) {
                        s = k
                        share = own
                    }
                }
                if (s < 0) continue
                widened[s] = maxOf(widened[s], rooms[s] + lack / share)
            }
            if (tail.isEmpty() && widened.contentEquals(rooms)) return named
            return Builder(score, widened, tail, pianoNeeds, fluteNeeds).build()
        }

        /** The room a piano step has as it stands: a flute step's of its length, never under a beat's. */
        private fun stepRoom(step: PianoStep): Float = maxOf(StaffGeometry.BEAT_WIDTH, (step.end - step.start).ticks * PER_TICK)

        /** This room with its names' room at least [need]. */
        private fun StepRoom.named(need: Float): StepRoom = if (need > nameWidth) copy(nameWidth = need) else this
    }

    /**
     * Lays [score]'s row out: each piano step in its [widths] (or as it stands), the flute's time past the piano at a beat a
     * quarter, but an item in [tail] (by its start) that much wider, and each piano step's names' room at least its [pianoNeeds].
     */
    private class Builder(
        private val score: Score,
        private val widths: FloatArray? = null,
        private val tail: Map<Int, Float> = emptyMap(),
        private val pianoNeeds: FloatArray? = null,
        private val fluteNeeds: FloatArray = FloatArray(0),
    ) {
        private val bar = PianoTime.of(score.time.bar).ticks
        private val firstBar = bar - PianoTime.of(score.startAt).ticks
        private val steps = score.piano.steps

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

        /** A bar line's room at [t], once, where one falls: inside [step], the step's. */
        private fun slot(t: Int, step: Int? = null) {
            if (!isBar(t) || slotAt == t) return
            cells += RowCell(x, StaffGeometry.BAR_SLOT, step, first = false, slot = true)
            bars += x + StaffGeometry.BAR_SLOT / 2
            x += StaffGeometry.BAR_SLOT
            slotAt = t
        }

        /**
         * The flute's time [from] to [to] past the piano, inside a bar: one piece, a beat a quarter, but an item in [tail] that
         * much wider at its start (cut at the flute's items there, so the others keep their room).
         */
        private fun placeTail(from: Int, to: Int, ends: List<Int>) {
            if (tail.keys.none { it in from until to }) {
                place(from, to, (to - from) * PER_TICK)
                return
            }
            slot(from)
            val start = x
            val cuts = listOf(from) + ends.filter { it > from && it < to } + to
            for ((a, b) in cuts.zipWithNext()) {
                val room = (b - a) * PER_TICK + (tail[a] ?: 0f)
                froms += a
                tos += b
                lefts += x
                rooms += room
                x += room
            }
            cells += RowCell(start, x - start)
        }

        /** [from] to [to] laid out in [room] (and the bar lines that fall in it), in a piece a bar. */
        private fun place(from: Int, to: Int, room: Float, step: Int? = null): StepRoom {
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
                cells += RowCell(x, piece, step, first = at == from)
                x += piece
                if (cut < to) slot(cut, step)
                at = cut
            }
            return StepRoom(start, x - start)
        }

        fun build(): PianoWritingGeometry {
            val lastPieces = IntArray(steps.size)
            val stepRooms = steps.mapIndexed { i, step ->
                place(step.start.ticks, step.end.ticks, widths?.get(i) ?: stepRoom(step), step = i).also {
                    lastPieces[i] = cells.indexOfLast { cell -> !cell.slot }
                }.named(pianoNeeds?.get(i) ?: 0f)
            }
            val end = score.piano.end.ticks
            val pianoEnd = x
            // The caret at the end: past a bar line there (its room comes next, before the flute's time or as the row's end).
            val endCaret = if (steps.isNotEmpty() && isBar(end)) {
                pianoEnd + StaffGeometry.BAR_SLOT + StaffGeometry.CARET_END_X_AFTER_BAR
            } else {
                pianoEnd + StaffGeometry.CARET_END_X
            }
            val line = score.line.items
            val ends = line.runningFold(0) { sum, item -> sum + PianoTime.of(item.duration).ticks }
            var at = end
            while (at < ends.last()) {
                val cut = minOf(ends.last(), nextBar(at))
                placeTail(at, cut, ends)
                at = cut
            }
            slot(maxOf(at, ends.last()))
            val placed = x
            // Nothing written in either part: a beat's room, so the caret has a row to stand on (the empty piano's caret).
            if (cells.isEmpty()) {
                cells += RowCell(0f, StaffGeometry.BEAT_WIDTH)
                x = StaffGeometry.BEAT_WIDTH
            }
            return PianoWritingGeometry(
                stepRooms, bars, x, cells, ends.toIntArray(),
                froms.toIntArray(), tos.toIntArray(), lefts.toFloatArray(), rooms.toFloatArray(), placed,
                lastPieces, endCaret, fluteNeeds,
            )
        }
    }
}
