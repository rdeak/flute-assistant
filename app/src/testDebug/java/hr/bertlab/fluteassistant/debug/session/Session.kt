// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.core.log.LogLine
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import java.io.File
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch

/**
 * A "Your turn" session of the run that waited for each note (recorded until 2026-11-27) read back from its folder, as
 * far as [TickTargetTest] needs it: the [tune] it checked, the [audio] the engine analysed, the room [floor] it started
 * with and where the tune started in its bar ([startAt], a pickup's place). That run, its frame table and the replay of
 * it went in Task 12 of 2026-11-27; the folders stay in `sessions/` as sound. A beat run's folder is [BeatSession]'s.
 */
class Session(
    val dir: File,
    val tune: List<LineItem>,
    val audio: WavFile.Audio,
    val floor: Float?,
    /** Where the tune started in its bar (`session.pulse start=`, since stage 2: a pickup's place); none when the line has none. */
    val startAt: Duration = Duration.ZERO,
) {
    companion object {
        /** A rest's length as a header gives it: a count of sixteenths, or a hold's name in sessions before 2026-11-26. */
        private fun lengthOf(value: String): Duration = value.toIntOrNull()?.let(::Duration) ?: HoldLength.valueOf(value).duration

        /** Reads the old run's session in [dir]; a beat run's folder is refused (it is [BeatSession]'s, and holds the tick). */
        fun load(dir: File): Session {
            require(!BeatSession.isBeat(dir)) { "${dir.name} is a beat run's session: BeatSession reads it" }
            val tune = sortedMapOf<Int, LineItem>()
            var floor: Float? = null
            var startAt = Duration.ZERO
            for (line in File(dir, FileSessionRecorder.LOG).readLines().filter { it.isNotBlank() }) {
                val (event, f) = LogLine.parse(line)
                when (event) {
                    "session.start" -> floor = f["floor"]?.takeUnless { it == "none" }?.toFloat()
                    "session.pulse" -> startAt = startAt(f)
                    "session.tune" -> tune[f.getValue("index").toInt()] = tuneItem(f)
                }
            }
            return Session(dir, tune.values.toList(), WavFile.read(File(dir, FileSessionRecorder.AUDIO)), floor, startAt)
        }

        /** Where the tune started in its bar, by a `session.pulse` line's fields (`start`, in sixteenths); the bar's start when it has none. */
        fun startAt(f: Map<String, String>): Duration = f["start"]?.toInt()?.let(::Duration) ?: Duration.ZERO

        /**
         * The step a `session.tune` line's fields wrote down: a note, a rest, else a breath. A length in sixteenths since
         * 2026-11-26 (`sixteenths=4`, `rest=4`); a hold's name before (`length=QUARTER`). Since 2026-12-09 the marks the run
         * judges by, `staccato=true` and `fermata=true`; a line with neither is a step with no mark.
         */
        fun tuneItem(f: Map<String, String>): LineItem = when {
            f["note"] != null -> Sounding(
                WrittenPitch.of(f.getValue("note").toInt()),
                f["sixteenths"]?.toInt()?.let(::Duration) ?: HoldLength.valueOf(f.getValue("length")).duration,
                slurred = f["joined"] == "true",
                marks = judged(f),
            )
            f["rest"] != null -> Silence(lengthOf(f.getValue("rest")), judged(f))
            else -> Breath
        }

        /** The marks a `session.tune` line's fields say: staccato and a fermata, the two a run judges by. */
        private fun judged(f: Map<String, String>): Marks = Marks(
            if (f["staccato"] == "true") setOf(Articulation.STACCATO) else emptySet(),
            fermata = f["fermata"] == "true",
        )

        /** `0:FIRST_TRY,3:RETRY` as marks; empty text as none (a session's end line, a pin line). */
        fun marks(text: String?): Map<Int, StepMark> =
            text.orEmpty().split(',').filter { it.isNotEmpty() }.associate { entry ->
                entry.substringBefore(':').toInt() to StepMark.valueOf(entry.substringAfter(':'))
            }

        /** Marks as the end line spells them, in index order. */
        fun spell(marks: Map<Int, StepMark>): String =
            marks.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value.name}" }
    }
}
