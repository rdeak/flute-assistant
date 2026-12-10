// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Line
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.sum
import kotlin.math.roundToLong

/**
 * One moment of Play, [atMs] after the tune's first step: the flute's step [index] and where in it the animal stands
 * ([at]; it moves only at a step's start and at a click), whether a click falls ([click]: the animal hops), the piano's
 * step that begins ([pianoStep], an index into `PianoPart.steps`; null: none begins), and what the sound is asked
 * ([asks]: what ends first, then what starts).
 */
data class PlayMoment(val atMs: Long, val index: Int, val at: Duration, val click: Boolean, val pianoStep: Int?, val asks: List<PlayAsk>)

/**
 * Play's one timetable for the flute and the piano (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`,
 * "Hearing it"): every [moments] at its own time from the first step, and how long the whole lasts ([lengthMs]). The
 * flute's times are [Playback.steps]' to the ms, the running sum of its rounded steps; a piano time is the start of the
 * flute step it falls in plus its own distance into it, so the two never drift apart.
 */
class Performance(val moments: List<PlayMoment>, val lengthMs: Long) {

    companion object {
        /**
         * [items] (a line in order) and [piano] at [pulse], the line [startAt] into its first bar. Everything at one ms is
         * one moment. A piano key struck while the other hand holds it is struck again and let go with the later of the
         * two; a key struck twice in one moment once. Since 2026-12-09 the marks play (spec
         * `2026-12-09-flute-marks-and-dynamics-design.md`, "Play"): a flute note asks its level ([Levels]; 1 in a tune with
         * none), and a fermata's hold ([Holds]) comes after its step, so everything later in both parts comes that much
         * later and a piano key sounding at its end is held with it.
         */
        fun of(items: List<LineItem>, piano: PianoPart, pulse: Pulse, startAt: Duration): Performance {
            val built = sortedMapOf<Long, Moment>()
            val levels = Levels.of(items)
            val swells = if (levels == null) emptyMap() else Levels.swells(items)
            // The flute's steps: where each starts, in ms and in the piano's time.
            val starts = mutableListOf<Long>()
            val ticks = mutableListOf<PianoTime>()
            val indices = mutableListOf<Int>()
            var t = 0L
            var tick = PianoTime.ZERO
            for (step in Playback.steps(items, pulse, startAt, Holds.of(items, pulse.timeSignature))) {
                starts += t
                ticks += tick
                indices += step.index
                // A tenuto note's end can stand here, made under its own step: the moment is this step's.
                val start = built.getOrPut(t) { Moment(step.index, Duration.ZERO) }
                start.index = step.index
                start.at = Duration.ZERO
                start.click = step.clickAtStart
                val level = levels?.get(step.index) ?: 1f
                // A one-note hairpin swells for as long as the note sounds: to its own end, or the next step's start.
                val swell = swells[step.index]?.let { to ->
                    PlayAsk.Swell(to, step.inside.firstOrNull { it.at == null }?.atMs ?: (step.durationMs + step.holdMs))
                }
                when {
                    step.midi == null -> Unit
                    step.joined -> start.starts += PlayAsk.FluteGlide(step.midi, level, swell)
                    else -> start.starts += PlayAsk.FluteOn(step.midi, level, swell)
                }
                var at = Duration.ZERO
                for (inside in step.inside) {
                    if (inside.at != null) at = inside.at
                    val moment = built.getOrPut(t + inside.atMs) { Moment(step.index, at) }
                    if (inside.at == null) {
                        moment.ends += PlayAsk.FluteOff
                    } else {
                        moment.at = inside.at
                        moment.click = true
                    }
                }
                t += step.durationMs + step.holdMs
                tick += PianoTime.of(items[step.index].duration)
            }
            var lengthMs = t
            val lineTicks = tick

            /** When the piano's [time] sounds: in the flute step it falls in, on the flute's own sums where it can. */
            fun msOf(time: PianoTime): Long {
                if (time >= lineTicks) {
                    return t + ms(time - lineTicks, pulse)
                }
                var k = ticks.size - 1
                while (ticks[k] > time) k--
                return starts[k] + ms(time - ticks[k], pulse)
            }

            /** The moment at [ms], made in the flute's place at that time when there is none. */
            fun momentAt(ms: Long): Moment = built.getOrPut(ms) {
                val before = built.headMap(ms).let { if (it.isEmpty()) null else it[it.lastKey()] }
                Moment(before?.index ?: indices.firstOrNull() ?: 0, before?.at ?: Duration.ZERO)
            }

            // A key's sound runs from its first strike to the last end of the notes that overlap on it, in both hands.
            for ((midi, notes) in piano.notes.groupBy { it.pitch.midi }) {
                var end: PianoTime? = null
                for (note in notes.sortedBy { it.start }) {
                    val sounding = end
                    if (sounding != null && note.start >= sounding) {
                        momentAt(msOf(sounding)).ends += PlayAsk.PianoOff(midi)
                        end = null
                    }
                    val on = momentAt(msOf(note.start))
                    if (PlayAsk.PianoOn(midi) !in on.starts) on.starts += PlayAsk.PianoOn(midi)
                    end = maxOf(end ?: note.end, note.end)
                }
                end?.let { momentAt(msOf(it)).ends += PlayAsk.PianoOff(midi) }
            }
            for ((i, step) in piano.steps.withIndex()) momentAt(msOf(step.start)).pianoStep = i
            lengthMs = maxOf(lengthMs, built.keys.lastOrNull() ?: 0L)

            val moments = built.map { (ms, m) -> PlayMoment(ms, m.index, m.at, m.click, m.pianoStep, m.ends + m.starts) }
            return Performance(moments, lengthMs)
        }

        /**
         * [score] as Play plays it: when its piano goes on past the flute's line, a rest added to the line up to the
         * piano's end (a sixteenth's worth past it, when the piano ends between two); else [score] itself. A piano with
         * no note is none here, as on the screen (`FluteUiState.hasPiano`): a tune with no piano note plays as before.
         */
        fun scoreToPlay(score: Score): Score {
            if (score.piano.notes.isEmpty()) return score
            val items = score.line.items
            val flute = PianoTime.of(items.map { it.duration }.sum())
            if (score.piano.end <= flute) return score
            val missing = (score.piano.end - flute).ticks
            val sixteenths = (missing + PianoTime.of(Duration.SIXTEENTH).ticks - 1) / PianoTime.of(Duration.SIXTEENTH).ticks
            return Engraver.replace(score, Line.order(items + Silence(Duration.SIXTEENTH * sixteenths)).items)
        }

        /** How long [time] lasts at [pulse]: on a sixteenth as the flute's own clicks count it ([Pulse.ms]), else by the tick. */
        private fun ms(time: PianoTime, pulse: Pulse): Long {
            val sixteenth = PianoTime.of(Duration.SIXTEENTH).ticks
            if (time.ticks % sixteenth == 0) return pulse.ms(Duration.SIXTEENTH * (time.ticks / sixteenth)).roundToLong()
            return (pulse.quarterMs * time.ticks / PianoTime.PER_QUARTER).roundToLong()
        }
    }

    /** A moment as it is built: what ends and what starts are kept apart, so the ends come first. */
    private class Moment(var index: Int, var at: Duration) {
        var click = false
        var pianoStep: Int? = null
        val ends = mutableListOf<PlayAsk>()
        val starts = mutableListOf<PlayAsk>()
    }
}
