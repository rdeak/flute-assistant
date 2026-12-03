// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.notes.ScaleGame
import hr.bertlab.fluteassistant.domain.notes.ScaleRules
import hr.bertlab.fluteassistant.domain.notes.isOwnNote
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import kotlin.math.abs
import kotlin.math.ceil

/**
 * What the sweep of the scales game's stray window ([StrayWindowSweepTest]) measures, kept out of the test so the way it
 * counts is itself tested. Two sources of recorded flute stand behind the one number, `ScaleRules.strayMs`:
 *
 * - **A beat run** (Listen to me on the beat, [BeatSession]) played to the end by a [ScaleGame] over the tune's notes
 *   ([run]), counting the game's misses against the marks the phone gave the steps: a miss on a step she played right is
 *   a false miss (a stray judged as a wrong note), one on a step the phone marked another note is a real wrong note
 *   caught. The tune is not a scale and she did not wait for the game, so two things are done to keep the count honest:
 *   a note written again (the same pitch twice in a row, which a scale never does) is one step, so a tongued repeat is
 *   the game's "the note before begun again" and costs nothing ([stepsOf]); and a game left behind the phone's own slot
 *   by two steps or more (she skipped a note, or the phone did not hear one, and the game still waits for it, so every
 *   later note would be a "miss" there) starts again from the slot, sharing the tracker ([run]), its first step left out
 *   as the warm-up it is, and a miss counts only while the step the game waits for is within one of the slot's.
 * - **A Hold round** ([others]): every onset of another note than the balloon's, with how long it held and how soon the
 *   balloon's note followed it; the attack strays are those it follows within [FOLLOW_MS] ([attackStrays]). They are what
 *   the window must outlast: a stray that holds [ScaleRules.strayMs] (a steady frame of its own at or after it) is a wrong
 *   note to the game.
 */
object StrayWindowSweep {

    /** How soon after a stray's onset the balloon's note must begin for the stray to be an attack's, not a wrong note. */
    const val FOLLOW_MS = 300.0

    /** How far after another note's onset [others] looks for the balloon's note: a note she corrected is not one she left. */
    const val LOOK_MS = 1000.0

    /** The steps' marks that say the right note was begun (the game judges neither its time, its length, nor its tuning within the semitone). */
    val RIGHT_NOTE = setOf(
        StepMark.FIRST_TRY, StepMark.EARLY, StepMark.LATE, StepMark.SHORT, StepMark.LONG, StepMark.HIGH, StepMark.LOW, StepMark.TONGUED,
    )

    /**
     * The steps the game waits for over a tune: its sounding notes in order, a pitch written again straight after itself
     * (rests and breaths between them or not) one step with the tune's items it covers ([items], the first is the step's
     * mark), and for each tune item the step it falls in ([stepOfItem]: a rest or a breath belongs to the step before it,
     * -1 before the first).
     */
    class Steps(val pitches: List<Pitch>, val items: List<List<Int>>, val stepOfItem: IntArray)

    fun stepsOf(tune: List<LineItem>): Steps {
        val pitches = mutableListOf<Pitch>()
        val items = mutableListOf<MutableList<Int>>()
        val stepOfItem = IntArray(tune.size)
        tune.forEachIndexed { index, item ->
            if (item is Sounding) {
                if (pitches.lastOrNull()?.midi == item.midi) items.last() += index else {
                    pitches += item.pitch
                    items += mutableListOf(index)
                }
            }
            stepOfItem[index] = pitches.lastIndex
        }
        return Steps(pitches, items, stepOfItem)
    }

    /**
     * What a [run] found of each step: whether the game waited for it ([reached]), whether its misses are left out because
     * it is a warm-up ([excluded]: the first step of the run and of each restart: nothing before the tonic is a miss), the
     * misses on it ([misses]), the misses left out because the game was not within a step of the slot ([unplaced], and
     * [unplacedAt] on which step the game waited for) and how often the game started again ([restarts]).
     */
    class Outcome(size: Int) {
        val reached = BooleanArray(size)
        val excluded = BooleanArray(size)
        val misses = IntArray(size)
        val unplacedAt = IntArray(size)
        var unplaced = 0
        var restarts = 0

        /** The notes the game credited, and those of them the phone did not hear (taken as played when she played the note after). */
        var credited = 0
        var unheard = 0

        /** Every miss the game made, placed or not, in order, for a reader to look at. */
        val log = mutableListOf<Miss>()
    }

    /** A miss on [frame] (from 1) on the game's [step] (a step of the tune): the note the tracker heard then, how long it had held, whether the slot [placed] it. */
    data class Miss(val frame: Int, val step: Int, val midi: Int?, val heldFrames: Int, val placed: Boolean)

    /**
     * [frames] heard by a [ScaleGame] over [steps] under [rules], its tracker under [trackerRules] from [floor]. [slots]
     * is the step the phone's own clock put each frame in (-1 for none). Stops when the game's last note is played.
     */
    fun run(frames: List<PitchFrame>, slots: IntArray, steps: Steps, floor: Float?, rules: ScaleRules, trackerRules: NoteOnsetTracker.Rules): Outcome {
        val out = Outcome(steps.pitches.size)
        val tracker = NoteOnsetTracker(trackerRules, floor)
        var offset = 0
        var game = ScaleGame(steps.pitches, rules, tracker)
        out.excluded[0] = true
        val heard = arrayOfNulls<Int>(frames.size)
        var seen = 0
        for ((i, frame) in frames.withIndex()) {
            val slot = slots[i]
            if (slot >= offset + game.state.index + 2) {
                offset = slot
                game = ScaleGame(steps.pitches.drop(slot), rules, tracker)
                out.excluded[slot] = true
                out.restarts++
                seen = 0
            }
            val before = game.state
            if (before.roundOver) break
            out.reached[offset + before.index] = true
            val after = game.onFrame(frame)
            heard[i] = tracker.sounding
            for (index in seen until after.played.size) {
                out.credited++
                if (after.played[index].heard == null) out.unheard++
            }
            seen = after.played.size
            if (!after.roundOver) out.reached[offset + after.index] = true
            if (after.missCount > before.missCount) {
                val step = offset + before.index
                val placed = slot >= 0 && abs(step - slot) <= 1
                if (placed) out.misses[step]++ else {
                    out.unplaced++
                    out.unplacedAt[step]++
                }
                out.log += Miss(i + 1, step, tracker.sounding, (i downTo 0).takeWhile { heard[it] == tracker.sounding }.size, placed)
            }
        }
        return out
    }

    /**
     * A count over steps of one kind: [steps] in all, [judged] of them the game waited for (not a warm-up), [withMiss] of
     * those it missed while the slot placed it, [misses] in all; [withUnplaced] of them it also (or only) missed with the
     * slot saying it was elsewhere, [unplacedMisses] in all: not counted in the first two, shown beside them.
     */
    class Count {
        var steps = 0
        var judged = 0
        var withMiss = 0
        var misses = 0
        var withUnplaced = 0
        var unplacedMisses = 0

        /** Steps with a miss in each hundred judged. */
        val per100: Double get() = if (judged == 0) 0.0 else 100.0 * withMiss / judged
    }

    /** What the runs of one setting found, by the phone's marks: the starred steps (`FIRST_TRY`), every [RIGHT_NOTE] step, the `OTHER` ones. */
    class Tally {
        val starred = Count()
        val right = Count()
        val other = Count()
        var unplaced = 0
        var restarts = 0
        var credited = 0
        var unheard = 0

        /** Adds one run's [outcome] over [steps], the steps marked as [marks] has them (by tune item). */
        fun add(steps: Steps, marks: Map<Int, StepMark>, outcome: Outcome) {
            unplaced += outcome.unplaced
            restarts += outcome.restarts
            credited += outcome.credited
            unheard += outcome.unheard
            for (step in steps.pitches.indices) {
                val mark = marks[steps.items[step].first()] ?: continue
                val counts = listOfNotNull(
                    starred.takeIf { mark == StepMark.FIRST_TRY }, right.takeIf { mark in RIGHT_NOTE }, other.takeIf { mark == StepMark.OTHER },
                )
                for (c in counts) {
                    c.steps++
                    if (!outcome.reached[step] || outcome.excluded[step]) continue
                    c.judged++
                    if (outcome.misses[step] > 0) c.withMiss++
                    c.misses += outcome.misses[step]
                    if (outcome.unplacedAt[step] > 0) c.withUnplaced++
                    c.unplacedMisses += outcome.unplacedAt[step]
                }
            }
        }
    }

    /**
     * An onset of another note than the balloon's: how long it held to a frame the game could judge it on ([lengthMs], null
     * when it had no steady frame at all), and how long until the balloon's note began ([untilOwnMs], null when it did not
     * within [LOOK_MS]).
     */
    data class Other(val lengthMs: Double?, val untilOwnMs: Double?) {
        /** Whether a window of [strayMs] judges it a wrong note: it held to a steady frame at least that long after its onset. */
        fun judgedAt(strayMs: Double): Boolean = lengthMs != null && lengthMs + 1e-6 >= strayMs
    }

    /**
     * The onsets of other notes in a Hold round: [frames] heard by a tracker under [trackerRules] from [floor], [balloon]
     * the note the balloon asked on each frame. One is an onset, in the flute's range, that is not the balloon's note (nor
     * the semitone above it locked within [highCents], which the game credits at once). The balloon's note follows it when a
     * frame sounds it, or an onset of it comes, within [LOOK_MS]. Its [Other.lengthMs] runs from its onset frame to the last
     * steady frame it sounded on before that (the game judges a stray on such a frame only), [Other.untilOwnMs] to the first
     * frame of the balloon's note.
     */
    fun others(frames: List<PitchFrame>, balloon: IntArray, trackerRules: NoteOnsetTracker.Rules, floor: Float?, highCents: Double): List<Other> {
        val tracker = NoteOnsetTracker(trackerRules, floor)
        val results = frames.map { tracker.onFrame(it) to tracker.sounding }
        val out = mutableListOf<Other>()
        for (i in frames.indices) {
            val onset = results[i].first.onset?.takeIf { it.midi in FluteRange.midiRange } ?: continue
            val wanted = balloon.getOrNull(i) ?: continue
            if (isOwnNote(onset.midi, results[i].first.lockHz, wanted, highCents)) continue
            val within = ceil(LOOK_MS / frames[i].hopMs - 1e-9).toInt().coerceAtMost(frames.size - 1 - i)
            val own = (i + 1..i + within).firstOrNull { k ->
                val (result, sounding) = results[k]
                sounding == wanted || result.onset?.let { isOwnNote(it.midi, result.lockHz, wanted, highCents) } == true
            }
            var last = if (results[i].first.decision == FrameDecision.SHOWN) i else null
            for (k in i + 1 until (own ?: frames.size)) {
                if (results[k].second != onset.midi) break
                if (results[k].first.decision == FrameDecision.SHOWN) last = k
            }
            val hop = frames[i].hopMs
            out += Other(lengthMs = last?.let { (it - i) * hop }, untilOwnMs = own?.let { (it - i) * hop })
        }
        return out
    }

    /** The attack strays among [others]: the balloon's note followed within [FOLLOW_MS]. */
    fun attackStrays(others: List<Other>): List<Other> = others.filter { it.untilOwnMs != null && it.untilOwnMs <= FOLLOW_MS }

    /** An onset in the low range a voice talks in: its [frame] (from 1), the note it was named, how long it sounded, its level. */
    data class LowOnset(val frame: Int, val midi: Int, val heldMs: Double, val level: Float)

    /**
     * The onsets named a note in [range] by a tracker under [trackerRules] from [floor], with how long each one sounded:
     * what a voice near middle C would look like to the game, in a session whose music never goes that low.
     */
    fun lowOnsets(frames: List<PitchFrame>, range: IntRange, trackerRules: NoteOnsetTracker.Rules, floor: Float?): List<LowOnset> {
        val tracker = NoteOnsetTracker(trackerRules, floor)
        val results = frames.map { tracker.onFrame(it).onset to tracker.sounding }
        return results.indices.mapNotNull { i ->
            val onset = results[i].first?.takeIf { it.midi in range } ?: return@mapNotNull null
            val held = (i until frames.size).takeWhile { results[it].second == onset.midi }.size
            LowOnset(i + 1, onset.midi, held * frames[i].hopMs, frames[i].level)
        }
    }

    /** The [p]th percentile (0 to 1) of [sorted] by the nearest rank; null for none. */
    fun percentile(sorted: List<Double>, p: Double): Double? =
        if (sorted.isEmpty()) null else sorted[(ceil(p * sorted.size).toInt() - 1).coerceIn(0, sorted.size - 1)]
}
