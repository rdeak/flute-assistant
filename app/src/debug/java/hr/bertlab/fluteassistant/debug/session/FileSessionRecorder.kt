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
import hr.bertlab.fluteassistant.domain.flute.ListenRecorder
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.notes.HoldRecorder
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.domain.notes.ScaleRecorder
import hr.bertlab.fluteassistant.domain.notes.ScaleRules
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.endedFrom
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch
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
 * same second), the newest [KEEP] kept: `audio.wav`, the samples the engine analyzed ([WavWriter],
 * mono 32-bit float at the microphone's rate, from the first hop after it opened); `frames.csv`,
 * one row per frame the view model processed, [BEAT_HEADER] naming the columns; and `session.log`,
 * the run's header (the facts, every rule, the pulse, the tune) followed by every log line the
 * app wrote while the run was open, each stamped `frame=<rows so far> tag=<tag> level=<level>`,
 * and an end line with the marks. The design and the reading of it: `docs/superpowers/specs/2026-11-05-flute-listen-
 * session-recorder-design.md`; the tools that replay it: `ui/flute/CLAUDE.md`, "Sessions". Since 2026-11-27 every run is
 * one on the beat; the old run's own start and frame table (`HEADER`, with its verdict, walk and pitch columns) went with
 * it in Task 12 of 2026-11-27 (the folders it wrote are still read by `TickTargetTest` and `tools/session-report.py`).
 *
 * Since 2026-11-28 it also keeps the notes tab's Hold rounds ([HoldRecorder]), one round a session, in a folder whose
 * name ends `-hold` ([HOLD_SUFFIX]): the same three files, the start line saying `kind=hold`, the rules the tracker's
 * and [HoldRules], a `session.balloon` line a balloon and the frame table [HOLD_HEADER]'s; the newest [KEEP] of each
 * kind are kept, so rounds never push out runs waiting to be pulled.
 *
 * Since 2026-12-03 it keeps the notes tab's scales rounds too ([ScaleRecorder]), one round a session, in a folder whose
 * name ends `-scale` ([SCALE_SUFFIX]): the start line saying `kind=scale` with the scale's tonic, mode, shape and span, its
 * notes, the seed and the scale before it, the rules the tracker's and [ScaleRules]', a `session.note` line a note
 * credited and the frame table [SCALE_HEADER]'s; twenty of each of the three kinds are kept.
 *
 * It is the engine's [AudioTap] (samples on the IO thread), the view model's [ListenRecorder], and through [hold] and
 * [scales] its [HoldRecorder] and [ScaleRecorder] (rows on the main thread), and the [hr.bertlab.fluteassistant.core.log.RecordingLogger]'s
 * [LogSink], under one lock. The audio is a child's playing: it stays in this folder on this
 * phone (the app's own folder on the phone's shared storage: gone with the app, excluded from
 * backup, and closed to other apps from Android 11 on; on Android 7 to 10 an app the user gave
 * the storage permission can read it) and leaves it only over the cable.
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

    private class Session(val dir: File, val log: BufferedWriter, val csv: BufferedWriter, val kind: Kind) {
        var wav: WavWriter? = null
        var rate = DEFAULT_RATE
        var rows = 0

        /** The samples written to the audio so far: where a reopening's audio begins. */
        var samples = 0L

        /** A Hold round's state after the last frame: a balloon's end is a change of it. */
        var hold: HoldState? = null

        /** A scales round's state after the last frame: the notes it credited are what its next state has more played. */
        var scale: ScaleState? = null
    }

    /** What a folder holds: a run, a Hold round or a scales round, told apart by the end of the folder's name. */
    private enum class Kind(val suffix: String) {
        RUN(""), HOLD(HOLD_SUFFIX), SCALE(SCALE_SUFFIX);

        companion object {
            /** The kind of the folder named [name]: by its suffix, a run having none. */
            fun of(name: String): Kind = entries.firstOrNull { it != RUN && name.endsWith(it.suffix) } ?: RUN
        }
    }

    private val lock = Any()
    private var session: Session? = null

    /** The open session if it is a [kind]'s: a call meant for one kind of round never writes into another's. */
    private fun current(kind: Kind): Session? = session?.takeIf { it.kind == kind }

    /**
     * A beat run (since 2026-11-27): the start line says `run=beat`, whether the tick sounds (`tick`) and, since 2026-12-02,
     * what the run was told of how late the phone hears its tick (`tickLag`, in ms, none for nothing), the rules are the
     * tracker's and [BeatRun.Rules], the pulse line gives the count-in's clicks (`countIn`), and since 2026-12-10 how
     * many fermatas the tick waited at (`holds`, only when it did: the replay waits through them then and only then),
     * and the frame table is [BEAT_HEADER]'s. A run over a chosen part (since 2026-12-16, [BeatRun.Setup.part]) writes
     * `session.part` after the pulse line, its first and last step (`from`, `to`), and none without one; its pulse line's
     * `start` is still the tune's own pickup (`Timetable.tuneStartOf`), not the part's place in its bar, and `holds` the
     * part's own, so a replay builds the part's timetable from the whole tune as the run did (`Timetable.ofPart`).
     */
    override fun start(setup: BeatRun.Setup) = guarded {
        val s = open(Kind.RUN)
        note(s, "session.start", *startFacts(setup.floor), "run" to "beat", "tick" to setup.tickHeard, "tickLag" to setup.tickLagMs)
        note(s, "session.rules", *(setup.rules.fields() + setup.run.fields()).toTypedArray())
        val pulse = setup.timetable.pulse
        // Where the tune starts in its bar (a pickup's place), in sixteenths, only when it is not the bar's start; how many
        // fermatas the tick waits at, only when it waits.
        // Over a part the run's timetable starts at the part's place in its bar: the tune's own start is worked back out.
        val tuneStart = setup.part?.let { Timetable.tuneStartOf(setup.tune, it, setup.timetable) } ?: setup.timetable.startAt
        val startAt = tuneStart / Duration.SIXTEENTH
        val holds = setup.timetable.holds.size
        val optional = listOfNotNull(("start" to startAt).takeIf { startAt > 0 }, ("holds" to holds).takeIf { holds > 0 })
        note(
            s, "session.pulse", "bpm" to pulse.bpm, "time" to pulse.timeSignature.label, "countIn" to setup.timetable.countIn,
            *optional.toTypedArray(),
        )
        setup.part?.let { note(s, "session.part", "from" to it.first, "to" to it.last) }
        tune(s, setup.tune)
        s.csv.writeLine(BEAT_HEADER)
        logger.i(LogTags.FLUTE, "session.open", "path" to s.dir.path)
    }

    /** A click told to the beat run, with the rows written before it: a replay tells it before the same row. */
    override fun click(click: Int, clockMs: Double?) = guarded {
        val s = current(Kind.RUN) ?: return@guarded
        note(s, "session.click", "click" to click, "clock" to clockMs, "frame" to s.rows)
    }

    /** Where the beat run's clicks were timed from, once the count-in was over. */
    override fun timing(timing: BeatRun.Timing, lagMs: Double?) = guarded {
        val s = current(Kind.RUN) ?: return@guarded
        note(s, "session.timing", "source" to timing.name.lowercase(Locale.ROOT), "lag" to lagMs)
    }

    override fun frame(frame: BeatFrame) = guarded {
        val s = current(Kind.RUN) ?: return@guarded
        val cells = heardCells(s, frame.frame) + frame.frame.clickAtMs?.let { String.format(Locale.ROOT, "%.2f", it) }.orEmpty() +
            trackerCells(frame.decision, frame.sounding, frame.onset) +
            listOf(
                frame.slot?.toString().orEmpty(), frame.heardNow?.toString().orEmpty(),
                frame.advice.takeUnless { it == TunerAdvice.NONE }?.name.orEmpty(), frame.hearing.name, frame.floor?.let(::level).orEmpty(),
                frame.given.joinToString(";") { "${it.index}:${it.mark.name}" },
            )
        s.csv.writeLine(cells.joinToString(","))
    }

    /**
     * A Hold round (since 2026-11-28): the start line says `kind=hold`, its notes, the seed of its random and the note before it (what draws its notes again in a replay); the rules are the tracker's and
     * [HoldRules]'s. The view model's [HoldRecorder] is this (one class cannot be two games' [hr.bertlab.fluteassistant.domain.notes.RoundRecorder]).
     */
    val hold: HoldRecorder = object : HoldRecorder {
        override fun start(round: Set<Int>, rules: HoldRules, trackerRules: NoteOnsetTracker.Rules, floor: Float?, seed: Long?, previous: Int?) =
            guarded(LogTags.NOTES) {
                openRound(
                    Kind.HOLD, "hold", floor, trackerRules.fields() + rules.fields(), HOLD_HEADER,
                    "notes" to round.sorted().joinToString(" "), "seed" to seed, "previous" to previous,
                )
            }

        /** One frame of a Hold round, and a `session.balloon` line on the frame a balloon is let go or dropped. */
        override fun frame(frame: PitchFrame, result: NoteOnsetTracker.Result, sounding: Int?, floor: Float?, state: HoldState) = guarded(LogTags.NOTES) {
            val s = current(Kind.HOLD) ?: return@guarded
            val cells = heardCells(s, frame) + trackerCells(result.decision, sounding, result.onset) + listOf(
                state.midi.toString(), state.beats.toString(), state.phase.name, String.format(Locale.ROOT, "%.2f", state.heldMs),
                state.heard?.toString().orEmpty(), state.line.name, if (state.pushed) "1" else "0", floor?.let(::level).orEmpty(),
            )
            s.csv.writeLine(cells.joinToString(","))
            val before = s.hold
            s.hold = state
            val end = before?.let { state.endedFrom(it) } ?: return@guarded
            note(
                s, "session.balloon", "frame" to s.rows, "midi" to before.midi, "beats" to before.beats, "heldMs" to state.heldMs,
                "end" to end.word, "retry" to before.retry, "pushedMs" to state.pushedMs,
            )
        }

        /** The Hold round is over, or was thrown away: the end line lists its flights, `<midi>:<beats>:first|retry`. */
        override fun end(state: HoldState) = guarded(LogTags.NOTES) {
            val s = current(Kind.HOLD) ?: return@guarded
            val flights = state.flights.joinToString(",") { "${it.midi}:${it.beats}:${if (it.firstTry) "first" else "retry"}" }
            close(s, "flights" to flights)
        }
    }

    /**
     * A scales round (since 2026-12-03): the start line says `kind=scale`, the scale (`tonic=<LETTER>,<alter>,<octave>`,
     * `mode`, `shape`, `span`), its `notes` as MIDI, the `seed` of the round's random and the scale before it (`previous`,
     * spelled as [spell]: what draws the round again; both `none` since 2026-12-22, when nothing draws a round); the rules are the tracker's and [ScaleRules]'. The view model's
     * [ScaleRecorder] is this, as [hold] is Hold's.
     */
    val scales: ScaleRecorder = object : ScaleRecorder {
        override fun start(round: Scale, rules: ScaleRules, trackerRules: NoteOnsetTracker.Rules, floor: Float?, seed: Long?, previous: Scale?) =
            guarded(LogTags.NOTES) {
                openRound(
                    Kind.SCALE, "scale", floor, trackerRules.fields() + rules.fields(), SCALE_HEADER,
                    "tonic" to spell(round.tonic), "mode" to round.mode.name, "shape" to round.shape.name, "span" to round.span.name,
                    "notes" to ScaleNotes.of(round).joinToString(" ") { it.midi.toString() }, "seed" to seed, "previous" to previous?.let(::spell),
                )
            }

        /** One frame of a scales round, and a `session.note` line for each note it credited (a frame can credit two). */
        override fun frame(frame: PitchFrame, result: NoteOnsetTracker.Result, sounding: Int?, floor: Float?, state: ScaleState) = guarded(LogTags.NOTES) {
            val s = current(Kind.SCALE) ?: return@guarded
            val cells = heardCells(s, frame) + trackerCells(result.decision, sounding, result.onset) + listOf(
                state.index.toString(), state.wanted?.midi?.toString().orEmpty(), state.misses.toString(), state.line.name,
                floor?.let(::level).orEmpty(),
            )
            s.csv.writeLine(cells.joinToString(","))
            val before = s.scale?.played?.size ?: 0
            s.scale = state
            for ((index, credited) in state.playedSince(before)) {
                note(
                    s, "session.note", "frame" to s.rows, "index" to index, "wanted" to credited.pitch.midi, "heard" to credited.heard,
                    "mark" to credited.mark.word,
                )
            }
        }

        /** The scales round is over, or was thrown away: the end line lists the marks of the notes played, `first`, `second` or `shown`. */
        override fun end(state: ScaleState) = guarded(LogTags.NOTES) {
            val s = current(Kind.SCALE) ?: return@guarded
            close(s, "marks" to state.played.joinToString(",") { it.mark.word })
        }
    }

    /** A scale as the log writes it in a `previous` field: `G,0,4,MAJOR,SCALE,OCTAVE` (`ScaleSession.scaleOf` reads it). */
    private fun spell(scale: Scale) = "${spell(scale.tonic)},${scale.mode.name},${scale.shape.name},${scale.span.name}"

    /** A written note as the log writes it, the start line's `tonic`: `G,0,4`, its letter, its sign and its octave. */
    private fun spell(pitch: WrittenPitch) = "${pitch.letter.name},${pitch.alter},${pitch.octave}"

    /** What every session's start line says first: when, the app and the phone, and the room's [floor] as it began. */
    private fun startFacts(floor: Float?): Array<Pair<String, Any?>> = arrayOf(
        "at" to stamp(), "app" to facts.app, "code" to facts.code, "device" to facts.device, "sdk" to facts.sdk,
        "floor" to floor?.let { level(it) },
    )

    /**
     * A round of the notes tab begins, a Hold round or a scales round: its folder, its start line ([startFacts], `kind=`[word],
     * then what drew it, [fields]), its [rules] (the tracker's, then the round's own), its frame table's [header], and
     * `session.open` in the app's log.
     */
    private fun openRound(kind: Kind, word: String, floor: Float?, rules: List<Pair<String, String>>, header: String, vararg fields: Pair<String, Any?>) {
        val s = open(kind)
        note(s, "session.start", *startFacts(floor), "kind" to word, *fields)
        note(s, "session.rules", *rules.toTypedArray())
        s.csv.writeLine(header)
        logger.i(LogTags.NOTES, "session.open", "path" to s.dir.path)
    }

    /**
     * A row of any frame table begins, and is counted: its number and its time, then what the microphone heard
     * (`frame,ms,f,p,level,minLevel`).
     */
    private fun heardCells(s: Session, frame: PitchFrame): List<String> {
        s.rows++
        val ms = s.rows * PitchFrame.hopMsAt(s.rate)
        return listOf(
            s.rows.toString(), String.format(Locale.ROOT, "%.2f", ms),
            frame.frequency?.let { String.format(Locale.ROOT, "%.2f", it) }.orEmpty(), String.format(Locale.ROOT, "%.3f", frame.probability),
            level(frame.level), level(frame.minLevel),
        )
    }

    /** What the tracker made of a frame, in every frame table (`decision,sounding,onset`). */
    private fun trackerCells(decision: FrameDecision, sounding: Int?, onset: NoteOnsetTracker.Onset?): List<String> =
        listOf(decision.name, sounding?.toString().orEmpty(), onset?.let { if (it.fresh) "fresh" else "step" }.orEmpty())

    /** A new session's folder and files ([kind]'s), ending the one before if it was left open. */
    private fun open(kind: Kind): Session {
        session?.let { close(it, "marks" to "") }
        val dir = newFolder(kind)
        return Session(dir, File(dir, LOG).bufferedWriter(), File(dir, FRAMES).bufferedWriter(), kind).also { session = it }
    }

    private fun stamp(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT).format(Date(now()))

    /**
     * The line the run listens to, a length in sixteenths (since 2026-11-26, MusicXML; a hold's name, `length=QUARTER`,
     * before: the session reader and tools/session-report.py read both). Since 2026-12-09 a step says `staccato=true` and
     * `fermata=true`, each only when set: the two marks that change the judging, so a replay judges a marked run alike.
     */
    private fun tune(s: Session, tune: List<LineItem>) {
        tune.forEachIndexed { index, item ->
            when (item) {
                is Sounding -> {
                    // A note slurred to the one before says so (since 2026-11-16); older lines have no such field.
                    val joined = if (item.slurred) arrayOf("joined" to true) else emptyArray()
                    note(
                        s, "session.tune", "index" to index, "note" to item.midi, "sixteenths" to item.duration / Duration.SIXTEENTH,
                        *joined, *judged(item.marks),
                    )
                }
                is Silence -> note(s, "session.tune", "index" to index, "rest" to item.duration / Duration.SIXTEENTH, *judged(item.marks))
                Breath -> note(s, "session.tune", "index" to index, "breath" to true)
            }
        }
    }

    /** The fields of the marks a run judges by: staccato and a fermata, each only when set. */
    private fun judged(marks: Marks): Array<Pair<String, Any?>> = listOfNotNull(
        ("staccato" to true).takeIf { Articulation.STACCATO in marks.articulations },
        ("fermata" to true).takeIf { marks.fermata },
    ).toTypedArray()

    override fun opened(sampleRate: Int, source: String) = guarded {
        val s = session ?: return@guarded
        if (s.wav != null) {
            // The microphone opened again inside one session (a Hold round with Pick opened in the middle, since
            // 2026-11-28): the audio keeps going at the first opening's rate, and the line says where, in rows and in
            // samples, so a replay frames each opening apart from an empty window as the engine does.
            note(s, "session.reopened", "frame" to s.rows, "samples" to s.samples, "rate" to sampleRate, "source" to source)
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
        val s = session ?: return@guarded
        val wav = s.wav ?: return@guarded
        wav.write(chunk, count)
        s.samples += count
    }

    override fun closed() = Unit // the session ends with the run, not with the microphone

    override fun line(tag: String, level: Char, line: String) = guarded {
        val s = session ?: return@guarded
        val event = line.substringBefore(' ')
        val rest = line.substringAfter(' ', missingDelimiterValue = "")
        val stamp = "$event frame=${s.rows} tag=$tag level=$level"
        s.log.writeLine(if (rest.isEmpty()) stamp else "$stamp $rest")
    }

    override fun end(marks: Map<Int, StepMark>) = guarded {
        val s = current(Kind.RUN) ?: return@guarded
        close(s, "marks" to marks.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value.name}" })
    }

    /** Ends [s]: the end line with its frames and [what] (a run's marks, a round's flights), then its files. */
    private fun close(s: Session, what: Pair<String, String>) {
        session = null
        try {
            note(s, "session.end", "frames" to s.rows, what)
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

    /** A new folder named by the time ([Kind.suffix] after it for a round), the oldest of its kind past [KEEP] deleted. */
    private fun newFolder(kind: Kind): File {
        val sessions = File(root, FOLDER)
        if (!sessions.isDirectory && !sessions.mkdirs()) throw IOException("cannot make $sessions")
        val old = sessions.listFiles { f -> f.isDirectory && Kind.of(f.name) == kind }.orEmpty().sortedBy { it.name }
        for (dir in old.dropLast(KEEP - 1)) dir.deleteRecursively()
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date(now()))
        val suffix = kind.suffix
        var dir = File(sessions, stamp + suffix)
        var n = 2
        while (dir.exists()) dir = File(sessions, "${stamp}_${n++}$suffix")
        if (!dir.mkdir()) throw IOException("cannot make $dir")
        return dir
    }

    /**
     * Runs [block] under the lock; a failure of any kind is logged once, under [tag] (the flute's for a run, the notes
     * tab's for a Hold or a scales round), and ends the session, never the run.
     */
    private inline fun guarded(tag: String = LogTags.FLUTE, block: () -> Unit) {
        synchronized(lock) {
            try {
                block()
            } catch (e: Exception) {
                logger.w(tag, "session.error", "message" to e.message, error = e)
                session?.let { s ->
                    session = null
                    val _ = runCatching { closeFiles(s) }
                }
            }
        }
    }

    private fun level(value: Float) = String.format(Locale.ROOT, "%.4f", value)

    companion object {
        /**
         * Sessions kept on the phone of each kind (runs, Hold rounds, scales rounds); starting one more deletes the oldest of
         * its kind.
         */
        const val KEEP = 20

        /** The end of a Hold round's folder name. */
        const val HOLD_SUFFIX = "-hold"

        /** The end of a scales round's folder name (since 2026-12-03). */
        const val SCALE_SUFFIX = "-scale"
        const val FOLDER = "sessions"
        const val AUDIO = "audio.wav"
        const val FRAMES = "frames.csv"
        const val LOG = "session.log"
        /**
         * A beat run's frame table (since 2026-11-27): `click` is where the metronome's click begins in the hop (ms, empty for
         * none), `slot` the step whose time the frame ends in, and `given` the marks given or changed on the frame, `<index>:<MARK>` joined by `;`.
         */
        const val BEAT_HEADER = "frame,ms,f,p,level,minLevel,click,decision,sounding,onset,slot,heardNow,advice,hearing,floor,given"

        /**
         * A Hold round's frame table (since 2026-11-28): the tracker's answer (`decision`, `sounding`, `onset`), then the round
         * after the frame: the balloon's note (`midi`), the beats it asks, its phase, its clock (`heldMs`), another note heard,
         * the line, whether it is pushed (1 or 0), and the room's floor.
         */
        const val HOLD_HEADER = "frame,ms,f,p,level,minLevel,decision,sounding,onset,midi,beats,phase,heldMs,heard,line,pushed,floor"

        /**
         * A scales round's frame table (since 2026-12-03): the tracker's answer (`decision`, `sounding`, `onset`), then the
         * round after the frame: the place of the note wanted (`index`), that note (`wanted`, MIDI; empty once the round is
         * over), the misses on it, the line, and the room's floor.
         */
        const val SCALE_HEADER = "frame,ms,f,p,level,minLevel,decision,sounding,onset,index,wanted,misses,line,floor"
        /** The rate of an empty `audio.wav` when the microphone never opened. */
        const val DEFAULT_RATE = 48_000
    }
}
