// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.core.log.LogLine
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import java.io.File

/**
 * A Hold round kept by the debug build ([FileSessionRecorder], since 2026-11-28), read back: what drew its notes ([notes],
 * [stair], [seed], [previous]), the rules in force and the room's [floor] as the round began, its audio, the
 * balloons the phone saw end (its `session.balloon` lines), the [frames] it heard (its end line; null when it was
 * cut short: audio after them is not the round's) and where the microphone opened again in it ([reopened]).
 */
class HoldSession(
    val dir: File,
    val notes: Set<Int>,
    val stair: Int,
    val seed: Long,
    val previous: Int?,
    val floor: Float?,
    val rules: HoldRules,
    val trackerRules: NoteOnsetTracker.Rules,
    val audio: WavFile.Audio,
    val balloons: List<Balloon>,
    val frames: Int?,
    val reopened: List<Reopened> = emptyList(),
) {
    /** The microphone opened again after [frame] rows, its audio from sample [sample] on. */
    data class Reopened(val frame: Int, val sample: Long)

    /** A balloon's end: its note, the beats it asked, how it ended (`BalloonEnd.word`) and how long it was pushed, in ms. */
    data class Balloon(val midi: Int, val beats: Int, val end: String, val pushedMs: Double)

    companion object {
        /** Whether [dir] holds a Hold round: its name ends `-hold`. */
        fun isHold(dir: File): Boolean = dir.name.endsWith(FileSessionRecorder.HOLD_SUFFIX)

        fun load(dir: File): HoldSession {
            var start = emptyMap<String, String>()
            var rules = emptyMap<String, String>()
            val balloons = mutableListOf<Balloon>()
            var frames: Int? = null
            val reopened = mutableListOf<Reopened>()
            for (line in File(dir, FileSessionRecorder.LOG).readLines().filter { it.isNotBlank() }) {
                val (event, f) = LogLine.parse(line)
                when (event) {
                    "session.start" -> start = f
                    "session.rules" -> rules = f
                    "session.balloon" -> balloons += Balloon(
                        f.getValue("midi").toInt(), f.getValue("beats").toInt(), f.getValue("end"), f.getValue("pushedMs").toDouble(),
                    )
                    "session.end" -> frames = f["frames"]?.toInt()
                    "session.reopened" -> reopened += Reopened(f.getValue("frame").toInt(), f.getValue("samples").toLong())
                }
            }
            // The rules recorded, the tracker's and the round's, each set on today's defaults: what is written down is what ran.
            var tracker = NoteOnsetTracker.Rules()
            var hold = HoldRules()
            for ((name, value) in rules) {
                when (name) {
                    in NoteOnsetTracker.Rules.NAMES -> tracker = tracker.with(name, value.toDouble())
                    in HoldRules.NAMES -> hold = hold.with(name, value.toDouble())
                }
            }
            fun known(key: String) = start[key]?.takeUnless { it == "none" }
            return HoldSession(
                dir = dir,
                notes = start.getValue("notes").split(' ').map(String::toInt).toSet(),
                stair = start.getValue("stair").toInt(),
                seed = start.getValue("seed").toLong(),
                previous = known("previous")?.toInt(),
                floor = known("floor")?.toFloat(),
                rules = hold,
                trackerRules = tracker,
                audio = WavFile.read(File(dir, FileSessionRecorder.AUDIO)),
                balloons = balloons,
                frames = frames,
                reopened = reopened,
            )
        }
    }
}
