// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.core.log.LogLine
import hr.bertlab.fluteassistant.domain.flute.BeatFrame
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.MarkChange
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import java.io.File
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch

/**
 * A beat run (Listen to me on the beat, since 2026-11-27) as the debug build kept it, read back: what it ran under
 * ([setup], rebuilt from its header), its [audio], the clicks told to it in order ([clicks], each with the rows written
 * before it), the phone's own rows, the other log lines ([events]), the marks it ended with ([ended]) and a [pin] when
 * one was added by hand. [BeatReplay] hears it again.
 */
class BeatSession(
    val dir: File,
    val setup: BeatRun.Setup,
    val audio: WavFile.Audio,
    val clicks: List<Told>,
    val rows: List<BeatFrame>,
    val events: List<String>,
    val ended: Map<Int, StepMark>?,
    val pin: Map<Int, StepMark>?,
) {
    /** Click [click] told to the run at [clockMs] (null: the clocks could not say) after [frame] rows. */
    data class Told(val click: Int, val clockMs: Double?, val frame: Int)

    companion object {
        /** Whether the folder holds a beat run: its start line says `run=beat`. */
        fun isBeat(dir: File): Boolean = File(dir, FileSessionRecorder.LOG).takeIf { it.isFile }?.useLines { lines ->
            lines.firstOrNull { it.startsWith("session.start") }?.let { LogLine.parse(it).second["run"] == "beat" }
        } == true

        fun load(dir: File): BeatSession {
            val tune = sortedMapOf<Int, LineItem>()
            var start = emptyMap<String, String>()
            var rules = emptyMap<String, String>()
            var pulse = Pulse(60)
            var startAt = Duration.ZERO
            val clicks = mutableListOf<Told>()
            val events = mutableListOf<String>()
            var ended: Map<Int, StepMark>? = null
            var pin: Map<Int, StepMark>? = null
            for (line in File(dir, FileSessionRecorder.LOG).readLines().filter { it.isNotBlank() }) {
                val (event, f) = LogLine.parse(line)
                when (event) {
                    "session.start" -> start = f
                    "session.rules" -> rules = f
                    "session.pulse" -> {
                        pulse = Pulse(f.getValue("bpm").toInt(), TimeSignature.entries.first { it.label == f.getValue("time") })
                        startAt = f["start"]?.toInt()?.let(::Duration) ?: Duration.ZERO
                    }
                    "session.tune" -> tune[f.getValue("index").toInt()] = when {
                        f["note"] != null -> Sounding(
                            WrittenPitch.of(f.getValue("note").toInt()), Duration(f.getValue("sixteenths").toInt()), slurred = f["joined"] == "true",
                        )
                        f["rest"] != null -> Silence(Duration(f.getValue("rest").toInt()))
                        else -> Breath
                    }
                    "session.click" -> clicks += Told(
                        f.getValue("click").toInt(), f.getValue("clock").takeUnless { it == "none" }?.toDouble(), f.getValue("frame").toInt(),
                    )
                    "session.end" -> ended = Session.marks(f["marks"])
                    "pin" -> pin = Session.marks(f["marks"])
                    else -> events += line
                }
            }
            val items = tune.values.toList()
            // The rules recorded, the tracker's and the run's, each set on today's defaults: what is written down is what ran.
            var tracker = NoteOnsetTracker.Rules()
            var run = BeatRun.Rules()
            for ((name, value) in rules) {
                val number = value.toDouble()
                when (name) {
                    in NoteOnsetTracker.Rules.NAMES -> tracker = tracker.with(name, number)
                    in BeatRun.Rules.NAMES -> run = run.with(name, number)
                }
            }
            val setup = BeatRun.Setup(
                items, Timetable.of(items, pulse, startAt), tracker, start["floor"]?.takeUnless { it == "none" }?.toFloat(), run,
                tickHeard = start["tick"] != "false",
            )
            val audio = WavFile.read(File(dir, FileSessionRecorder.AUDIO))
            return BeatSession(dir, setup, audio, clicks, rows(File(dir, FileSessionRecorder.FRAMES), audio.sampleRate), events, ended, pin)
        }

        /** The rows of a beat run's frame table ([FileSessionRecorder.BEAT_HEADER]). */
        private fun rows(csv: File, rate: Int): List<BeatFrame> {
            if (!csv.isFile) return emptyList()
            val lines = csv.readLines().filter { it.isNotBlank() }
            if (lines.isEmpty()) return emptyList()
            val columns = lines.first().split(',').withIndex().associate { it.value to it.index }
            return lines.drop(1).map { line ->
                val cells = line.split(',')
                fun cell(name: String) = cells.getOrNull(columns.getValue(name)).orEmpty()
                val sounding = cell("sounding").toIntOrNull()
                BeatFrame(
                    frame = PitchFrame(
                        cell("f").toDoubleOrNull(), cell("p").toDouble(), cell("level").toFloat(), cell("minLevel").toFloat(),
                        PitchFrame.hopMsAt(rate), clickAtMs = cell("click").toDoubleOrNull(),
                    ),
                    decision = FrameDecision.valueOf(cell("decision")),
                    sounding = sounding,
                    onset = when (cell("onset")) {
                        "fresh" -> NoteOnsetTracker.Onset(sounding!!, fresh = true)
                        "step" -> NoteOnsetTracker.Onset(sounding!!, fresh = false)
                        else -> null
                    },
                    floor = cell("floor").toFloatOrNull(),
                    slot = cell("slot").toIntOrNull(),
                    heardNow = cell("heardNow").toIntOrNull(),
                    advice = TunerAdvice.entries.firstOrNull { it.name == cell("advice") } ?: TunerAdvice.NONE,
                    hearing = Hearing.entries.firstOrNull { it.name == cell("hearing") } ?: Hearing.CLEAR,
                    given = cell("given").split(';').filter { it.isNotEmpty() }.map {
                        MarkChange(it.substringBefore(':').toInt(), StepMark.valueOf(it.substringAfter(':')))
                    },
                )
            }
        }
    }
}
