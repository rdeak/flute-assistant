// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.click
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import kotlin.math.roundToLong

/**
 * The metronome's pulse as the flute counts it: [bpm] clicks a minute, each click one beat of
 * [timeSignature] (a quarter note in x/4, an eighth in x/8, a half in x/2), so a bar of the
 * flute's tune lasts exactly as long as the metronome's bar, [TimeSignature.beatsPerBar] clicks.
 */
data class Pulse(val bpm: Int, val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR) {
    /** How long one click lasts. */
    val clickMs: Double get() = 60_000.0 / bpm

    /** How long a quarter note lasts, the beat `HoldLength` counts in: two clicks in 6/8, one in 4/4, half of one in 2/2. */
    val quarterMs: Double get() = clickMs * timeSignature.noteValue / 4

    /** How long a half beat lasts, an eighth note: the unit Your turn's rules count their slack in (`ListenRun.Rules`). */
    val halfBeatMs: Double get() = quarterMs / 2

    /** How long one click lasts as written time ([TimeSignature.click]): a quarter in x/4, an eighth in x/8, a half in x/2. */
    val click: Duration get() = timeSignature.click

    /** How long [duration] lasts, in ms: counted by the sixteenth, as the lengths always were. */
    fun ms(duration: Duration): Double = (duration / Duration.SIXTEENTH) * (quarterMs / Duration.PER_QUARTER)
}

/**
 * One step of the tune as Play plays it: the step at [index] sounds [midi] (null: a rest, silent)
 * for [durationMs]. The metronome's clicks that fall in it are timed from the step's own start,
 * so a hop always lands with the note it belongs to: [clickAtStart] says one falls on its start,
 * and [inside] lists, in order, the later ones and, for a note, its end a short gap
 * ([Playback.gapMs]) before the next step; a note the next note is joined to has no end, it goes on
 * into that note. [joined]: the step's note is slurred to the one before (since 2026-11-16), so it
 * starts with no gap before it and glides on with no new attack. A tie is one step (since 2026-11-26).
 */
data class PlayStep(
    val index: Int,
    val midi: Int?,
    val durationMs: Long,
    val clickAtStart: Boolean,
    val inside: List<Moment>,
    val joined: Boolean = false,
) {
    /** Something inside a step, [atMs] after its start: a click [at] into it, or (null) the note's end. */
    data class Moment(val atMs: Long, val at: Duration?)
}

/**
 * Play's timing (moved from `Tune` on 2026-11-26): the line played at the metronome's pulse, so the rhythm stays when the
 * tempo changes, with a short gap ([gapMs]) taken out of the end of each note so a repeated note is heard twice.
 */
object Playback {
    /** The silence after each note, never more than a quarter of it. */
    private const val GAP_MS = 80L

    /** How long a note or a silence [duration] long lasts at [pulse], a note's gap included, in ms. */
    fun durationMs(duration: Duration, pulse: Pulse): Long = pulse.ms(duration).roundToLong()

    /** The silence at the end of a note lasting [durationMs]. */
    fun gapMs(durationMs: Long): Long = minOf(GAP_MS, durationMs / 4)

    /**
     * [items] as Play plays them at [pulse], a [PlayStep] per note and silence; a breath takes no time and gives none. A
     * click falls every [Pulse.click] counted from the start of the bar the tune starts in, on the sixteenths: the tune
     * starts [startAt] into it (`Score.startAt`, since stage 2: a pickup's place; none, and the first click comes with the
     * first step). [items] are a line in order (`Line.order`): a tie is one sounding note, one step.
     */
    fun steps(items: List<LineItem>, pulse: Pulse, startAt: Duration = Duration.ZERO): List<PlayStep> {
        var startsAt = startAt // from the start of the tune's first bar to this step
        return items.mapIndexedNotNull { index, item ->
            val sound = when (item) {
                is Sounding -> item
                is Silence -> null
                Breath -> return@mapIndexedNotNull null
            }
            val duration = durationMs(item.duration, pulse)
            val clicks = (0 until item.duration / Duration.SIXTEENTH).map { Duration.SIXTEENTH * it }
                .filter { (startsAt + it) % pulse.click == Duration.ZERO }
            // A note the next note is slurred to goes on into it: no end, no gap.
            val goesOn = (items.getOrNull(index + 1) as? Sounding)?.slurred == true
            val inside = clicks.filter { it > Duration.ZERO }.map { PlayStep.Moment(pulse.ms(it).roundToLong(), it) } +
                listOfNotNull(if (sound != null && !goesOn) PlayStep.Moment(duration - gapMs(duration), null) else null)
            startsAt += item.duration
            PlayStep(
                index, sound?.midi, duration, clickAtStart = clicks.firstOrNull() == Duration.ZERO, inside.sortedBy { it.atMs },
                joined = sound?.slurred == true,
            )
        }
    }
}
