// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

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
 * written notes, [pitches], are `ScaleNotes.of` of it), what drew it ([seed], [previous]; null since 2026-12-22, when nothing draws a round), the rules in force and the
 * room's [floor] as it began, its audio, the notes the phone credited ([notes], its `session.note` lines), the [frames] it
 * heard (its end line; null when it was cut short: audio after them is not the round's) and where the microphone opened
 * again in it ([reopened]). [older] names what the round ran under that this build no longer has: a rule, or [NOTES] when
 * the notes the round logged are not the ones `ScaleNotes.of` writes for its scale now.
 */
class ScaleSession(
    val dir: File,
    val scale: Scale,
    val seed: Long?,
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
        fun scaleOf(text: String): Scale = text.split(',').let { p -> scaleOf(p.take(3), p[3], p[4], p[5]) }

        /** A scale from the start line's own fields: its [tonic] (letter, sign, octave), `mode`, `shape` and `span`. */
        private fun scaleOf(tonic: List<String>, mode: String, shape: String, span: String) =
            Scale(Pitch(Letter.valueOf(tonic[0]), tonic[1].toInt(), tonic[2].toInt()), Mode.valueOf(mode), Span.valueOf(span), Shape.valueOf(shape))

        fun load(dir: File): ScaleSession {
            val log = RoundLog.read(dir)
            val start = log.start
            val rules = RecordedRules.read(log.rules, ScaleRules(), ScaleRules.NAMES, ScaleRules::with)
            val scale = scaleOf(start.getValue("tonic").split(','), start.getValue("mode"), start.getValue("shape"), start.getValue("span"))
            // The replay writes the notes again from the scale: a round drawn when a scale was written otherwise is told.
            val notesChanged = start["notes"]?.split(' ')?.map { it.toIntOrNull() } != ScaleNotes.of(scale).map { it.midi }
            return ScaleSession(
                dir = dir,
                scale = scale,
                seed = log.known("seed")?.toLong(),
                previous = log.known("previous")?.let(::scaleOf),
                floor = log.known("floor")?.toFloat(),
                rules = rules.game,
                trackerRules = rules.tracker,
                audio = WavFile.read(File(dir, FileSessionRecorder.AUDIO)),
                notes = log.linesOf("session.note").map { f ->
                    Note(f.getValue("frame").toInt(), f.getValue("index").toInt(), f.getValue("wanted").toInt(), f.getValue("heard").toIntOrNull(), f.getValue("mark"))
                },
                frames = log.frames,
                reopened = log.reopened,
                older = if (notesChanged) rules.older + NOTES else rules.older,
            )
        }
    }
}
