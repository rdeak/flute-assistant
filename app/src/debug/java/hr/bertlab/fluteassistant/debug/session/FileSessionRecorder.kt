// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.audio.tuner.AudioRecordTunerEngine
import hr.bertlab.fluteassistant.audio.tuner.AudioTap
import hr.bertlab.fluteassistant.core.log.LogLine
import hr.bertlab.fluteassistant.core.log.LogSink
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.core.log.Logger
import hr.bertlab.fluteassistant.domain.flute.BeatFrame
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.ListenFrame
import hr.bertlab.fluteassistant.domain.flute.ListenRecorder
import hr.bertlab.fluteassistant.domain.flute.ListenRun
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.Verdict
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import java.io.BufferedWriter
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The debug build's record of every "Your turn" run, one folder per run under `root/sessions/`
 * named by the run's local start time (`2026-11-05_18-32-10`, `_2` for a second run in the
 * same second), the newest [KEEP] kept: `audio.wav`, the samples the engine analysed ([WavWriter],
 * mono 32-bit float at the microphone's rate, from the first hop after it opened); `frames.csv`,
 * one row per frame the view model processed, [HEADER] naming the columns; and `session.log`,
 * the run's header (the facts, every rule, the pulse, the tune) followed by every log line the
 * app wrote while the run was open, each stamped `frame=<rows so far> tag=<tag> level=<level>`,
 * and an end line with the marks. The design and the reading of it: `docs/superpowers/specs/2026-11-05-flute-listen-
 * session-recorder-design.md`; the tools that replay it: `ui/flute/CLAUDE.md`, "Sessions".
 *
 * It is the engine's [AudioTap] (samples on the IO thread), the view model's [ListenRecorder]
 * (rows on the main thread) and the [hr.bertlab.fluteassistant.core.log.RecordingLogger]'s
 * [LogSink], under one lock. The audio is a child's playing: it stays in this folder on this
 * phone (app-private, gone with the app, excluded from backup) and leaves it only over the cable.
 * A write that fails logs `session.error` once through [logger] (the plain logger, not the
 * recording one) and drops the session; the listening itself is never touched.
 */
class FileSessionRecorder(
    private val root: File,
    private val facts: Facts,
    private val logger: Logger,
    private val now: () -> Long = System::currentTimeMillis,
) : ListenRecorder, AudioTap, LogSink {

    /** What the start line says of the phone and the app. */
    data class Facts(val app: String, val code: Long, val device: String, val sdk: Int)

    private class Session(val dir: File, val log: BufferedWriter, val csv: BufferedWriter) {
        var wav: WavWriter? = null
        var rate = DEFAULT_RATE
        var rows = 0
    }

    private val lock = Any()
    private var session: Session? = null

    override fun start(setup: ListenRun.Setup) = guarded {
        val s = open()
        note(
            s, "session.start", "at" to stamp(), "app" to facts.app, "code" to facts.code, "device" to facts.device,
            "sdk" to facts.sdk, "floor" to setup.floor?.let { level(it) },
        )
        // The rules the run runs under, the tracker's and then its own: what is written down is what ran.
        val rules = setup.rules.fields() + setup.run.fields()
        note(s, "session.rules", *rules.toTypedArray())
        // Where the tune starts in its bar, in sixteenths, only with a pickup (since stage 2): every line before reads the same.
        val start = listOfNotNull(("start" to setup.startAt / Duration.SIXTEENTH).takeIf { setup.startAt > Duration.ZERO })
        note(s, "session.pulse", "bpm" to setup.pulse.bpm, "time" to setup.pulse.timeSignature.label, *start.toTypedArray())
        tune(s, setup.tune)
        s.csv.writeLine(HEADER)
        logger.i(LogTags.FLUTE, "session.open", "path" to s.dir.path)
    }

    /**
     * A beat run (since 2026-11-27): the start line says `run=beat` and whether the tick sounds (`tick`), the rules are the
     * tracker's and [BeatRun.Rules], the pulse line gives the count-in's clicks (`countIn`), and the frame table is
     * [BEAT_HEADER]'s.
     */
    override fun start(setup: BeatRun.Setup) = guarded {
        val s = open()
        note(
            s, "session.start", "at" to stamp(), "app" to facts.app, "code" to facts.code, "device" to facts.device,
            "sdk" to facts.sdk, "floor" to setup.floor?.let { level(it) }, "run" to "beat", "tick" to setup.tickHeard,
        )
        note(s, "session.rules", *(setup.rules.fields() + setup.run.fields()).toTypedArray())
        val pulse = setup.timetable.pulse
        // Where the tune starts in its bar (a pickup's place), in sixteenths, only when it is not the bar's start.
        val startAt = setup.timetable.slots.firstOrNull()?.let { Math.round(it.start * (pulse.click / Duration.SIXTEENTH)).toInt() } ?: 0
        val start = listOfNotNull(("start" to startAt).takeIf { startAt > 0 })
        note(
            s, "session.pulse", "bpm" to pulse.bpm, "time" to pulse.timeSignature.label, "countIn" to setup.timetable.countIn,
            *start.toTypedArray(),
        )
        tune(s, setup.tune)
        s.csv.writeLine(BEAT_HEADER)
        logger.i(LogTags.FLUTE, "session.open", "path" to s.dir.path)
    }

    /** A click told to the beat run, with the rows written before it: a replay tells it before the same row. */
    override fun click(click: Int, clockMs: Double?) = guarded {
        val s = session ?: return@guarded
        note(s, "session.click", "click" to click, "clock" to clockMs, "frame" to s.rows)
    }

    /** Where the beat run's clicks were timed from, once the count-in was over. */
    override fun timing(timing: BeatRun.Timing) = guarded {
        val s = session ?: return@guarded
        note(s, "session.timing", "source" to timing.name.lowercase(Locale.ROOT))
    }

    override fun frame(frame: BeatFrame) = guarded {
        val s = session ?: return@guarded
        s.rows++
        val ms = s.rows * PitchFrame.hopMsAt(s.rate)
        val f = frame.frame
        val cells = listOf(
            s.rows.toString(), String.format(Locale.ROOT, "%.2f", ms),
            f.frequency?.let { String.format(Locale.ROOT, "%.2f", it) }.orEmpty(), String.format(Locale.ROOT, "%.3f", f.probability),
            level(f.level), level(f.minLevel), f.clickAtMs?.let { String.format(Locale.ROOT, "%.2f", it) }.orEmpty(),
            frame.decision.name, frame.sounding?.toString().orEmpty(), frame.onset?.let { if (it.fresh) "fresh" else "step" }.orEmpty(),
            frame.slot?.toString().orEmpty(), frame.heardNow?.toString().orEmpty(),
            frame.advice.takeUnless { it == TunerAdvice.NONE }?.name.orEmpty(), frame.hearing.name, frame.floor?.let(::level).orEmpty(),
            frame.given.joinToString(";") { "${it.index}:${it.mark.name}" },
        )
        s.csv.writeLine(cells.joinToString(","))
    }

    /** A new session's folder and files, ending the one before if it was left open. */
    private fun open(): Session {
        session?.let { close(it, marks = emptyMap()) }
        val dir = newFolder()
        return Session(dir, File(dir, LOG).bufferedWriter(), File(dir, FRAMES).bufferedWriter()).also { session = it }
    }

    private fun stamp(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT).format(Date(now()))

    /**
     * The line the run listens to, a length in sixteenths (since 2026-11-26, MusicXML; a hold's name, `length=QUARTER`,
     * before: the session reader and tools/session-report.py read both).
     */
    private fun tune(s: Session, tune: List<LineItem>) {
        tune.forEachIndexed { index, item ->
            when (item) {
                is Sounding -> {
                    // A note slurred to the one before says so (since 2026-11-16); older lines have no such field.
                    val joined = if (item.slurred) arrayOf("joined" to true) else emptyArray()
                    note(s, "session.tune", "index" to index, "note" to item.midi, "sixteenths" to item.duration / Duration.SIXTEENTH, *joined)
                }
                is Silence -> note(s, "session.tune", "index" to index, "rest" to item.duration / Duration.SIXTEENTH)
                Breath -> note(s, "session.tune", "index" to index, "breath" to true)
            }
        }
    }

    override fun opened(sampleRate: Int, source: String) = guarded {
        val s = session ?: return@guarded
        if (s.wav != null) {
            // The microphone opened again inside one run (nothing in the app does this today): the
            // audio keeps going at the first opening's rate, so the rows still line up with it.
            note(s, "session.reopened", "frame" to s.rows, "rate" to sampleRate, "source" to source)
            return@guarded
        }
        s.rate = sampleRate
        s.wav = WavWriter(File(s.dir, AUDIO), sampleRate)
        note(
            s, "session.audio", "rate" to sampleRate, "source" to source,
            "window" to AudioRecordTunerEngine.WINDOW_SIZE, "hop" to AudioRecordTunerEngine.HOP_SIZE,
        )
    }

    override fun samples(chunk: FloatArray, count: Int) = guarded {
        session?.wav?.write(chunk, count)
    }

    override fun closed() = Unit // the session ends with the run, not with the microphone

    override fun frame(frame: ListenFrame) = guarded {
        val s = session ?: return@guarded
        s.rows++
        val ms = s.rows * PitchFrame.hopMsAt(s.rate)
        val f = frame.frame
        val cells = listOf(
            s.rows.toString(), String.format(Locale.ROOT, "%.2f", ms),
            f.frequency?.let { String.format(Locale.ROOT, "%.2f", it) }.orEmpty(), String.format(Locale.ROOT, "%.3f", f.probability),
            level(f.level), level(f.minLevel), frame.decision.name, frame.sounding?.toString().orEmpty(),
            frame.onset?.let { if (it.fresh) "fresh" else "step" }.orEmpty(), frame.verdict?.let(::verdict).orEmpty(),
            frame.waited?.toString().orEmpty(), frame.expected?.toString().orEmpty(), frame.heardNow?.toString().orEmpty(),
            frame.advice.takeUnless { it == TunerAdvice.NONE }?.name.orEmpty(), frame.repeatHeld.toString(), frame.finishing.toString(),
            frame.hearing.name, frame.floor?.let(::level).orEmpty(),
            frame.walk?.index?.toString().orEmpty(), frame.walk?.at?.let { it / Duration.SIXTEENTH }?.toString().orEmpty(), frame.walk?.phase?.name.orEmpty(),
            frame.pitch?.name.orEmpty(),
            frame.changed?.let { "${it.index}:${it.mark.name}" }.orEmpty(),
        )
        s.csv.writeLine(cells.joinToString(","))
    }

    override fun line(tag: String, level: Char, line: String) = guarded {
        val s = session ?: return@guarded
        val event = line.substringBefore(' ')
        val rest = line.substringAfter(' ', missingDelimiterValue = "")
        val stamp = "$event frame=${s.rows} tag=$tag level=$level"
        s.log.writeLine(if (rest.isEmpty()) stamp else "$stamp $rest")
    }

    override fun end(marks: Map<Int, StepMark>) = guarded {
        val s = session ?: return@guarded
        close(s, marks)
    }

    private fun close(s: Session, marks: Map<Int, StepMark>) {
        session = null
        try {
            val spelled = marks.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value.name}" }
            note(s, "session.end", "frames" to s.rows, "marks" to spelled)
        } finally {
            closeFiles(s)
        }
    }

    /** Closes every file of [s], each of them even when another fails, and throws the first failure. */
    private fun closeFiles(s: Session) {
        var failure: Exception? = null
        val closes = listOf({ s.log.close() }, { s.csv.close() }, { (s.wav ?: WavWriter(File(s.dir, AUDIO), s.rate)).close() })
        for (close in closes) {
            try {
                close()
            } catch (e: Exception) {
                if (failure == null) failure = e
            }
        }
        failure?.let { throw it }
    }

    /** One line of the recorder's own in the session's log, in the app's log format. */
    private fun note(s: Session, event: String, vararg fields: Pair<String, Any?>) =
        s.log.writeLine(LogLine.format(event, *fields))

    /** Every line is flushed as it is written, so a session cut short by a crash keeps what it had. */
    private fun BufferedWriter.writeLine(text: String) {
        write(text)
        newLine()
        flush()
    }

    private fun newFolder(): File {
        val sessions = File(root, FOLDER)
        if (!sessions.isDirectory && !sessions.mkdirs()) throw IOException("cannot make $sessions")
        val old = sessions.listFiles { f -> f.isDirectory }.orEmpty().sortedBy { it.name }
        for (dir in old.dropLast(KEEP - 1)) dir.deleteRecursively()
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date(now()))
        var dir = File(sessions, stamp)
        var n = 2
        while (dir.exists()) dir = File(sessions, "${stamp}_${n++}")
        if (!dir.mkdir()) throw IOException("cannot make $dir")
        return dir
    }

    /** Runs [block] under the lock; a failure of any kind is logged once and ends the session, never the run. */
    private inline fun guarded(block: () -> Unit) {
        synchronized(lock) {
            try {
                block()
            } catch (e: Exception) {
                logger.w(LogTags.FLUTE, "session.error", "message" to e.message, error = e)
                session?.let { s ->
                    session = null
                    runCatching { closeFiles(s) }
                }
            }
        }
    }

    private fun level(value: Float) = String.format(Locale.ROOT, "%.4f", value)

    private fun verdict(verdict: Verdict) = verdict.name.lowercase(Locale.ROOT)

    companion object {
        /** Sessions kept on the phone; starting one more deletes the oldest. */
        const val KEEP = 20
        const val FOLDER = "sessions"
        const val AUDIO = "audio.wav"
        const val FRAMES = "frames.csv"
        const val LOG = "session.log"
        /**
         * The frame table's columns; `walk,halfBeat,phase` since 2026-11-11 (older tables end at `floor`; the walk's place in
         * sixteenths, its column `sixteenth`, since 2026-11-25: `Session` reads either), `pitch` (the arrow
         * of a note walked off its pitch: HIGH, LOW or empty) since 2026-11-14 (older tables end at `phase`), `changed` (a
         * mark already given that changed on the frame, `<index>:<MARK>`, else empty) since 2026-11-16 (older end at `pitch`).
         */
        const val HEADER = "frame,ms,f,p,level,minLevel,decision,sounding,onset,verdict,waited,expected,heardNow,advice,repeatHeld,finishing,hearing,floor,walk,sixteenth,phase,pitch,changed"
        /**
         * A beat run's frame table (since 2026-11-27): `click` is where the metronome's click begins in the hop (ms, empty for
         * none), `slot` the step whose time the frame ends in, and `given` the marks given or changed on the frame, `<index>:<MARK>` joined by `;`.
         */
        const val BEAT_HEADER = "frame,ms,f,p,level,minLevel,click,decision,sounding,onset,slot,heardNow,advice,hearing,floor,given"
        /** The rate of an empty `audio.wav` when the microphone never opened. */
        const val DEFAULT_RATE = 48_000
    }
}
