// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.core.log.LogLine
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.notes.ScaleRules
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import java.io.File

/**
 * A scales round kept by the debug build ([FileSessionRecorder], since 2026-12-03), read back: the [scale] it played (its
 * written notes, [pitches], are `ScaleNotes.of` of it), what drew it ([seed], [previous]), the rules in force and the
 * room's [floor] as it began, its audio, the notes the phone credited ([notes], its `session.note` lines), the [frames] it
 * heard (its end line; null when it was cut short: audio after them is not the round's) and where the microphone opened
 * again in it ([reopened]). [older] names what the round ran under that this build no longer has: a rule, or [NOTES] when
 * the notes the round logged are not the ones `ScaleNotes.of` writes for its scale now.
 */
class ScaleSession(
    val dir: File,
    val scale: Scale,
    val seed: Long,
    val previous: Scale?,
    val floor: Float?,
    val rules: ScaleRules,
    val trackerRules: NoteOnsetTracker.Rules,
    val audio: WavFile.Audio,
    val notes: List<Note>,
    val frames: Int?,
    val reopened: List<Reopened> = emptyList(),
    val older: List<String> = emptyList(),
) {
    /** The scale's written notes, up and back: what the game waited for, in order. */
    val pitches: List<Pitch> get() = ScaleNotes.of(scale)

    /** A note credited on row [frame] (counted from 1): the note at [index] of the scale, [wanted] as MIDI, the note [heard] (null: not heard) and its [mark] (`ScaleMark.word`). */
    data class Note(val frame: Int, val index: Int, val wanted: Int, val heard: Int?, val mark: String)

    companion object {
        /** What [older] names when the notes a round logged are not the ones its scale is written as now. */
        const val NOTES = "notes"

        /** Whether [dir] holds a scales round: its name ends `-scale`. */
        fun isScale(dir: File): Boolean = dir.name.endsWith(FileSessionRecorder.SCALE_SUFFIX)

        /** A scale as the log writes it, `G,0,4,MAJOR,SCALE,OCTAVE` (`FileSessionRecorder.spell`). */
        fun scaleOf(text: String): Scale = text.split(',').let { p ->
            Scale(Pitch(Letter.valueOf(p[0]), p[1].toInt(), p[2].toInt()), Mode.valueOf(p[3]), Span.valueOf(p[5]), Shape.valueOf(p[4]))
        }

        fun load(dir: File): ScaleSession {
            var start = emptyMap<String, String>()
            var rules = emptyMap<String, String>()
            val notes = mutableListOf<Note>()
            var frames: Int? = null
            val reopened = mutableListOf<Reopened>()
            for (line in File(dir, FileSessionRecorder.LOG).readLines().filter { it.isNotBlank() }) {
                val (event, f) = LogLine.parse(line)
                when (event) {
                    "session.start" -> start = f
                    "session.rules" -> rules = f
                    "session.note" -> notes += Note(
                        f.getValue("frame").toInt(), f.getValue("index").toInt(), f.getValue("wanted").toInt(),
                        f.getValue("heard").toIntOrNull(), f.getValue("mark"),
                    )
                    "session.end" -> frames = f["frames"]?.toInt()
                    "session.reopened" -> reopened += Reopened(f.getValue("frame").toInt(), f["samples"]?.toLong())
                }
            }
            // The rules recorded, the tracker's and the round's, each set on today's defaults: what is written down is what ran.
            var tracker = NoteOnsetTracker.Rules()
            var scales = ScaleRules()
            val older = mutableListOf<String>()
            for ((name, value) in rules) {
                when (name) {
                    in NoteOnsetTracker.Rules.NAMES -> tracker = tracker.with(name, value.toDouble())
                    in ScaleRules.NAMES -> scales = scales.with(name, value.toDouble())
                    else -> older += name
                }
            }
            fun known(key: String) = start[key]?.takeUnless { it == "none" }
            val tonic = start.getValue("tonic")
            val scale = scaleOf("$tonic,${start.getValue("mode")},${start.getValue("shape")},${start.getValue("span")}")
            // The replay writes the notes again from the scale: a round drawn when a scale was written otherwise is told.
            if (start["notes"]?.split(' ')?.map { it.toIntOrNull() } != ScaleNotes.of(scale).map { it.midi }) older += NOTES
            return ScaleSession(
                dir = dir,
                scale = scale,
                seed = start.getValue("seed").toLong(),
                previous = known("previous")?.let(::scaleOf),
                floor = known("floor")?.toFloat(),
                rules = scales,
                trackerRules = tracker,
                audio = WavFile.read(File(dir, FileSessionRecorder.AUDIO)),
                notes = notes,
                frames = frames,
                reopened = reopened,
                older = older,
            )
        }
    }
}
