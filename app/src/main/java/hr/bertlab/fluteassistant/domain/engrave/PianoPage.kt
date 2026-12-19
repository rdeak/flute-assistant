// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.engrave

import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.PianoBars
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.click
import java.util.TreeSet

/**
 * The notes of one hand at [start] that its staff draws: one stem, a head each, lowest first. A note held over a bar line
 * is drawn as a book prints it (since the final review of 2026-12-09): a head in each bar it sounds in, each [notes] entry
 * then the piece of it in that bar (its start and length there), the keys of those tied in from the bar before in [tiedIn].
 */
data class PianoChord(val start: PianoTime, val hand: Hand, val notes: List<PianoNote>, val tiedIn: Set<Int> = emptySet())

/**
 * A rest on [hand]'s staff at [at]: a whole bar's ([wholeBar], drawn in the bar's middle whatever the bar's length, as a
 * book does) or the [value] of a silence of both hands.
 */
data class PianoRest(val at: PianoTime, val hand: Hand, val value: NoteValue, val wholeBar: Boolean)

/**
 * What Play's piano card draws of a score's piano (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`, "What fits"):
 * the flute's line alone sets the spacing, so a piano moment stands under the flute's place for it, and of the piano only
 * what the room there holds is drawn. For each hand:
 * 1. its moments are taken strongest first: a bar's start, then the beats ([Engraver.beatStarts]), then the half beats in
 *    x/4 and 2/2 (the clicks in x/8), then the rest from the left; a moment is drawn if it stands at least [MIN_APART]
 *    from every one already drawn, else left out;
 * 2. of more than three notes at one moment, the lowest and the highest are drawn;
 * 3. a note more than three ledger lines off its staff is not drawn ([place] outside [LOWEST_PLACE] to [HIGHEST_PLACE]),
 *    and is left out before the four are counted; a moment with nothing left takes no place.
 * A note held over a bar line is a head in each bar it sounds in, tied in from the bar before, each piece the length it
 * has in its bar; the pieces after the first stand at bars' starts. In rule 1 a moment of tied heads only comes after
 * every other, so a held note never pushes a struck one out; a head tied in from a head not drawn is drawn as struck. A hand silent for a bar has a whole-bar rest; a silence of both hands shorter than that has its rests, as the app
 * writes rests ([Engraver.rests]), in each hand that has no whole-bar rest there; a rest is a moment of its hand's.
 */
class PianoPage private constructor(val chords: List<PianoChord>, val rests: List<PianoRest>) {

    /** Where in [chords] those that start at [at] stand, of both hands: found by their order, by start. */
    fun chordsAt(at: PianoTime): IntRange {
        val from = chords.firstFrom(at) { it.start }
        var to = from
        while (to < chords.size && chords[to].start == at) to++
        return from until to
    }

    /** Where in [rests] those that stand at [from] or later and before [to] are: found by their order, by place. */
    fun restsIn(from: PianoTime, to: PianoTime): IntRange = rests.firstFrom(from) { it.at } until rests.firstFrom(to) { it.at }

    /** The first of these, in the order of their times ([timeOf]), at [time] or later: the search never finds, so it ends there. */
    private inline fun <T> List<T>.firstFrom(time: PianoTime, crossinline timeOf: (T) -> PianoTime): Int =
        -binarySearch { if (timeOf(it) < time) -1 else 1 } - 1

    companion object {
        /** How far apart two drawn moments of one hand stand at least, in dp as drawn on the screen. */
        const val MIN_APART = 12f

        /** The lowest and the highest place drawn, off a staff's bottom line: three ledger lines under it and over it. */
        const val LOWEST_PLACE = -7
        const val HIGHEST_PLACE = 15

        /** The upper staff's bottom line is E4's place, the lower staff's G2's (a pitch's place: c¹ = 0). */
        private const val UPPER_BOTTOM = 2
        private const val LOWER_BOTTOM = -10

        /** Where [note] stands on its hand's staff: places (lines and spaces) off the staff's bottom line. */
        fun place(note: PianoNote): Int = note.pitch.place - if (note.hand == Hand.UPPER) UPPER_BOTTOM else LOWER_BOTTOM

        /**
         * [score]'s piano as drawn, a moment standing at [xOf] (dp as drawn on the screen) and two of one hand at least
         * [minApart] apart (rule 1): the piano's writing stage, whose spacing is the piano's own, asks for 0, so rule 1
         * leaves nothing out and rules 2 and 3 still hold.
         */
        fun of(score: Score, xOf: (PianoTime) -> Float, minApart: Float = MIN_APART): PianoPage {
            val piano = score.piano
            val bars = Bars(score)
            val rests = restsOf(score, bars)
            val chords = mutableListOf<PianoChord>()
            val kept = mutableListOf<PianoRest>()
            for (hand in Hand.entries) {
                // Each note cut at the bar lines it is held over: each piece after its first is tied in, from where the
                // piece before it starts.
                val pieces = mutableListOf<PianoNote>()
                val tiedFrom = HashMap<PianoNote, PianoTime>()
                for (note in piano.notes) {
                    if (note.hand != hand) continue
                    var before: PianoTime? = null
                    bars.each(note.start, note.end) { i ->
                        val (start, end) = bars.spans[i]
                        val from = maxOf(note.start, start)
                        val piece = note.copy(start = from, length = minOf(note.end, end) - from)
                        pieces += piece
                        before?.let { tiedFrom[piece] = it }
                        before = from
                    }
                    if (before == null) pieces += note // a note past the piano's bars (none is): whole, as struck
                }
                val struck = pieces.groupBy { it.start }.mapNotNull { (start, notes) ->
                    drawn(notes)?.let { shown -> PianoChord(start, hand, shown, shown.filter { it in tiedFrom }.map { it.pitch.midi }.toSet()) }
                }
                val short = rests.filter { it.hand == hand && !it.wholeBar }
                // Every moment of the hand, a chord or a rest, strongest first, then from the left; a moment of tied heads
                // only after every other, so a held note never pushes a struck one out.
                fun strength(at: PianoTime, what: Any) =
                    if (what is PianoChord && what.tiedIn.size == what.notes.size) TIED_ONLY else bars.strength(at)
                val moments = (struck.map { it.start to it as Any } + short.map { it.at to it as Any })
                    .sortedWith(compareBy({ strength(it.first, it.second) }, { it.first.ticks }))
                val drawnAt = TreeSet<Float>()
                val handChords = mutableListOf<PianoChord>()
                for ((at, what) in moments) {
                    val x = xOf(at)
                    val below = drawnAt.floor(x)
                    val above = drawnAt.ceiling(x)
                    if (below != null && x - below < minApart - EPSILON) continue
                    if (above != null && above - x < minApart - EPSILON) continue
                    drawnAt += x
                    if (what is PianoChord) handChords += what else kept += what as PianoRest
                }
                // A head tied in from a head not drawn (rule 1 or 2 left it out) is drawn as struck: its sign, lit with its
                // chord, as a tie from nothing would read as another note.
                val drawnAtStart = handChords.associateBy { it.start }
                for (chord in handChords) {
                    chords += if (chord.tiedIn.isEmpty()) chord else chord.copy(
                        tiedIn = chord.notes.filter { note ->
                            val from = tiedFrom[note] ?: return@filter false
                            drawnAtStart[from]?.notes?.any { it.pitch.midi == note.pitch.midi } == true
                        }.map { it.pitch.midi }.toSet(),
                    )
                }
                kept += rests.filter { it.hand == hand && it.wholeBar }
            }
            return PianoPage(
                chords.sortedWith(compareBy({ it.start.ticks }, { it.hand })),
                kept.sortedWith(compareBy({ it.at.ticks }, { it.hand })),
            )
        }

        /** Rule 1's place for a moment of tied heads only: after a bar's start, a beat, a half beat and every other moment. */
        private const val TIED_ONLY = 4

        /** A dp's rounding: two moments 12 dp apart on the screen stay so, whatever the float sums made of them. */
        private const val EPSILON = 0.001f

        /** Of [notes] struck together in one hand, what is drawn (rules 3, then 2): null for nothing. */
        private fun drawn(notes: List<PianoNote>): List<PianoNote>? {
            val shown = notes.filter { place(it) in LOWEST_PLACE..HIGHEST_PLACE }.sortedBy { it.pitch.midi }
            return when {
                shown.isEmpty() -> null
                shown.size > 3 -> listOf(shown.first(), shown.last())
                else -> shown
            }
        }

        /**
         * The rests of [score]'s piano: whole-bar rests per hand, then the both hands' shorter silences. One sweep: each
         * note marks the bars it sounds in and each silence visits only its own bars (Play's start was a scan of every note
         * and silence for each bar, the final review of 2026-12-09).
         */
        private fun restsOf(score: Score, bars: Bars): List<PianoRest> {
            val piano = score.piano
            val spans = bars.spans
            val rests = mutableListOf<PianoRest>()
            if (spans.isEmpty()) return rests
            val sounds = Hand.entries.associateWith { BooleanArray(spans.size) }
            for (note in piano.notes) bars.each(note.start, note.end) { sounds.getValue(note.hand)[it] = true }
            val open = spans.indices.map { i -> Hand.entries.filter { sounds.getValue(it)[i] } }
            for ((i, span) in spans.withIndex()) {
                for (hand in Hand.entries) if (hand !in open[i]) rests += PianoRest(span.first, hand, NoteValue.WHOLE, wholeBar = true)
            }
            for (silence in piano.steps) {
                if (silence.notes.isNotEmpty()) continue
                bars.each(silence.start, silence.end) { i ->
                    val (start, end) = spans[i]
                    if (open[i].isEmpty()) return@each
                    // On the sixteenths: a silence's start rounded up to one and its end down, within this bar.
                    val from = roundUp(maxOf(silence.start, start).ticks)
                    val to = roundDown(minOf(silence.end, end).ticks)
                    if (to <= from) return@each
                    var at = from
                    val into = Duration((from - start.ticks) / SIXTEENTH + bars.offsetOf(start))
                    for (value in Engraver.rests(into, Duration((to - from) / SIXTEENTH), score.time)) {
                        open[i].forEach { rests += PianoRest(PianoTime(at), it, value, wholeBar = false) }
                        at += PianoTime.of(value.duration).ticks
                    }
                }
            }
            return rests.sortedWith(compareBy({ it.at.ticks }, { it.hand }))
        }

        private const val SIXTEENTH = PianoTime.PER_SIXTEENTH

        private fun roundUp(ticks: Int) = (ticks + SIXTEENTH - 1).floorDiv(SIXTEENTH) * SIXTEENTH

        private fun roundDown(ticks: Int) = ticks.floorDiv(SIXTEENTH) * SIXTEENTH
    }

    /**
     * The piano's bars in [score]: the first ends where the pickup does (a whole bar with none), each after it a bar of the
     * score's time, the last where the piano ends.
     */
    private class Bars(score: Score) {
        private val grid = PianoBars(score)
        private val beats = Engraver.beatStarts(score.time).map { PianoTime.of(it).ticks }.toSet()
        private val half = PianoTime.of(score.time.click).ticks / if (score.time.noteValue < 8) 2 else 1

        /** Each bar's start and end, to the piano's end. */
        val spans: List<Pair<PianoTime, PianoTime>> = buildList {
            val end = score.piano.end.ticks
            var start = 0
            while (start < end) {
                val next = minOf(end, grid.lineAfter(start))
                add(PianoTime(start) to PianoTime(next))
                start = next
            }
        }

        private val starts = IntArray(spans.size) { spans[it].first.ticks }

        /** Calls [visit] with the index of each bar that [from] to [to] overlaps, in order, as a note or a silence sounds in it. */
        fun each(from: PianoTime, to: PianoTime, visit: (Int) -> Unit) {
            // From the bar [from] falls in: the last whose start is not after it (the first, for a time before them all).
            var i = starts.binarySearch(from.ticks).let { if (it >= 0) it else -it - 2 }.coerceAtLeast(0)
            while (i < spans.size && spans[i].first < to) {
                if (from < spans[i].second && to > spans[i].first) visit(i)
                i++
            }
        }

        /** How far into its bar [start], a bar's start, stands, in sixteenths: the pickup's bar starts in from its bar's start. */
        fun offsetOf(start: PianoTime): Int = if (start.ticks == 0) grid.startAt / SIXTEENTH else 0

        /** How strong [at] is: 0 a bar's start, 1 a beat's, 2 a half beat's (a click's in x/8), 3 none of them. */
        fun strength(at: PianoTime): Int {
            val into = grid.into(at.ticks)
            return when {
                into == 0 -> 0
                into in beats -> 1
                into % half == 0 -> 2
                else -> 3
            }
        }
    }
}
