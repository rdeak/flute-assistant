// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.core.log.LogLine
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import java.io.File

/**
 * The log of a round of the notes tab kept by the debug build ([FileSessionRecorder]), read once for [HoldSession] and
 * [ScaleSession]: its [start] line's fields, its [rules] as they were written, the [frames] it heard (its end line; null
 * when it was cut short), where the microphone opened again in it ([reopened]), and every other line by its event
 * ([lines]: Hold's `session.balloon`, the scales game's `session.note`).
 */
class RoundLog(
    val start: Map<String, String>,
    val rules: Map<String, String>,
    val frames: Int?,
    val reopened: List<Reopened>,
    private val lines: List<Pair<String, Map<String, String>>>,
) {
    /** A field of the start line; null when the line has none or says `none`. */
    fun known(key: String): String? = start[key]?.takeUnless { it == "none" }

    /** The fields of every line of [event], in order. */
    fun linesOf(event: String): List<Map<String, String>> = lines.filter { it.first == event }.map { it.second }

    companion object {
        fun read(dir: File): RoundLog {
            var start = emptyMap<String, String>()
            var rules = emptyMap<String, String>()
            var frames: Int? = null
            val reopened = mutableListOf<Reopened>()
            val lines = mutableListOf<Pair<String, Map<String, String>>>()
            for (line in File(dir, FileSessionRecorder.LOG).readLines().filter { it.isNotBlank() }) {
                val (event, f) = LogLine.parse(line)
                when (event) {
                    "session.start" -> start = f
                    "session.rules" -> rules = f
                    "session.end" -> frames = f["frames"]?.toInt()
                    "session.reopened" -> reopened += Reopened(f.getValue("frame").toInt(), f["samples"]?.toLong())
                    else -> lines += event to f
                }
            }
            return RoundLog(start, rules, frames, reopened, lines)
        }
    }
}

/**
 * The rules a session's `session.rules` line recorded, each set on today's defaults (what is written down is what ran): the
 * [tracker]'s, the game's own ([game]: a run's, Hold's or the scales game's), and the names this build no longer has
 * ([older]: such a session ran a game the replay no longer is).
 */
class RecordedRules<R>(val tracker: NoteOnsetTracker.Rules, val game: R, val older: List<String>) {
    companion object {
        /** [rules] read over [defaults], the game's own being those named in [names] and set by [with]. */
        fun <R> read(rules: Map<String, String>, defaults: R, names: Set<String>, with: (R, String, Double) -> R): RecordedRules<R> {
            var tracker = NoteOnsetTracker.Rules()
            var game = defaults
            val older = mutableListOf<String>()
            for ((name, value) in rules) {
                when (name) {
                    in NoteOnsetTracker.Rules.NAMES -> tracker = tracker.with(name, value.toDouble())
                    in names -> game = with(game, name, value.toDouble())
                    else -> older += name
                }
            }
            return RecordedRules(tracker, game, older)
        }
    }
}
