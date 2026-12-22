// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import java.io.File

/**
 * A Hold round kept by the debug build ([FileSessionRecorder], since 2026-11-28), read back: what drew its notes ([notes],
 * [seed], [previous]), the rules in force and the room's [floor] as the round began, its audio, the
 * balloons the phone saw end (its `session.balloon` lines), the [frames] it heard (its end line; null when it was
 * cut short: audio after them is not the round's) and where the microphone opened again in it ([reopened]).
 */
class HoldSession(
    val dir: File,
    val notes: Set<Int>,
    val seed: Long,
    val previous: Int?,
    val floor: Float?,
    val rules: HoldRules,
    val trackerRules: NoteOnsetTracker.Rules,
    val audio: WavFile.Audio,
    val balloons: List<Balloon>,
    val frames: Int?,
    val reopened: List<Reopened> = emptyList(),
    val older: List<String> = emptyList(),
) {
    /**
     * A balloon's end: its note, the beats it asked, how it ended (`BalloonEnd.word`) and how long it was pushed, in ms
     * (null in a round recorded before the final review of 2026-11-28).
     */
    data class Balloon(val midi: Int, val beats: Int, val end: String, val pushedMs: Double?)

    companion object {
        /** Whether [dir] holds a Hold round: its name ends `-hold`. */
        fun isHold(dir: File): Boolean = dir.name.endsWith(FileSessionRecorder.HOLD_SUFFIX)

        fun load(dir: File): HoldSession {
            val log = RoundLog.read(dir)
            // A rule this build no longer has (the climb's minBeats and maxBeats, before the child's first test) is named in [older].
            val rules = RecordedRules.read(log.rules, HoldRules(), HoldRules.NAMES, HoldRules::with)
            return HoldSession(
                dir = dir,
                notes = log.start.getValue("notes").split(' ').map(String::toInt).toSet(),
                seed = requireNotNull(log.known("seed")) { "${dir.name}: a Hold round is drawn from a seed, and it has none" }.toLong(),
                previous = log.known("previous")?.toInt(),
                floor = log.known("floor")?.toFloat(),
                rules = rules.game,
                trackerRules = rules.tracker,
                audio = WavFile.read(File(dir, FileSessionRecorder.AUDIO)),
                balloons = log.linesOf("session.balloon").map { f ->
                    Balloon(f.getValue("midi").toInt(), f.getValue("beats").toInt(), f.getValue("end"), f["pushedMs"]?.toDouble())
                },
                frames = log.frames,
                reopened = log.reopened,
                older = rules.older,
            )
        }
    }
}
