// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.click
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Marks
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

    /** How long a half beat lasts, an eighth note: the unit Your turn's rules count their slack in (`BeatRun.Rules`). */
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
 * [holdMs] (since 2026-12-09): a fermata's hold after [durationMs], which stays the written time; the note goes on
 * through it (its end comes after it, but a staccato's), and no click falls in it.
 */
data class PlayStep(
    val index: Int,
    val midi: Int?,
    val durationMs: Long,
    val clickAtStart: Boolean,
    val inside: List<Moment>,
    val joined: Boolean = false,
    val holdMs: Long = 0,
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

    /** The least a staccato note sounds, unless the note itself is shorter. */
    private const val STACCATO_LEAST_MS = 60L

    /**
     * When a note [durationMs] long with [marks], held [holdMs] more, ends (since 2026-12-09, spec "Play"): a staccato
     * note at half its length, never under [STACCATO_LEAST_MS], and silent through a hold; a tenuto note at its end, no
     * gap; staccato and tenuto together at three quarters; else as before, its gap before the end. A marked note never
     * sounds longer than the same note without a mark would, the hold aside.
     */
    private fun endMs(durationMs: Long, holdMs: Long, marks: Marks): Long {
        val plain = durationMs + holdMs - gapMs(durationMs + holdMs)
        val staccato = Articulation.STACCATO in marks.articulations
        val tenuto = Articulation.TENUTO in marks.articulations
        val ownEnd = durationMs - gapMs(durationMs)
        return when {
            staccato && tenuto -> minOf(ownEnd, maxOf(durationMs * 3 / 4, STACCATO_LEAST_MS))
            staccato -> minOf(ownEnd, maxOf(durationMs / 2, STACCATO_LEAST_MS))
            tenuto -> durationMs + holdMs
            else -> plain
        }
    }

    /**
     * [items] as Play plays them at [pulse], a [PlayStep] per note and silence; a breath takes no time and gives none. A
     * click falls every [Pulse.click] counted from the start of the bar the tune starts in, on the sixteenths: the tune
     * starts [startAt] into it (`Score.startAt`, since stage 2: a pickup's place; none, and the first click comes with the
     * first step). [items] are a line in order (`Line.order`): a tie is one sounding note, one step. A note ends by its
     * marks (since 2026-12-09): staccato, tenuto, and a staccato note slurred on to the next is let go and the next
     * struck. [holds] ([Holds.of]; none unless given, so Play alone takes them) put each held step's hold in its
     * [PlayStep.holdMs].
     */
    fun steps(items: List<LineItem>, pulse: Pulse, startAt: Duration = Duration.ZERO, holds: List<FermataHold> = emptyList()): List<PlayStep> {
        var startsAt = startAt // from the start of the tune's first bar to this step
        val held = holds.associate { it.index to it.length }
        return items.mapIndexedNotNull { index, item ->
            val sound = when (item) {
                is Sounding -> item
                is Silence -> null
                Breath -> return@mapIndexedNotNull null
            }
            val duration = durationMs(item.duration, pulse)
            val clicks = (0 until item.duration / Duration.SIXTEENTH).map { Duration.SIXTEENTH * it }
                .filter { (startsAt + it) % pulse.click == Duration.ZERO }
            // A note the next note is slurred to goes on into it: no end, no gap. A staccato note does not: it is let go.
            val goesOn = (items.getOrNull(index + 1) as? Sounding)?.slurred == true && !isStaccato(item)
            val holdMs = held[index]?.let { pulse.ms(it).roundToLong() } ?: 0L
            val inside = clicks.filter { it > Duration.ZERO }.map { PlayStep.Moment(pulse.ms(it).roundToLong(), it) } +
                listOfNotNull(if (sound != null && !goesOn) PlayStep.Moment(endMs(duration, holdMs, item.marks), null) else null)
            startsAt += item.duration
            PlayStep(
                index, sound?.midi, duration, clickAtStart = clicks.firstOrNull() == Duration.ZERO, inside.sortedBy { it.atMs },
                joined = sound?.slurred == true && !isStaccato(items.getOrNull(index - 1)),
                holdMs = holdMs,
            )
        }
    }

    private fun isStaccato(item: LineItem?): Boolean = item != null && Articulation.STACCATO in item.marks.articulations
}
