// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.HearingTracker
import hr.bertlab.fluteassistant.domain.listen.ListenRules
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.RuleTable
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.listen.countRule
import hr.bertlab.fluteassistant.domain.listen.levelRule
import hr.bertlab.fluteassistant.domain.listen.numberRule
import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.perform.Timed
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * "Your turn" on the beat (since 2026-11-27, spec `docs/superpowers/specs/2026-11-27-flute-listen-on-the-beat-design.md`):
 * the tune runs at the knob's speed after a bar's count-in and never waits, and each note is asked what sounded in its
 * time ([Setup.timetable]). Fed two things: the microphone's frames ([onFrame]) and the metronome's clicks ([onClick]).
 *
 * The run's time is the sum of its frames' hops, so the app, a test and a replay of a session hear a run alike. When a
 * click is heard on that timeline is measured, not assumed ([timing]); with no measure the count-in's first click is
 * taken to be heard at the run's start, and no note is marked early or late. Plain Kotlin, no clock.
 */
class BeatRun(private val setup: Setup) {

    /**
     * Everything a run runs under; the view model gives the same value to the run and to the recorder. [tickHeard]: the
     * run's tick sounds (the bell on), so a click found in the count-in's sound may be the tick's; off, none is.
     */
    data class Setup(
        val tune: List<LineItem>,
        val timetable: Timetable,
        val rules: NoteOnsetTracker.Rules = NoteOnsetTracker.Rules(),
        val floor: Float? = null,
        val run: Rules = Rules(),
        val tickHeard: Boolean = true,
    )

    /**
     * The run's own rules, one value: a session records it, a replay moves one rule ([with]). A new rule is a constructor
     * parameter and a line in the table. The spec's numbers; each changes only from recorded sessions.
     */
    data class Rules(
        val onTimeBeats: Double = ON_TIME_BEATS,
        val onTimeMinMs: Double = ON_TIME_MIN_MS,
        val lengthSlack: Double = LENGTH_SLACK,
        val maxNeedMs: Double = MAX_NEED_MS,
        val longSlack: Double = LONG_SLACK,
        val tuneCents: Double = TUNE_CENTS,
        val tuneFrames: Int = TUNE_FRAMES,
        val highCents: Double = TuneCheck.HIGH_CENTS,
        val slurStopDrop: Float = SLUR_STOP_DROP,
        val fadeRatio: Float = FADE_RATIO,
        val lineBeats: Int = LINE_BEATS,
        val silentBars: Int = SILENT_BARS,
        val oftenShare: Double = OFTEN_SHARE,
        val oftenMin: Int = OFTEN_MIN,
        val finishFrames: Int = FINISH_FRAMES,
        val neighbourBeats: Double = NEIGHBOUR_BEATS,
        val repeatHeldBeats: Double = REPEAT_HELD_BEATS,
        val onsetLagMs: Double = ONSET_LAG_MS,
    ) {
        /** Name and value of every rule, in the order a session's `session.rules` line has them after the tracker's. */
        fun fields(): List<Pair<String, String>> = TABLE.fields(this)

        /** These rules with the one named [name] set to [value] (rounded for a count); an unknown name is refused. */
        fun with(name: String, value: Double): Rules = TABLE.with(this, name, value)

        companion object {
            private val TABLE = RuleTable<Rules>(
                numberRule("onTimeBeats", { it.onTimeBeats }) { r, v -> r.copy(onTimeBeats = v) },
                numberRule("onTimeMinMs", { it.onTimeMinMs }) { r, v -> r.copy(onTimeMinMs = v) },
                numberRule("lengthSlack", { it.lengthSlack }) { r, v -> r.copy(lengthSlack = v) },
                numberRule("maxNeedMs", { it.maxNeedMs }) { r, v -> r.copy(maxNeedMs = v) },
                numberRule("longSlack", { it.longSlack }) { r, v -> r.copy(longSlack = v) },
                numberRule("tuneCents", { it.tuneCents }) { r, v -> r.copy(tuneCents = v) },
                countRule("tuneFrames", { it.tuneFrames }) { r, v -> r.copy(tuneFrames = v) },
                numberRule("highCents", { it.highCents }) { r, v -> r.copy(highCents = v) },
                levelRule("slurStopDrop", { it.slurStopDrop }) { r, v -> r.copy(slurStopDrop = v) },
                levelRule("fadeRatio", { it.fadeRatio }) { r, v -> r.copy(fadeRatio = v) },
                countRule("lineBeats", { it.lineBeats }) { r, v -> r.copy(lineBeats = v) },
                countRule("silentBars", { it.silentBars }) { r, v -> r.copy(silentBars = v) },
                numberRule("oftenShare", { it.oftenShare }) { r, v -> r.copy(oftenShare = v) },
                countRule("oftenMin", { it.oftenMin }) { r, v -> r.copy(oftenMin = v) },
                countRule("finishFrames", { it.finishFrames }) { r, v -> r.copy(finishFrames = v) },
                numberRule("neighbourBeats", { it.neighbourBeats }) { r, v -> r.copy(neighbourBeats = v) },
                numberRule("repeatHeldBeats", { it.repeatHeldBeats }) { r, v -> r.copy(repeatHeldBeats = v) },
                numberRule("onsetLagMs", { it.onsetLagMs }) { r, v -> r.copy(onsetLagMs = v) },
            )

            /** The names [with] knows. */
            val NAMES: Set<String> = TABLE.names
        }
    }

    /** Where the clicks' time came from: the click in the microphone's samples, the clocks, or nothing. */
    enum class Timing { SOUND, CLOCK, NONE }

    /**
     * What one frame made: [row] as a session keeps it, [listening] after it, [given] the marks given or changed on it,
     * [done] the run ended on it ([silent]: by itself, nothing heard for [Rules.silentBars] bars), [hearingMean] the mean
     * level that decided [Listening.hearing] when it changed on this frame, [began] where a note first heard on this frame
     * began on the run's clock ([Rules.onsetLagMs] taken off), null when none did.
     */
    class Step(
        val row: BeatFrame,
        val listening: Listening,
        val given: List<Given>,
        val done: Boolean,
        val silent: Boolean,
        val hearingMean: Double?,
        val began: Double? = null,
    )

    /**
     * A mark given to the step at [index] (or changed, to [StepMark.LONG]): [heard] the note heard for it, [offMs] how far
     * its start was from its time's, [soundedMs] how long it sounded, [cents] its pitch off the written note; each null
     * when not known.
     */
    data class Given(val index: Int, val mark: StepMark, val heard: Int?, val offMs: Double?, val soundedMs: Double?, val cents: Double?)

    private val tune = setup.tune
    private val timetable = setup.timetable
    private val pulse = timetable.pulse
    private val run = setup.run
    private val tracker = NoteOnsetTracker(setup.rules, setup.floor)
    private val hearingTracker = HearingTracker()

    /** The note slots, in order: the notes a heard note can be. */
    private val notes: List<Timed> = timetable.slots.filter { it.item is Sounding }

    /** The run's own clock: the frames' hops added up, in ms. */
    private var nowMs = 0.0

    /** Where on the run's clock the count-in's first click is heard; null until a click is measured. */
    private var anchorMs: Double? = null

    /** Where the clicks' time comes from. */
    var timing = Timing.NONE
        private set

    /** Where on the run's clock the count-in's first click is heard, by [timing]; null while nothing measured it (`flute.timing`). */
    val anchor: Double? get() = anchorMs

    /** The end of the last frame the tracker showed a note on; null before the first. */
    private var lastShownMs: Double? = null

    /** Frames since the tune's time ended. */
    private var framesFinishing = 0

    private val given = mutableMapOf<Int, StepMark>()

    /** What each step earned so far, by its index in the tune. */
    val marks: Map<Int, StepMark> get() = given

    /** The note heard in place of each step marked [StepMark.OTHER]. */
    val heardInstead: Map<Int, Int> get() = others.filterKeys { given[it] == StepMark.OTHER }

    /** [TuneCheck.isNote], at the run's [Rules.highCents]: whether a heard note is a written one. */
    private val check = TuneCheck(run.highCents)

    /**
     * A note the tracker heard: [midi] as it named it, locked at [lockHz], begun at [startMs] on the run's clock, [fresh]
     * after a gap or a stop [stopDrop] deep (null after a gap); [written], the note it was found to be (its index in the
     * tune), null for none; [sureMs] the end of the last frame it was shown on; [endMs] where its sound ended, null while
     * it sounds, [silenced] when it ended in silence (not at another note); [long] once it was too long.
     */
    private class Heard(val midi: Int, val lockHz: Double?, val startMs: Double, val fresh: Boolean, val stopDrop: Float?) {
        var written: Int? = null
        var sureMs = startMs
        var endMs: Double? = null
        var silenced = false
        var long = false

        /** The pitch of its last shown frames, in Hz: where it sounds now. */
        val recentHz = ArrayDeque<Double>()

        /** Cents off its written note of each frame it was shown on, and where it locked. */
        val readings = mutableListOf<Double>()
        var lockCents: Double? = null

        /** The level of every frame while it was the note heard: whether it faded before it stopped. */
        val levels = mutableListOf<Float>()

        /** The arrow beside its bubble, and the other side the last readings gave and how many in a row ([Rules.tuneFrames] move it). */
        var shown: Pitch? = null
        var pending: Pitch? = null
        var pendingCount = 0

        /** How far off its written pitch it sounds, in cents: the median of its readings, or where it locked while it has none. */
        fun cents(): Double? = readings.takeIf { it.isNotEmpty() }?.let(::median) ?: lockCents
    }

    /** When the line under the staff was last set, on the run's clock; it stays [Rules.lineBeats] beats or until the next. */
    private var lineMs = 0.0

    /** The note heard now; null in silence. */
    private var current: Heard? = null

    /** Each written note's heard note, by its index. */
    private val taken = mutableMapOf<Int, Heard>()

    /** The first other note begun in each written note's time, by its index. */
    private val others = mutableMapOf<Int, Int>()

    /** The written notes whose right note came after another note in their time: a correction, the faint star. */
    private val corrected = mutableSetOf<Int>()

    /** The written repeats a note held on stood for ([heldRepeat]), by their index. */
    private val heldFor = mutableMapOf<Int, Heard>()

    /** The newest frame's hop, for the detector's own delay. */
    private var hopMs = PitchFrame.DEFAULT_HOP_MS

    /** Where click 0 is heard by the clocks, kept apart from [anchorMs]: what a click found in the sound is numbered by. */
    private var clockAnchorMs: Double? = null

    /** The clocks' newest measures of where click 0 is heard; their median is [clockAnchorMs], so one wild measure moves nothing. */
    private val clockMeasures = ArrayDeque<Double>()

    /** Each click told, with where on the run's clock it was told (before it is heard): what a click found is numbered by with no clocks. */
    private val told = mutableListOf<Pair<Int, Double>>()

    /** The clicks found in the count-in's sound, on the run's clock. */
    private val found = mutableListOf<Double>()

    /** Where a note first heard on this frame began, for its [Step]; null when none did. */
    private var began: Double? = null

    /** True once the run has ended: after its last note's sound, or by itself after [Rules.silentBars] bars of nothing. */
    var isOver = false
        private set

    /** The room's own level as the tracker knows it now; the next run starts from it. */
    val floor: Float? get() = tracker.floor

    var listening: Listening = Listening(
        index = notes.firstOrNull()?.index,
        countIn = true,
        walk = timetable.placeAt(0)?.let(::walkOf),
    )
        private set

    /**
     * Click [click] of the metronome (the count-in's first is 0) is heard at [clockMs] on the frames' timeline, by the
     * clocks; null when they cannot say. Each is kept, with when it was told, to number a click found in the sound; one
     * with a time is a measure of where click 0 is heard, and the median of the newest [CLOCK_MEASURES] sets where the
     * clicks fall ([settle]).
     */
    fun onClick(click: Int, clockMs: Double?) {
        told += click to nowMs
        if (clockMs == null) return
        clockMeasures.addLast(clockMs - click * pulse.clickMs)
        while (clockMeasures.size > CLOCK_MEASURES) clockMeasures.removeFirst()
        clockAnchorMs = median(clockMeasures.toList())
        settle()
    }

    /**
     * A click was found in the count-in's sound at [atMs] on the run's clock, with the tick heard. While the clocks give
     * no time, clicks found a whole number of clicks apart, within a frame, set where the clicks fall ([Timing.SOUND]); a
     * stray one changes nothing. They are numbered by the click told last before them, else by the clicks they follow
     * from the run's start ([anchorOf]). The same click found
     * twice (its burst over two hops, or the attack beside it) is one click: what counts is how many clicks, each by its
     * find nearest the others'.
     */
    private fun heardClick(atMs: Double) {
        found += atMs
        settle()
    }

    /**
     * Where the clicks fall, from what is known now: by the clocks when there are any ([Timing.CLOCK]); else by clicks found
     * in the sound a whole number of clicks apart, the most of them ([Timing.SOUND]); else nothing yet. The clocks outrank
     * the sound (the final review of 2026-11-27 and that day's phone runs: at the user's volume the finder heard 12 to 20
     * sharp sounds in a count-in, the clicks among them only to within 40 ms, and room sounds a click apart set the beat
     * 40 to 250 ms off, while the clocks agreed within 20 ms run to run); the sound is for a Bluetooth speaker, whose clocks
     * are not trusted ([Setup.tickHeard] with no clock time).
     */
    private fun settle() {
        clockAnchorMs?.let { clock ->
            anchorMs = clock
            timing = Timing.CLOCK
            return
        }
        val sound = found.map { ref ->
            found.filter { abs(offBeat(it - ref)) <= hopMs }
                .groupBy { ((it - ref) / pulse.clickMs).roundToInt() }
                .map { (_, finds) -> finds.minBy { abs(offBeat(it - ref)) } }
        }.filter { it.size >= 2 }.maxByOrNull { it.size } ?: return
        anchorMs = anchorOf(sound)
        timing = Timing.SOUND
    }

    /**
     * Where click 0 is heard, by the clicks found in [group]: each numbered by the click told last before it (a click is
     * told as it is queued, before it is heard, and heard within a click), else by the clicks it follows from the run's
     * start (the final review: the microphone may open after click 0 was heard).
     */
    private fun anchorOf(group: List<Double>): Double {
        val ref = group.first()
        val number = told.lastOrNull { it.second <= ref + EPSILON }?.first ?: floor(ref / pulse.clickMs + EPSILON).toInt()
        return group.map { it - (number + ((it - ref) / pulse.clickMs).roundToInt()) * pulse.clickMs }.average()
    }

    /** How far [ms] lies off a whole number of clicks, either way. */
    private fun offBeat(ms: Double): Double = ms - (ms / pulse.clickMs).roundToInt() * pulse.clickMs

    fun onFrame(frame: PitchFrame): Step {
        began = null
        val fromMs = nowMs
        nowMs += frame.hopMs
        hopMs = frame.hopMs
        // A click is looked for only where one sounds: with the bell off nothing found in the sound is the tick.
        if (listening.countIn && setup.tickHeard) frame.clickAtMs?.let { heardClick(fromMs + it) }
        // Every frame is the child's as it came, a click in it too: the tracker is not fooled by the tick (the final review of
        // 2026-11-27 and its measures: frames under a click copied or skipped lost more note starts than they saved, and hid
        // a tongued repeat's stop).
        val wasSounding = tracker.sounding != null
        val result = tracker.onFrame(frame)
        val hearingMean = hear(frame.level, result.decision)
        val changes = mutableListOf<Given>()
        result.onset?.let { heardOnset(it, result, frame, wasSounding, changes) }
        current?.levels?.add(frame.level)
        if (result.decision == FrameDecision.SHOWN) {
            lastShownMs = nowMs
            current?.let { heard ->
                heard.sureMs = nowMs
                frame.frequency?.let { hz -> shown(heard, hz) }
                tooLong(heard, changes)
            }
        }
        // The sound stopped: the note heard ended a gap's frames after it was last shown (those frames still count).
        if (tracker.sounding == null) current?.let {
            it.silenced = true
            ended(it, minOf(nowMs, it.sureMs + tracker.rules.onsetGapFrames * frame.hopMs), changes)
        }
        val wasOver = isOver
        val clicks = clicksAt(nowMs)
        decideDue(changes)
        // A line stays until the next or for its beats.
        if (listening.remark != null && nowMs + EPSILON >= lineMs + run.lineBeats * pulse.clickMs) {
            listening = listening.copy(remark = null, wrong = null, tongued = false, faded = false)
        }
        if (listening.finishing && !isOver) {
            framesFinishing++
            // The last note's sound has ended (a child behind the beat may begin it after the tune's time), or it is long.
            val lastHeard = notes.lastOrNull()?.let { it.index in taken } ?: true
            if ((tracker.sounding == null && lastHeard) || framesFinishing >= run.finishFrames) isOver = true
        }
        val silent = !isOver && silentLongEnough(clicks)
        if (silent) isOver = true
        // The run's end decides every note whose time has begun; ended by itself after its last note, it may have a line.
        if (isOver && !wasOver) {
            notes.filter { it.start <= clicks + EPSILON && it.index !in given }.forEach { decide(it, changes) }
            if (!silent) often()?.let { listening = listening.copy(often = it, remark = null, wrong = null, tongued = false, faded = false) }
        }
        place(clicks)
        // An ended run hears nothing more: its screen keeps its line and no note heard (nor the screen awake for one).
        if (isOver) listening = listening.copy(heardNow = null, pitch = null)
        val row = BeatFrame(
            frame = frame, decision = result.decision, sounding = tracker.sounding, onset = result.onset, floor = tracker.floor,
            slot = timetable.slotAt(clicks)?.index, heardNow = listening.heardNow,
            advice = listening.advice, hearing = listening.hearing, given = changes.map { MarkChange(it.index, it.mark) },
        )
        return Step(row, listening, changes, done = isOver && !wasOver, silent = silent, hearingMean = hearingMean, began = began)
    }

    /**
     * A note began ([onset], as the tracker's [result] has it): it began [NoteOnsetTracker.Result.leadFrames] frames before
     * this one. With no gap after the note heard ([wasSounding]), a sound like it is that note going on ([goesOn]);
     * anything else ends it there and is a note of its own, found among the written notes ([match]).
     */
    private fun heardOnset(onset: NoteOnsetTracker.Onset, result: NoteOnsetTracker.Result, frame: PitchFrame, wasSounding: Boolean, changes: MutableList<Given>) {
        // Where the note began: the frame it was first counted from, less the detector's own lag (a note begins somewhere in
        // that frame, half of one on average, and its attack takes a little more), which is not the child's.
        val startMs = nowMs - (result.leadFrames + 1) * frame.hopMs - run.onsetLagMs
        val now = current
        if (now != null && wasSounding && goesOn(now, onset, result.lockHz, startMs)) return
        now?.let { ended(it, startMs, changes) }
        val heard = Heard(onset.midi, result.lockHz, startMs, onset.fresh, result.stopDrop)
        began = startMs
        current = heard
        match(heard)
        heard.written?.let { index ->
            heard.lockCents = result.lockHz?.let { TuneCheck.centsFrom(it, tune.midiAt(index)) }
            heard.shown = heard.lockCents?.let(::side) // the arrow starts where the note locked
        }
    }

    /**
     * [heard] was shown at [hz]: where it sounds now, and for a written note a reading of its pitch; the arrow follows the
     * median of the last readings over to another side once [Rules.tuneFrames] of them in a row gave that side
     * (so a wobble does not flicker).
     */
    private fun shown(heard: Heard, hz: Double) {
        heard.recentHz.addLast(hz)
        while (heard.recentHz.size > ListenRules.SMOOTHING_WINDOW) heard.recentHz.removeFirst()
        val written = heard.written ?: return
        heard.readings += TuneCheck.centsFrom(hz, tune.midiAt(written))
        val now = side(median(heard.readings.takeLast(ListenRules.SMOOTHING_WINDOW)))
        when {
            now == heard.shown -> heard.pendingCount = 0
            now == heard.pending && heard.pendingCount > 0 -> heard.pendingCount++
            else -> {
                heard.pending = now
                heard.pendingCount = 1
            }
        }
        if (heard.pendingCount >= run.tuneFrames) {
            heard.shown = now
            heard.pendingCount = 0
        }
    }

    /** Which way [cents] off the written pitch is, beyond [Rules.tuneCents]; null in tune. */
    private fun side(cents: Double): Pitch? = when {
        cents > run.tuneCents -> Pitch.HIGH
        cents < -run.tuneCents -> Pitch.LOW
        else -> null
    }

    /**
     * Rule 2 of Task 4: [heard], still sounding, ran [Rules.longSlack] half beats past both its time's end and its own
     * written length from where it began ([isTooLong]): its note's mark becomes ✋ now, once (a note not yet marked is
     * marked so); never the tune's last note, nor a note whose next is a written repeat it may stand for.
     */
    private fun tooLong(heard: Heard, changes: MutableList<Given>) {
        val index = heard.written ?: return
        if (heard.long) return
        val note = notes.first { it.index == index }
        if (!isTooLong(note, heard)) return
        heard.long = true
        if (index !in given) return decide(note, changes)
        if (given[index] == StepMark.LONG) return
        given[index] = StepMark.LONG
        changes += given(note, heard, StepMark.LONG)
        speak(index, StepMark.LONG, heard)
    }

    /** Whether [heard] has sounded too long for [note] (see [tooLong]). */
    private fun isTooLong(note: Timed, heard: Heard): Boolean {
        if (note === notes.last()) return false
        val next = timetable.slots.getOrNull(timetable.slots.indexOf(note) + 1)
        if (next?.item is Sounding && TuneCheck.samePitchClass(tune.midiAt(next.index), tune.midiAt(note.index))) return false
        val ends = maxOf(msOf(note.end), heard.startMs + (note.end - note.start) * pulse.clickMs)
        return heard.sureMs > ends + run.longSlack * pulse.halfBeatMs + EPSILON
    }

    /**
     * Rule 2 of the spec's "What a note earns": a heard note is the written note of its own pitch ([TuneCheck.isNote]) not
     * yet taken among [candidates], the nearest start winning; none of them, it is another note for the note in whose
     * time it began (never for a rest's, nor in the count-in). The right note after another in its time is a correction.
     */
    private fun match(heard: Heard) {
        val at = clicksAt(heard.startMs)
        val note = nearest(heard.midi, heard.lockHz, at)
        if (note != null) {
            taken[note.index]?.let(::release) // a note taken early gives way to one begun nearer its time
            heard.written = note.index
            taken[note.index] = heard
            if (note.index in others) corrected += note.index
            return
        }
        val slot = timeOf(at) ?: return
        if (slot.item is Sounding && isOpen(slot.index)) others.putIfAbsent(slot.index, heard.midi)
    }

    /**
     * The slot whose time a note begun [at] clicks began in: the one whose start lies within the on-time window of [at],
     * as a right note there would be on time for it (a frame's 43 ms must not put a note played on the beat in the time
     * before), else the one [at] falls in; null in the count-in and after the tune.
     */
    private fun timeOf(at: Double): Timed? {
        val window = onTimeMs() / pulse.clickMs
        return timetable.slots.filter { abs(it.start - at) <= window }.minByOrNull { abs(it.start - at) } ?: timetable.slotAt(at)
    }

    /**
     * The written note among [candidates] for a note begun [at] clicks that [midi] (locked at [lockHz]) is, neither marked nor
     * taken, or taken by a note begun early that this one began nearer to ([takesOver]); the nearest start wins.
     */
    private fun nearest(midi: Int, lockHz: Double?, at: Double): Timed? =
        candidates(at).filter { (isOpen(it.index) || takesOver(it, at)) && check.isNote(midi, lockHz, tune.midiAt(it.index)) }
            .minByOrNull { abs(it.start - at) }

    /**
     * Whether a note begun [at] clicks takes [note] from the note heard early that took it, its mark not yet given: it began
     * nearer [note]'s time (the user's word on the final review of 2026-11-27: "Wait for its own time").
     */
    private fun takesOver(note: Timed, at: Double): Boolean {
        if (note.index in given) return false
        val early = taken[note.index] ?: return false
        return isEarly(note, early) && abs(note.start - at) + EPSILON < abs(note.start - clicksAt(early.startMs))
    }

    /** Whether [heard] began before [note]'s on-time window opened. */
    private fun isEarly(note: Timed, heard: Heard): Boolean = heard.startMs + EPSILON < msOf(note.start) - onTimeMs()

    /**
     * [early] gave its note to a note begun nearer the note's time: it is no written note now, and another note for the note
     * in whose time it began, if any (none in the count-in: a first note tooted there is nothing).
     */
    private fun release(early: Heard) {
        val index = early.written ?: return
        taken.remove(index)
        early.written = null
        val slot = timeOf(clicksAt(early.startMs)) ?: return
        if (slot.item is Sounding && slot.index != index && isOpen(slot.index)) others.putIfAbsent(slot.index, early.midi)
    }

    /**
     * The written notes a note begun [at] clicks can be: the note in whose time it began and the notes before and after
     * it (in a rest, the notes either side of it), and every note whose start is within a beat of [at]. In the count-in,
     * only the last (the first note, come early).
     */
    private fun candidates(at: Double): List<Timed> {
        val near = notes.filter { abs(it.start - at) <= run.neighbourBeats + EPSILON }
        val first = timetable.slots.firstOrNull() ?: return near
        if (at < first.start) return near
        val before = notes.indexOfLast { it.start <= at + EPSILON }
        val inside = notes.getOrNull(before)?.let { at < it.end } == true
        val around = if (inside) listOf(before - 1, before, before + 1) else listOf(before, before + 1)
        return (around.mapNotNull(notes::getOrNull) + near).distinct()
    }

    /** Whether the written note at [index] is neither taken by a heard note nor marked. */
    private fun isOpen(index: Int): Boolean = index !in taken && index !in given

    /**
     * Whether a note begun with no gap after [now] ([onset], locked at [lockHz], from [startMs]) is [now] going on: a sound
     * like it (its letter in any octave, or its written note blown high) is, unless it is the right letter for a written
     * note not yet taken whose time has come (no earlier than the on-time window before it): a written repeat played
     * again, or the next note, when it did not lock where [now] sounded (the note blown high popping).
     */
    private fun goesOn(now: Heard, onset: NoteOnsetTracker.Onset, lockHz: Double?, startMs: Double): Boolean {
        val written = now.written?.let(tune::midiAt)
        val alike = TuneCheck.samePitchClass(onset.midi, now.midi) || (written != null && check.isNote(onset.midi, lockHz, written))
        if (!alike) return false
        val at = clicksAt(startMs)
        // No written note it can be: a note of the tune goes on; a wrong note goes on unless the tongue started it again (each
        // time is another note for the step it falls in, never "not heard": Task 12's finding, 2026-11-27).
        val next = nearest(onset.midi, lockHz, at) ?: return now.written != null || !onset.fresh
        if (at < next.start - onTimeMs() / pulse.clickMs) return true
        if (written == null) return false
        val repeat = TuneCheck.samePitchClass(tune.midiAt(next.index), written)
        return !repeat && soundsAt(now, lockHz)
    }

    /** Whether [hz] lies within [ListenRules.LOCK_CENTS] of where [heard] sounds now, in the nearest octave. */
    private fun soundsAt(heard: Heard, hz: Double?): Boolean {
        if (hz == null || heard.recentHz.isEmpty()) return false
        val semitones = NoteMath.exactMidi(hz) - NoteMath.exactMidi(heard.recentHz.sorted()[heard.recentHz.size / 2])
        return abs(semitones - 12 * (semitones / 12).roundToLong()) * 100 <= ListenRules.LOCK_CENTS
    }

    /** [heard]'s sound ended at [atMs]: its written note is decided now. */
    private fun ended(heard: Heard, atMs: Double, changes: MutableList<Given>) {
        heard.endMs = atMs
        if (current === heard) current = null
        val index = heard.written?.takeIf { it !in given } ?: return
        val note = notes.first { it.index == index }
        // A note heard early for its written note waits for that note's own time, where one begun nearer may yet take it.
        if (isEarly(note, heard) && nowMs + EPSILON < msOf(note.start) + onTimeMs()) return
        decide(note, changes)
    }

    /**
     * Rule 5: a written note with no heard note is decided at its deadline, the sooner of a beat after its time and the
     * end of the next slot's time, and the frames the detector takes to name a note after it began.
     */
    private fun decideDue(changes: MutableList<Given>) {
        val delayMs = (tracker.rules.lockFrames + 1) * hopMs
        for (note in notes) {
            if (note.index in given) continue
            // A note taken early whose sound has ended is decided when its own on-time window has closed.
            val due = if (taken[note.index]?.endMs != null) msOf(note.start) + onTimeMs() else msOf(deadline(note))
            if (nowMs + EPSILON >= due + delayMs) decide(note, changes)
        }
    }

    /** The sooner of a beat after [note]'s time and the end of the slot after it. */
    private fun deadline(note: Timed): Double {
        val next = timetable.slots.getOrNull(timetable.slots.indexOf(note) + 1)
        return minOf(note.end + 1.0, next?.end ?: Double.POSITIVE_INFINITY)
    }

    /**
     * [note] gets its mark: with a heard note, how it was timed (a correction is the faint star and never early or late);
     * with none, the faint star for a repeat held on ([heldRepeat]), else another note when one began in its time, else
     * nothing.
     */
    private fun decide(note: Timed, changes: MutableList<Given>) {
        val index = note.index
        val heard = taken[index]
        val mark = when {
            heard != null -> heardMark(note, heard)
            heldRepeat(note) -> StepMark.RETRY
            index in others -> StepMark.OTHER
            else -> StepMark.NOTHING
        }
        given[index] = mark
        changes += if (heard != null) given(note, heard, mark) else Given(index, mark, heldFor[index]?.midi ?: others[index], null, null, null)
        speak(index, mark, heard)
    }

    /**
     * What the right note [heard] for [note] earns, the strongest first (the spec's order): ⏳ or ✋, then ⬅️ or ➡️ (never for
     * a correction), then ✂️, then ⬆️ or ⬇️, then the faint star for a correction, else the star.
     */
    private fun heardMark(note: Timed, heard: Heard): StepMark {
        val corrects = note.index in corrected
        return when {
            isTooShort(note, heard) -> StepMark.SHORT
            heard.long || isTooLong(note, heard) -> StepMark.LONG
            else -> timeMark(offMs(note, heard).takeUnless { corrects })
                ?: StepMark.TONGUED.takeIf { isTongued(note, heard, corrects) }
                ?: pitchMark(heard)
                ?: if (corrects) StepMark.RETRY else StepMark.FIRST_TRY
        }
    }

    /**
     * Rule 1 (with the ledger's ruling): [heard] ended more than [Rules.lengthSlack] half beats before [note]'s time ends,
     * and sounded less than a note of its length needs (its length less the slack, at most [Rules.maxNeedMs]).
     */
    private fun isTooShort(note: Timed, heard: Heard): Boolean {
        val end = heard.endMs ?: return false
        val halfBeats = (note.end - note.start) * pulse.click.halfBeats
        val needMs = minOf(maxOf(0.0, halfBeats - run.lengthSlack) * pulse.halfBeatMs, run.maxNeedMs)
        return end + EPSILON < msOf(note.end) - run.lengthSlack * pulse.halfBeatMs && end - heard.startMs + EPSILON < needMs
    }

    /**
     * Rule 4: [note] is written joined to a note of another letter and [heard] began fresh, after a gap or after a stop at
     * least [Rules.slurStopDrop] deep; never as a correction, nor after another note or nothing.
     */
    private fun isTongued(note: Timed, heard: Heard, corrects: Boolean): Boolean {
        if (corrects || !HeardAsOne.fromOtherLetter(tune, note.index) || !heard.fresh) return false
        if (heard.stopDrop != null && heard.stopDrop < run.slurStopDrop) return false
        val before = given[note.index - 1]
        return before != StepMark.OTHER && before != StepMark.NOTHING
    }

    /** Rule 3: the median of [heard]'s readings, once it has [Rules.tuneFrames] of them, beyond [Rules.tuneCents]. */
    private fun pitchMark(heard: Heard): StepMark? = heard.readings.takeIf { it.size >= run.tuneFrames }?.let { side(median(it))?.mark }

    /** How far [heard] began from [note]'s time, in ms; null when the clicks' time is not measured. */
    private fun offMs(note: Timed, heard: Heard): Double? = (heard.startMs - msOf(note.start)).takeIf { timing != Timing.NONE }

    /** The record of [mark] given to [note] for its right note [heard]. */
    private fun given(note: Timed, heard: Heard, mark: StepMark): Given =
        Given(note.index, mark, heard.midi, offMs(note, heard), (heard.endMs ?: heard.sureMs) - heard.startMs, heard.cents())

    /**
     * The line under the staff after [mark] was given to the step at [index]: a remark stays until the next one or for
     * [Rules.lineBeats] beats, with the fingering's wrong note after another note and the out-of-air guess after a note
     * that faded as it stopped too early ([Rules.fadeRatio]); a star leaves the line as it is.
     */
    private fun speak(index: Int, mark: StepMark, heard: Heard?) {
        if (mark == StepMark.FIRST_TRY || mark == StepMark.RETRY) return
        lineMs = nowMs
        listening = listening.copy(
            remark = mark,
            wrong = others[index]?.takeIf { mark == StepMark.OTHER }?.let { WrongNote(index, it) },
            tongued = mark == StepMark.TONGUED,
            faded = mark == StepMark.SHORT && heard != null && heard.silenced && faded(heard.levels),
        )
    }

    /**
     * Whether a note that went through [levels] faded away before it stopped: its last [FADE_FRAMES] frames before the
     * gap fell under [Rules.fadeRatio] of its own level, the median of the frames before them.
     */
    private fun faded(levels: List<Float>): Boolean {
        val gap = tracker.rules.onsetGapFrames
        val own = levels.dropLast(gap + FADE_FRAMES)
        if (own.size < FADE_FRAMES) return false
        val end = levels.dropLast(gap).takeLast(FADE_FRAMES).average()
        return end < run.fadeRatio * own.sorted()[own.size / 2]
    }

    /**
     * Rule 7: the ended run's one line, the first of missed (another note and nothing together), late and early whose
     * marks are at least [Rules.oftenMin] and [Rules.oftenShare] of the tune's notes; null when none is.
     */
    private fun often(): Often? = listOf(
        Often.MISSED to given.values.count { it == StepMark.OTHER || it == StepMark.NOTHING },
        Often.LATE to given.values.count { it == StepMark.LATE },
        Often.EARLY to given.values.count { it == StepMark.EARLY },
    ).firstOrNull { (_, count) -> count >= run.oftenMin && count + EPSILON >= run.oftenShare * notes.size }?.first

    /** Rule 3: [offMs] before or after the note's time beyond the on-time window is early or late; null on time, or not measured. */
    private fun timeMark(offMs: Double?): StepMark? = when {
        offMs == null -> null
        offMs < -onTimeMs() -> StepMark.EARLY
        offMs > onTimeMs() -> StepMark.LATE
        else -> null
    }

    /** How far either side of a note's time its start may be and be on time. */
    private fun onTimeMs(): Double = maxOf(run.onTimeBeats * pulse.clickMs, run.onTimeMinMs)

    /**
     * Rule 6: [note] is a written repeat of the slot before it and has no note of its own, and that slot's note (heard, or
     * itself a held repeat) sounded on through [Rules.repeatHeldBeats] of [note]'s time: the phone heard one note.
     */
    private fun heldRepeat(note: Timed): Boolean {
        val before = timetable.slots.getOrNull(timetable.slots.indexOf(note) - 1)?.takeIf { it.item is Sounding } ?: return false
        if (!TuneCheck.samePitchClass(tune.midiAt(before.index), tune.midiAt(note.index))) return false
        val held = taken[before.index] ?: heldFor[before.index] ?: return false
        if (held.sureMs + EPSILON < msOf(note.start + run.repeatHeldBeats)) return false
        heldFor[note.index] = held
        return true
    }

    /** Where [clicks] into the tune's first bar is heard on the run's clock. */
    private fun msOf(clicks: Double): Double = (anchorMs ?: 0.0) + timetable.msAt(clicks)

    /** Where the run's time is [clicks] into the tune: the animal's place, the note whose time it is, and the tune's end. */
    private fun place(clicks: Double) {
        val first = timetable.slots.firstOrNull()
        val click = floor(clicks + timetable.countIn + EPSILON).toInt()
        val walk = timetable.placeAt(click)?.let(::walkOf) ?: listening.walk
        val heard = current
        val sounding = tracker.sounding
        val written = heard?.written?.let(tune::midiAt)
        listening = listening.copy(
            index = noteAt(clicks),
            countIn = first != null && clicks < first.start,
            walk = walk,
            // The note heard now; the right note blown off its pitch shows its written letter, never its neighbour's.
            heardNow = if (sounding != null && written != null && !TuneCheck.samePitchClass(sounding, written)) written else sounding,
            pitch = heard?.takeIf { sounding != null && written != null }?.shown,
            finishing = listening.finishing || clicks >= (timetable.slots.lastOrNull()?.end ?: 0.0),
        )
    }

    /** The note whose time [clicks] is: through the count-in the first, in a rest the one before it (the first when none is), after the tune the last. */
    private fun noteAt(clicks: Double): Int? {
        val slot = timetable.slotAt(clicks)
        return when {
            slot?.item is Sounding -> slot.index
            else -> notes.lastOrNull { it.start <= clicks }?.index ?: notes.firstOrNull()?.index
        }
    }

    /**
     * Whether [Rules.silentBars] bars have passed with no note shown, counted from the later of the count-in's end and the
     * last frame a note was shown on (the spec's "nothing heard for two bars").
     */
    private fun silentLongEnough(clicks: Double): Boolean {
        val first = timetable.slots.firstOrNull() ?: return false
        if (clicks < first.start) return false
        val countInEndMs = (anchorMs ?: 0.0) + timetable.msAt(first.start)
        val since = maxOf(countInEndMs, lastShownMs ?: countInEndMs)
        // A written rest is not the child's silence (the final review of 2026-11-27: a rest of two bars ended the run).
        val restMs = timetable.slots.filter { it.item is Silence }
            .sumOf { maxOf(0.0, minOf(nowMs, msOf(it.end)) - maxOf(since, msOf(it.start))) }
        return nowMs - since - restMs + EPSILON >= run.silentBars * pulse.timeSignature.beatsPerBar * pulse.clickMs
    }

    /** The run's clock at [ms] in clicks into the tune's first bar (negative through the count-in). */
    private fun clicksAt(ms: Double): Double = (ms - (anchorMs ?: 0.0)) / pulse.clickMs - timetable.countIn

    /**
     * What the microphone makes of sound that yields no note ([Listening.hearing]), after this frame at [level]; the
     * mean level that decided it when it changed on this frame, else null.
     */
    private fun hear(level: Float, decision: FrameDecision): Double? {
        val hearing = hearingTracker.onFrame(level, decision)
        if (hearing == listening.hearing) return null
        listening = listening.copy(hearing = hearing)
        return hearingTracker.decidingMean
    }

    /** The run's place as the screen's walk: a rest is walked, a note stood on; the beat leads, so nothing is waited on. */
    private fun walkOf(place: Place): Walk =
        Walk(place.index, place.at)

    companion object {
        /** On time is within a quarter of a beat either side of a note's time... */
        const val ON_TIME_BEATS = 0.25

        /** ...and never tighter than this, in ms (a frame is 43 ms). */
        const val ON_TIME_MIN_MS = 120.0

        /** Half beats before its time ends a note may end and still be long enough: three quarters of a beat (as before the beat). */
        const val LENGTH_SLACK = 1.5

        /** The longest a note need ever sound, in ms (as before the beat). */
        const val MAX_NEED_MS = 3000.0

        /** Half beats past its time's end a note may sound before it is too long (as before the beat). */
        const val LONG_SLACK = 1.5

        /** Cents off its written pitch a note may sound and still be in tune (as before the beat). */
        const val TUNE_CENTS = 25.0

        /** Readings in a row on another side that move the pitch arrow there (as before the beat). */
        const val TUNE_FRAMES = 3

        /** How deep the stop before a note written joined must fall to be the tongue (as before the beat). */
        const val SLUR_STOP_DROP = 0.25f

        /** The share of its own level a note's last frames fall under when it faded away (as before the beat). */
        const val FADE_RATIO = 0.85f

        /** Beats a line stays when no other remark comes. */
        const val LINE_BEATS = 4

        /** Bars with nothing heard after which the run ends by itself. */
        const val SILENT_BARS = 2

        /** The share of the tune's notes, and the fewest notes, the ended run's line speaks from. */
        const val OFTEN_SHARE = 1.0 / 3
        const val OFTEN_MIN = 3

        /** Frames after the tune's time ends after which the run ends though the last note still sounds (as before the beat). */
        const val FINISH_FRAMES = 35

        /** Beats either side of where a note began within which a written note of its pitch may be the one it is (rule 2). */
        const val NEIGHBOUR_BEATS = 1.0

        /** Beats of a written repeat's time the note before it must sound on through for the phone to have heard one note (rule 6). */
        const val REPEAT_HELD_BEATS = 0.25

        /**
         * How late the detector places a note's start, in ms: where in its first frame it begins (half a frame on average) and
         * its attack. Measured through the real path on 2026-11-27 (the final review), the mean of eight starts: 23 to 28 ms
         * at 80 to 160 a minute with no tick (35 at 200), 17 to 26 with a tick at the flute's level, 28 to 36 with one at four
         * times it (a frame more now and then); one start 0 to 56. It changes only from recorded sessions.
         */
        const val ONSET_LAG_MS = 25.0



        /** The frames at a note's end the fade is judged on, and the fewest of its own before them to judge against. */
        private const val FADE_FRAMES = 3

        /** Room for the sum of frame lengths to miss an exact click by a rounding error. */
        private const val EPSILON = 1e-6

        /** How many of the clocks' newest measures of the beat [clockAnchorMs] is the median of. */
        private const val CLOCK_MEASURES = 8
    }
}

/** The median of [values], the mean of the middle two for an even count. */
private fun median(values: List<Double>): Double {
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
}

/** A frame of a beat run as a session keeps it: the frame, what the tracker made of it and what the run did after it. */
data class BeatFrame(
    val frame: PitchFrame,
    val decision: FrameDecision,
    val sounding: Int?,
    val onset: NoteOnsetTracker.Onset?,
    val floor: Float?,
    val slot: Int?,
    val heardNow: Int?,
    val advice: TunerAdvice,
    val hearing: Hearing,
    val given: List<MarkChange>,
)
