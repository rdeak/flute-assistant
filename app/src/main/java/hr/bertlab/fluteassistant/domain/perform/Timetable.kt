// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.flute.HeardAsOne
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import kotlin.math.roundToInt

/** One note or rest on the beat: from [start] to [end], in clicks from the first click of the tune's first bar. */
data class Timed(val index: Int, val item: LineItem, val start: Double, val end: Double)

/**
 * Where the animal stands: on the step at [index], [at] into it (where Play puts a click inside it). Before the tune
 * begins (since 2026-11-28) it stands on a stone of the lead-in, [stone] (the first is 0), and then [index] is the first
 * slot's and [at] nothing; null once it is on the tune.
 */
data class Place(val index: Int, val at: Duration, val stone: Int? = null)

/**
 * A line laid on the beat for Listen to me (since 2026-11-27, spec `2026-11-27-flute-listen-on-the-beat-design.md`), the
 * times Play plays it by. [slots]: its notes and rests in order (a breath has none; notes heard as one, [HeardAsOne], are
 * one slot at the first's index, as long as all of them). [countIn]: the clicks before the tune's first bar begins, one
 * bar's. [pulse]: the knob's. A tune with a pickup starts that far into its first bar, so after the count-in's bar the
 * clicks run on up to the pickup: all the clicks before the first slot are the [leadIn], a stone each on the staff.
 */
data class Timetable(val slots: List<Timed>, val countIn: Int, val pulse: Pulse) {

    /** Each slot's start and end as written time from the start of the tune's first bar: a click's place in it is exact, as in Play. */
    private val written: List<Pair<Duration, Duration>> = slots.map { pulse.click.scaledBy(it.start) to pulse.click.scaledBy(it.end) }

    /** Where the tune starts in its first bar: a pickup's place, nothing for a tune that starts on the bar. */
    val startAt: Duration get() = written.firstOrNull()?.first ?: Duration.ZERO

    /**
     * The clicks before the first slot begins (since 2026-11-28): the [countIn] and, with a pickup, the clicks up to it;
     * a click at the pickup's own start is the tune's. Counted in written time, as [placeAt] counts.
     */
    val leadIn: Int get() = countIn + startAt / pulse.click + if (startAt % pulse.click > Duration.ZERO) 1 else 0

    /**
     * How long after the lead-in's last click the first slot begins, in ms (since 2026-11-28, for Play's count-in, whose
     * first note is asked for that long after its last tick): a click's, or with a pickup off the beat what the pickup
     * leaves of one (an eighth before the bar begins half a click after the last click); a click's with no slot.
     */
    val leadGapMs: Double
        get() = slots.firstOrNull()?.let { msAt(it.start) - msAt((leadIn - 1 - countIn).toDouble()) } ?: pulse.clickMs

    /** When the place [clicks] into the tune's first bar is, in ms after the count-in's first click. */
    fun msAt(clicks: Double): Double = (countIn + clicks) * pulse.clickMs

    /** The slot whose time [clicks] falls in; null before the first and after the last. */
    fun slotAt(clicks: Double): Timed? = slots.firstOrNull { clicks >= it.start && clicks < it.end }

    /**
     * Where the animal stands on click [click] of a run (the count-in's first is 0): through the count-in and up to a
     * pickup, on that click's stone of the lead-in ([Place.stone]: a stone a click, [leadIn] of them, before the first
     * slot, which is a rest when the tune opens with one: Play walks it, so nothing hops back; until 2026-11-28 it hopped
     * on the spot at the first slot's head); then on the slot the click falls in, where Play puts that click in it (an
     * eighth in, in a note that began off the beat); null after the last slot.
     */
    fun placeAt(click: Int): Place? {
        val first = slots.firstOrNull() ?: return null
        val atClick = pulse.click * (click - countIn) // from the start of the tune's first bar
        if (atClick < startAt) return Place(first.index, Duration.ZERO, stone = click)
        val at = written.indexOfFirst { (start, end) -> atClick >= start && atClick < end }
        if (at < 0) return null
        return Place(slots[at].index, atClick - written[at].first)
    }

    companion object {
        /** [items], a line in order (`Line.order`), on the beat at [pulse], the tune starting [startAt] into its first bar. */
        fun of(items: List<LineItem>, pulse: Pulse, startAt: Duration = Duration.ZERO): Timetable {
            val click = pulse.click
            val slots = mutableListOf<Timed>()
            var at = startAt
            var index = 0
            while (index < items.size) {
                val item = items[index]
                if (item == Breath) {
                    index++
                    continue
                }
                val last = HeardAsOne.last(items, index)
                val length = (index..last).fold(Duration.ZERO) { sum, step -> sum + items[step].duration }
                slots += Timed(index, item, at.inClicks(click), (at + length).inClicks(click))
                at += length
                index = last + 1
            }
            return Timetable(slots, countIn = pulse.timeSignature.beatsPerBar, pulse = pulse)
        }

        /** This written time in clicks of [click] (a quarter in x/4). */
        private fun Duration.inClicks(click: Duration): Double = (this / Duration.SIXTEENTH).toDouble() / (click / Duration.SIXTEENTH)

        /** [clicks] of this click as written time, to the nearest sixteenth (clicks read back from [inClicks] are exact). */
        private fun Duration.scaledBy(clicks: Double): Duration = Duration.SIXTEENTH * (clicks * (this / Duration.SIXTEENTH)).roundToInt()
    }
}
