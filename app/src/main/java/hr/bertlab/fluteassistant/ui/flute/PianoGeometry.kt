// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.PianoChord
import hr.bertlab.fluteassistant.domain.engrave.PianoPage
import hr.bertlab.fluteassistant.domain.engrave.StepPart
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Score

/**
 * The geometry of Play's piano card (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`, "Seeing it in Play";
 * drawn in `piano-matching-icons.html`): [CARD] tall, the grand staff's two five-line staves [LINE_GAP] between lines where
 * what is drawn leaves the room, never closer than [LEAST_GAP], and every piano moment under the flute's place for it
 * ([RowTimes.x]). Sizes are in dp as drawn; along the row, dp at rest, as the flute's own row counts them.
 */
internal object PianoGeometry {
    /** The card's height. */
    const val CARD = 150f

    /** The gap between two lines where the card has the room, and the least it is ever drawn at. */
    const val LINE_GAP = 10f
    const val LEAST_GAP = 7.5f

    /** The least room, in spaces, over the upper staff, between the two and under the lower: 150 dp at [LINE_GAP]. */
    const val MIN_TOP = 2.1f
    const val MIN_MIDDLE = 2.8f
    const val MIN_BOTTOM = 2.1f

    /** How many steps [fit] takes to the gap: enough for it to stand within a hundredth of a dp. */
    private const val FIT_STEPS = 8

    /** The air, in dp, between whatever is drawn and the card's edge, which its border takes. */
    const val EDGE = 6f

    /**
     * A tie into a head (a note held over a bar line, `PianoChord.tiedIn`), under the heads or over them when the stem goes
     * down: how far off its head's middle it starts, in spaces; how far its curve's middle bends on from there (half
     * [TIE_RISE]); how far into a head's width its ends begin; its line's width in dp.
     */
    const val TIE_OFF = 0.55f
    const val TIE_RISE = 0.9f
    const val TIE_IN = 0.45f
    const val TIE_WIDTH = 1.3f

    /** A stem, in spaces from its farthest head; half a head's height. */
    const val STEM = 3.5f
    const val HEAD_HALF = 0.5f

    /** A whole note's ticks: no stem from here. A half's: a hollow head from here. A quarter's: a flag under it. */
    const val WHOLE_TICKS = PianoTime.PER_QUARTER * 4
    const val HALF_TICKS = PianoTime.PER_QUARTER * 2
    const val QUARTER_TICKS = PianoTime.PER_QUARTER

    /** Where [note] stands on its hand's staff: places off the staff's bottom line (E4 on the upper, G2 on the lower). */
    fun place(note: PianoNote): Int = PianoPage.place(note)

    /** Whether [chord] has a stem: a note in it shorter than a whole. */
    fun hasStem(chord: PianoChord): Boolean = chord.notes.minOf { it.length.ticks } < WHOLE_TICKS

    /** Whether [chord]'s stem goes down, as a book's: when its notes stand as far or farther over the middle line as under it. */
    fun stemDown(chord: PianoChord): Boolean = chord.notes.maxOf { place(it) } + chord.notes.minOf { place(it) } >= 8

    /** Spaces from a staff's top line down to [place]. */
    fun down(place: Int): Float = (8 - place) / 2f

    /**
     * Where [chord]'s heads, stem and ties reach, in spaces from its staff's top line, downward: the top and the bottom. A
     * tie's arc goes under its head, or over it with the stem down, [TIE_REACH] from the head's middle.
     */
    fun reach(chord: PianoChord): Pair<Float, Float> {
        val high = down(chord.notes.maxOf { place(it) })
        val low = down(chord.notes.minOf { place(it) })
        val (top, bottom) = when {
            !hasStem(chord) -> (high - HEAD_HALF) to (low + HEAD_HALF)
            stemDown(chord) -> (high - HEAD_HALF) to (low + STEM)
            else -> (high - STEM) to (low + HEAD_HALF)
        }
        val tied = chord.notes.filter { it.pitch.midi in chord.tiedIn }.map { down(place(it)) }
        return when {
            tied.isEmpty() -> top to bottom
            stemDown(chord) -> minOf(top, tied.min() - TIE_REACH) to bottom
            else -> top to maxOf(bottom, tied.max() + TIE_REACH)
        }
    }

    /** How far a tie's arc reaches from its head's middle, in spaces: its bend's middle, and its line's half at the least gap. */
    private const val TIE_REACH = TIE_OFF + TIE_RISE / 2 + TIE_WIDTH / 2 / LEAST_GAP

    /** The grand staff as drawn: the [gap] between lines, and each staff's top line, in dp from the card's top. */
    data class Lines(val gap: Float, val upper: Float, val lower: Float)

    /**
     * How far, in spaces, what [page] draws reaches out of its staves: over the upper staff, under it, over the lower and
     * under it.
     */
    private fun reachOut(page: PianoPage): FloatArray {
        val out = FloatArray(4)
        for (chord in page.chords) {
            val (top, bottom) = reach(chord)
            val over = maxOf(0f, -top)
            val under = maxOf(0f, bottom - 4f)
            val at = if (chord.hand == Hand.UPPER) 0 else 2
            out[at] = maxOf(out[at], over)
            out[at + 1] = maxOf(out[at + 1], under)
        }
        return out
    }

    /** The piano's lines at their least: [LEAST_GAP] apart with only the least room over, between and under (112.5 dp). */
    const val LEAST_CARD = (MIN_TOP + 8f + MIN_MIDDLE + MIN_BOTTOM) * LEAST_GAP

    /**
     * [sidewaysHeight] of [score]'s piano, asked before its row is laid out (the first screen sets the page's scale by it):
     * what is drawn over, between and under the staves goes by the notes' places alone, so any spacing along the row gives it.
     */
    fun sidewaysHeight(score: Score): Float = sidewaysHeight(PianoPage.of(score, { it.ticks.toFloat() }))

    /**
     * How tall [page]'s lines are on a phone on its side (stage 5, ruling R1): what they need at [LEAST_GAP], what is drawn
     * over the upper staff and under the lower [EDGE] from the edges and the room between the staves kept, at least
     * [LEAST_CARD] and at most Play's [CARD], where the room between gives way as it does there.
     */
    fun sidewaysHeight(page: PianoPage): Float {
        val (upperOver, upperUnder, lowerOver, lowerUnder) = reachOut(page)
        val over = maxOf(MIN_TOP, upperOver + EDGE / LEAST_GAP)
        val under = maxOf(MIN_BOTTOM, lowerUnder + EDGE / LEAST_GAP)
        val inside = maxOf(MIN_MIDDLE, upperUnder + lowerOver)
        return ((8f + over + inside + under) * LEAST_GAP).coerceIn(LEAST_CARD, CARD)
    }

    /**
     * The lines that hold [page] in a room [height] tall (Play's card, [CARD], or the piano's writing stage between its two
     * rows of pills): [LINE_GAP] apart while the room has what reaches over, between and under the staves, [EDGE] from its
     * edges, and at least [top], [middle] and [bottom] spaces there; else closer, never under [LEAST_GAP]; there the room
     * between the staves gives way, so whatever is drawn over the upper staff and under the lower stays inside, with its air.
     */
    fun fit(
        page: PianoPage,
        height: Float = CARD,
        top: Float = MIN_TOP,
        middle: Float = MIN_MIDDLE,
        bottom: Float = MIN_BOTTOM,
    ): Lines {
        val (upperOver, upperUnder, lowerOver, lowerUnder) = reachOut(page)
        val inside = maxOf(middle, upperUnder + lowerOver)
        // The air to the edge is in dp, so in spaces it grows as the gap shrinks: the gap is found by steps, each smaller.
        var gap = LINE_GAP
        repeat(FIT_STEPS) {
            val spaces = 8f + maxOf(top, upperOver + EDGE / gap) + inside + maxOf(bottom, lowerUnder + EDGE / gap)
            gap = (height / spaces).coerceIn(LEAST_GAP, LINE_GAP)
        }
        val over = maxOf(top, upperOver + EDGE / gap)
        val under = maxOf(bottom, lowerUnder + EDGE / gap)
        val between = minOf(inside, height / gap - 8f - over - under)
        return Lines(gap, over * gap, (over + 4f + between) * gap)
    }

    /**
     * How far over the upper staff's top line and under the lower staff's bottom line the lit rectangle reaches, in spaces
     * (since 2026-12-15, Play's card and the piano's writing stage alike; spec `2026-12-15-piano-caret-design.md`), unless a
     * head is higher or lower ([StaffGeometry.LIT_AIR] from it).
     */
    const val LIT_ROOM = 1.5f

    /**
     * The highest and the lowest head of [chords], the chords of both hands that start at one time (a head tied in there too),
     * in the unit of [upper] and [lower] (each staff's top line) and [gap]: the range's start is the highest head's middle, its
     * end the lowest's. Null with no chord (a silence).
     */
    fun headsAt(chords: List<PianoChord>, upper: Float, lower: Float, gap: Float): ClosedFloatingPointRange<Float>? {
        if (chords.isEmpty()) return null
        var highest = Float.MAX_VALUE
        var lowest = -Float.MAX_VALUE
        for (chord in chords) {
            val top = if (chord.hand == Hand.UPPER) upper else lower
            highest = minOf(highest, top + down(chord.notes.maxOf { place(it) }) * gap)
            lowest = maxOf(lowest, top + down(chord.notes.minOf { place(it) }) * gap)
        }
        return highest..lowest
    }

    /**
     * Where Play's lit rectangle stands up and down (since 2026-12-15), in dp from the card's top: from [LIT_ROOM] spaces over
     * the upper staff's top line to [LIT_ROOM] under the lower staff's bottom line, or [air] over the highest head and under the
     * lowest ([heads], from [headsAt]) where those reach further, kept inside the card's [height] so its corners stay round.
     */
    fun litDown(lines: Lines, height: Float, heads: ClosedFloatingPointRange<Float>?, air: Float): ClosedFloatingPointRange<Float> {
        var top = lines.upper - LIT_ROOM * lines.gap
        var bottom = lines.lower + (4 + LIT_ROOM) * lines.gap
        if (heads != null) {
            top = minOf(top, heads.start - air)
            bottom = maxOf(bottom, heads.endInclusive + air)
        }
        return maxOf(0f, top)..minOf(height, bottom)
    }

    /**
     * Where Play's lit rectangle stands across the row (since 2026-12-15), all in one unit: the step's room ([roomLeft] to
     * [roomRight]) and never narrower than its [heads], the reach of their ink and of a black note's sign. A room narrower than
     * the heads gives way to them, centered on them; a room wide enough that still leaves some of them out is stretched to hold
     * them. With no heads (a silence) it is the room.
     */
    fun litAcross(roomLeft: Float, roomRight: Float, heads: ClosedFloatingPointRange<Float>?): ClosedFloatingPointRange<Float> = when {
        heads == null -> roomLeft..roomRight
        roomRight - roomLeft < heads.endInclusive - heads.start -> heads
        else -> minOf(roomLeft, heads.start)..maxOf(roomRight, heads.endInclusive)
    }

    /**
     * When the flute row's mark [index] of [marks] begins, as [PianoWritingGeometry.xOf] counts time for the line [tune]: a step's start, and for a
     * bar line or a sign the next step's (since 2026-12-10: the piano's writing row opens where the child left the flute's).
     */
    fun timeOf(tune: List<LineItem>, marks: List<LineMark>, index: Int): PianoTime {
        val step = marks.asSequence().drop(index).filterIsInstance<LineMark.Step>().firstOrNull()
        val items = step?.index ?: tune.size
        return PianoTime((0 until items).sumOf { PianoTime.of(tune[it].duration).ticks })
    }

    /**
     * The pieces of the flute's row for the line [tune], on [starts] (where the row lays its [marks],
     * `StaffGeometry.itemStarts`), laid out once, for [x] to find a time's place in, and for [roomStart] and [roomEnd] to find the
     * edges of the flute's room where a time falls (since 2026-12-15: the lit step's rectangle).
     */
    class RowTimes(tune: List<LineItem>, marks: List<LineMark>, starts: List<Float>) {
        private val begins = mutableListOf<Int>()
        private val ticks = mutableListOf<Int>()
        private val heads = mutableListOf<Float>()
        private val rooms = mutableListOf<Float>()
        private val lefts = mutableListOf<Float>()

        init {
            var at = 0
            var item = 0
            for ((i, mark) in marks.withIndex()) {
                if (mark !is LineMark.Step) continue
                while (item < mark.index) at += PianoTime.of(tune[item++].duration).ticks
                val layout = StaffGeometry.layout(mark)
                var piece = at
                for ((k, part) in mark.parts.filterIsInstance<StepPart.Length>().withIndex()) {
                    val length = PianoTime.of(part.length.duration).ticks
                    begins += piece
                    ticks += length
                    heads += starts[i] + layout.heads[k]
                    rooms += StaffGeometry.slotWidth(part.length)
                    // A step's first piece begins with the step's room, its sign's in it; one after a bar line inside the
                    // step, where its head's own room does.
                    lefts += if (k == 0) starts[i] else starts[i] + layout.heads[k] - StaffGeometry.HEAD_X
                    piece += length
                }
            }
        }

        /**
         * Where the piano's [time] stands along the flute's row, in dp at rest from the row's first mark: inside a piece of a
         * flute note or rest, its head and that share of the piece's room, so it passes over the bar lines as the row does;
         * past the line's end, its last piece's end; 0 on a row with nothing on it.
         */
        fun x(time: PianoTime): Float {
            if (begins.isEmpty()) return 0f
            val found = begins.binarySearch(time.ticks)
            val k = if (found >= 0) found else maxOf(0, -found - 2)
            val share = ((time.ticks - begins[k]).toFloat() / ticks[k]).coerceIn(0f, 1f)
            return heads[k] + share * rooms[k]
        }

        /**
         * Where the flute's room that begins at [time] stands: at a piece's begin, that piece's room left (a step's first piece,
         * the sign's room in it, so a bar line or a breath before it stays outside; one after a bar line inside the step, the
         * room after the line), else [x] less the head's own room, as the room of a piece's share has no other edge.
         */
        fun roomStart(time: PianoTime): Float {
            if (begins.isEmpty()) return 0f
            val found = begins.binarySearch(time.ticks)
            return if (found >= 0) lefts[found] else x(time) - StaffGeometry.HEAD_X
        }

        /**
         * Where the flute's room that ends at [time] ends: the piece's own room end, before any bar line, breath or sign room
         * that comes between it and the next piece, and a bar line inside a step stays inside a room that crosses it.
         */
        fun roomEnd(time: PianoTime): Float {
            if (begins.isEmpty()) return 0f
            val found = begins.binarySearch(time.ticks)
            val k = maxOf(0, if (found >= 0) found - 1 else -found - 2)
            val share = ((time.ticks - begins[k]).toFloat() / ticks[k]).coerceIn(0f, 1f)
            return heads[k] - StaffGeometry.HEAD_X + share * rooms[k]
        }
    }
}

/**
 * Of [size] places in rising order ([placeAt]), the first above [value] ([strictly]) or at least it; [size] when none is. The
 * one search the piano's drawing finds what is in view by.
 */
internal inline fun firstAbove(size: Int, value: Float, strictly: Boolean, placeAt: (Int) -> Float): Int {
    var low = 0
    var high = size
    while (low < high) {
        val middle = (low + high) ushr 1
        val place = placeAt(middle)
        if (if (strictly) place <= value else place < value) low = middle + 1 else high = middle
    }
    return low
}

/** The first of these places, in rising order, above [value] ([strictly]) or at least it. */
internal fun FloatArray.firstAbove(value: Float, strictly: Boolean): Int = firstAbove(size, value, strictly) { this[it] }

/** As the array's: the first of these places, in rising order, above [value] ([strictly]) or at least it. */
internal fun List<Float>.firstAbove(value: Float, strictly: Boolean): Int = firstAbove(size, value, strictly) { this[it] }
