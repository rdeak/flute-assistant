// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.listen.Fade
import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.HearingTracker
import hr.bertlab.fluteassistant.domain.listen.ListenRules
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.RuleTable
import hr.bertlab.fluteassistant.domain.listen.SmoothingWindow
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.listen.countRule
import hr.bertlab.fluteassistant.domain.listen.levelRule
import hr.bertlab.fluteassistant.domain.listen.numberRule
import hr.bertlab.fluteassistant.domain.perform.Timed
import hr.bertlab.fluteassistant.domain.perform.TimedHold
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * "Your turn" on the beat (since 2026-11-27, spec `docs/superpowers/specs/2026-11-27-flute-listen-on-the-beat-design.md`):
 * the tune runs at the knob's speed after a bar's count-in and never waits, and each note is asked what sounded in its
 * time ([Setup.timetable]). Fed two things: the microphone's frames ([onFrame]) and the metronome's clicks ([onClick]).
 *
 * The run's time is the sum of its frames' hops, so the app, a test and a replay of a session hear a run alike. When a
 * click is heard on that timeline is measured, not assumed ([timing], and with the clocks [tickLagMs]); with no measure the count-in's first click is
 * taken to be heard at the run's start, and no note is marked early or late. Plain Kotlin, no clock.
 */
class BeatRun private constructor(val setup: Setup, listensFiner: Boolean) {

    constructor(setup: Setup) : this(setup, listensFiner = true)

    /**
     * Everything a run runs under; the view model gives the same value to the run and to the recorder. [tickHeard]: the
     * run's tick sounds (the bell on), so a click found in the run's sound may be the tick's; off, none is. [tickLagMs]:
     * how long after the clocks' time this phone's microphone hears the tick, as an earlier run measured it
     * ([BeatRun.heardLagMs]); null when none has. It is the run's only once its own count-in hears the tick there.
     *
     * [part]: the steps of [tune] the run is over (since 2026-12-16, stage 2 of the chosen part, plan Task 9: Listen to me
     * with a part chosen), null for the whole tune. [timetable] is then the part's own (`Timetable.ofPart`, its own holds),
     * which alone says which steps are judged, so the run marks the part's steps only, counts its ended line from them and
     * ends after the part's last note (or two silent bars). [tune] stays the whole line, at its own indexes: the part says
     * only where it is cut, so a note joined on after the part lends the part's last note no mark of its own, and the part's
     * first note, which Play strikes, is never ✂️.
     */
    data class Setup(
        val tune: List<LineItem>,
        val timetable: Timetable,
        val rules: NoteOnsetTracker.Rules = NoteOnsetTracker.Rules(),
        val floor: Float? = null,
        val run: Rules = Rules(),
        val tickHeard: Boolean = true,
        val tickLagMs: Double? = null,
        val part: IntRange? = null,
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
        val fadeRatio: Float = Fade.RATIO,
        val lineBeats: Int = LINE_BEATS,
        val silentBars: Int = SILENT_BARS,
        val oftenShare: Double = OFTEN_SHARE,
        val oftenMin: Int = OFTEN_MIN,
        val finishFrames: Int = FINISH_FRAMES,
        val neighbourBeats: Double = NEIGHBOUR_BEATS,
        val repeatHeldBeats: Double = REPEAT_HELD_BEATS,
        val onsetLagMs: Double = ONSET_LAG_MS,
        val tickLagClicks: Int = TICK_LAG_CLICKS,
        val fineLock: Int = FINE_LOCK,
    ) {
        /** Name and value of every rule, in the order a session's `session.rules` line has them after the tracker's. */
        fun fields(): List<Pair<String, String>> = TABLE.fields(this)

        /** These rules with the one named [name] set to [value] (rounded for a count); an unknown name is refused. */
        fun with(name: String, value: Double): Rules = TABLE.with(this, name, value)

        /** These rules for the finer listening, its frames [factor] times as many a second: the counts of frames times [factor], and no finer listening of its own. */
        fun finer(factor: Int): Rules = copy(tuneFrames = tuneFrames * factor, finishFrames = finishFrames * factor, fineLock = 0)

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
                countRule("tickLagClicks", { it.tickLagClicks }) { r, v -> r.copy(tickLagClicks = v) },
                countRule("fineLock", { it.fineLock }) { r, v -> r.copy(fineLock = v) },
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

    /**
     * The finer listening beside this one (since 2026-12-02): a run of its own over the same tune on the frames' finer
     * frames ([PitchFrame.finer], four to a hop), [Rules.fineLock] of them to agree for a note (64 ms of agreeing sound,
     * where three of this run's frames are 128). It speaks only where this run has nothing ([decide], [endedByFiner]);
     * null for the finer run itself and with the rule at 0. A note is named after three frames in a row agree and a frame
     * reads 43 ms on its own, so a note under 175 ms seldom is: two in three of all tunes' went unheard, and with these
     * one in a hundred. Listening finer to everything was measured too and turned down: on a real flute it hears a
     * note's attack, a semitone sharp before it settles, as a note of its own (twice the stray notes on the recorded
     * runs). So today's listening stays for all it hears.
     */
    private val finer: BeatRun? = if (listensFiner && setup.run.fineLock > 0) {
        BeatRun(setup.copy(rules = setup.rules.finer(FINER_FRAMES, setup.run.fineLock), run = setup.run.finer(FINER_FRAMES)), listensFiner = false)
    } else {
        null
    }

    /** The note slots, in order: the notes a heard note can be; [noteOf], each by its index in the tune. */
    private val notes: List<Timed> = timetable.slots.filter { it.item is Sounding }
    private val noteOf: Map<Int, Timed> = notes.associateBy { it.index }

    /** Where each slot stands among the timetable's, by its index in the tune: what finds the slot [beside] it. */
    private val slotPlace: Map<Int, Int> = timetable.slots.withIndex().associate { (at, slot) -> slot.index to at }

    /** The written rests: their time is not the child's silence ([silentLongEnough]). */
    private val rests: List<Timed> = timetable.slots.filter { it.item is Silence }

    /** The holds on notes: a rest's hold is in the rest's time, which is never the child's silence. Found once, read every frame. */
    private val noteHolds: List<TimedHold> = timetable.holds.filter { hold -> rests.none { hold.within(it.start, it.end) } }

    /** The run's own clock: the frames' hops added up, in ms. */
    var nowMs = 0.0
        private set

    /**
     * Where on the run's clock the count-in's first click is heard, by [timing] (with the clocks: where they put it and
     * [tickLagMs] after); null until a click is measured (`flute.timing`).
     */
    var anchorMs: Double? = null
        private set

    /** Where the clicks' time comes from. */
    var timing = Timing.NONE
        private set

    /**
     * How long after the clocks' time the microphone hears the tick, in ms, by this run's count-in: measured there from
     * [Rules.tickLagClicks] clicks ([lagOf]), or what an earlier run measured on this phone ([Setup.tickLagMs]) once
     * [TICK_LAG_CONFIRM_CLICKS] of the count-in's clicks are found there ([confirmed]). Null with neither, and always
     * with the bell off or the measure turned off: the beat is then where the clocks put it. A tick that is on and not
     * in the sound (the phone's volume at nothing, headphones) moves nothing: the player goes by the screen then, which
     * shows the clocks' beat (two such recorded runs, all stars, would have had half of them early).
     */
    var tickLagMs: Double? = null
        private set

    /**
     * What this run's own sound says of it, by every click found from its start to now, the count-in's and those between
     * the child's notes: for the next run on this phone ([Setup.tickLagMs]). Null when too few clicks were heard alike,
     * and with no clocks. The count-in's first click sounds while the microphone opens and is never in the sound, so a
     * count-in of four has three clicks to measure by and one of three has two, and a sharp sound of the room can hide
     * one: of the 14 recorded runs with the tick on, the count-in alone measured in four.
     */
    val heardLagMs: Double? get() = clockAnchorMs?.let { lagOf(it, everyFind) }

    /** The end of the last frame the tracker showed a note on; null before the first. */
    private var lastShownMs: Double? = null

    /** Frames since the tune's time ended. */
    private var framesFinishing = 0

    private val given = mutableMapOf<Int, StepMark>()

    /** The newest record of each step's mark, as its [Step] gave it: what the run this one listens finer for takes over ([decide]). */
    private val records = mutableMapOf<Int, Given>()

    /** What each step earned so far, by its index in the tune. */
    val marks: Map<Int, StepMark> get() = given

    /** The note heard in place of each step marked [StepMark.OTHER]. */
    val heardInstead: Map<Int, Int> get() = others.filterKeys { given[it] == StepMark.OTHER }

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
        val recent = SmoothingWindow()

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

    /**
     * The holds the child cut short, each by the heard note that began the note after one before its time ([cutShort]): the
     * child's time runs that far ahead of the tick's from it on ([heardAt]), until the child is back on the tick
     * ([backOnTick]). Empty with no hold.
     */
    private val cuts = mutableListOf<Cut>()

    /** [heard] cut a hold short by [ms]; the child's time ran ahead until [untilMs], when a start was back on the tick. */
    private class Cut(val heard: Heard, val ms: Double) {
        var untilMs = Double.POSITIVE_INFINITY
    }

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

    /** Every click found in the run's sound with the tick heard, the count-in's and after it: what [heardLagMs] measures by. */
    private val everyFind = mutableListOf<Double>()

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
        clockMeasures.addLast(clockMs - clickMs(click))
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
            // Measured while the count-in lasts and kept from then on: the clocks go on saying where the clicks are, and
            // the tick is heard that long after.
            if (listening.countIn) tickLagMs = lagOf(clock, found) ?: confirmed(clock) ?: tickLagMs
            anchorMs = clock + (tickLagMs ?: 0.0)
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
     * How long after the clocks' time the microphone hears the tick, by the clicks found in the sound ([finds], on the
     * run's clock), the clocks putting click 0 at [clock]: the time after its click that the finds of the most clicks
     * share, to within [TICK_LAG_SPREAD_MS], when those are at least [Rules.tickLagClicks] clicks; null with no such
     * agreement. A phone's clocks say when a click leaves and when a sample came, each to a
     * constant of its own, and the two do not cancel: on the phone the app is tested on the tick is found 68 to 71 ms
     * after the clocks' time, run after run, a click to a millisecond (2026-12-01 and 2026-12-02; 23 ms of it are the
     * microphone's own processing), so a child playing on the tick was read that late. The tick itself says how late,
     * on any phone. Only a time a phone can be late by counts ([TICK_LAG_MIN_MS] to [TICK_LAG_MAX_MS]): the room's
     * sounds a click apart elsewhere are not the tick ([settle]). A click found twice is one click.
     */
    private fun lagOf(clock: Double, finds: List<Double>): Double? {
        val need = run.tickLagClicks
        if (need <= 0) return null
        val heard = afterClicks(clock, finds)
        val alike = heard.map { (_, lag) -> heard.filter { it.second >= lag && it.second <= lag + TICK_LAG_SPREAD_MS }.distinctBy { it.first } }
            .maxByOrNull { it.size } ?: return null
        return if (alike.size >= need) median(alike.map { it.second }) else null
    }

    /**
     * What an earlier run measured ([Setup.tickLagMs]), as this run's count-in hears it: where [TICK_LAG_CONFIRM_CLICKS]
     * of its clicks are found within [TICK_LAG_SPREAD_MS] of that time after the clocks'; null when they are not, or no
     * run measured. The count-in's first click is never in the sound and a sharp sound can hide another, so a count-in
     * seldom has the three clicks a measure of its own takes (a bar of three never), but two there say the tick is heard,
     * and there: of the 10 recorded runs whose count-in held the tick, 9 had two (4 of them a bar of three), and of the 4
     * whose count-in did not, none had a find within 30 ms of it.
     */
    private fun confirmed(clock: Double): Double? {
        val before = setup.tickLagMs?.takeIf { run.tickLagClicks > 0 } ?: return null
        val there = afterClicks(clock, found).filter { abs(it.second - before) <= TICK_LAG_SPREAD_MS }.distinctBy { it.first }
        return if (there.size >= TICK_LAG_CONFIRM_CLICKS) median(there.map { it.second }) else null
    }

    /** Each of [finds] with its click by the clocks (click 0 at [clock]) and how long after that click it is, where a phone can be that late. */
    private fun afterClicks(clock: Double, finds: List<Double>): List<Pair<Int, Double>> = finds.map { at ->
        val click = timetable.clickBefore(at - clock - TICK_LAG_MIN_MS)
        click to at - clock - clickMs(click)
    }.filter { it.second <= TICK_LAG_MAX_MS }

    /**
     * When click [click] of the run comes (the count-in's first is 0), in ms after the first: a click's time each, after
     * every hold before it, as the tick waits through each (since 2026-12-10).
     */
    private fun clickMs(click: Int): Double = timetable.msAt((click - timetable.countIn).toDouble())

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
        // A click is looked for only where one sounds: with the bell off nothing found in the sound is the tick. The
        // count-in's set the beat; all of them say how late this phone hears its tick, for the next run.
        if (setup.tickHeard) frame.clickAtMs?.let {
            everyFind += fromMs + it
            if (listening.countIn) heardClick(fromMs + it)
        }
        // The finer listening hears the hop first, on this run's beat: what it made of a note is known when this run decides.
        finer?.let { fine ->
            fine.follow(anchorMs, timing)
            frame.finer?.forEach(fine::onFrame)
        }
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
        val holding = holdingAt(nowMs)
        decideDue(changes)
        // A line stays until the next or for its beats.
        if (listening.remark != null && nowMs + EPSILON >= lineMs + run.lineBeats * pulse.clickMs) {
            listening = listening.withoutLine()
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
            finer?.decideBegun(clicks, holding, mutableListOf())
            decideBegun(clicks, holding, changes)
            if (!silent) often()?.let { listening = listening.withoutLine().copy(often = it) }
        }
        val slot = slotNow(clicks, holding)
        place(clicks, holding, slot)
        // An ended run hears nothing more: its screen keeps its line and no note heard (nor the screen awake for one), and
        // stands until it is stopped.
        if (isOver) listening = listening.copy(heardNow = null, pitch = null, ended = true)
        val row = BeatFrame(
            frame = frame, decision = result.decision, sounding = tracker.sounding, onset = result.onset, floor = tracker.floor,
            slot = slot?.index, heardNow = listening.heardNow,
            advice = listening.advice, hearing = listening.hearing, given = changes.map { MarkChange(it.index, it.mark) },
        )
        return Step(row, listening, changes, done = isOver && !wasOver, silent = silent, hearingMean = hearingMean, began = began)
    }

    /**
     * Every note whose time has begun by [clicks] and has no mark yet gets one now: the run's end. In a hold ([holding],
     * [clicks] its place) the note after it has not begun.
     */
    private fun decideBegun(clicks: Double, holding: Boolean, changes: MutableList<Given>) {
        for (note in notes) if (begun(note, clicks, holding, slack = EPSILON) && note.index !in given) decide(note, changes)
    }

    /** The beat of the run this one listens finer for: this run is told no click and finds none. */
    private fun follow(anchor: Double?, source: Timing) {
        anchorMs = anchor
        timing = source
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
        heard.recent.add(hz)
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
        val note = noteOf.getValue(index)
        if (!isTooLong(note, heard) || endedByFiner(note)) return
        heard.long = true
        if (index !in given) return decide(note, changes)
        if (given[index] == StepMark.LONG) return
        given[index] = StepMark.LONG
        changes += given(note, heard, StepMark.LONG).also { records[index] = it }
        speak(index, StepMark.LONG, heard)
    }

    /**
     * Whether the finer listening heard [note] end and the note after it begin: it is then not too long, though this
     * run hears it go on. That is the short note between two of one pitch (X, a sixteenth, X): this run never hears the
     * short one and takes the second X for the first going on, the first marked too long (Bolero, Mehki snežek).
     */
    private fun endedByFiner(note: Timed): Boolean {
        val fine = finer ?: return false
        val mark = fine.given[note.index] ?: return false
        if (mark == StepMark.LONG || mark == StepMark.NOTHING || mark == StepMark.OTHER) return false
        val next = beside(note, 1)?.takeIf { it.item is Sounding } ?: return false
        return next.index in fine.taken
    }

    /** Whether [heard] has sounded too long for [note] (see [tooLong]); never a fermata's note, held as long as the child likes. */
    private fun isTooLong(note: Timed, heard: Heard): Boolean {
        if (note === notes.last() || marked(note) { it.fermata }) return false
        val next = beside(note, 1)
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
        backOnTick(heard)
        val at = heardAt(heard.startMs)
        val note = nearest(heard.midi, heard.lockHz, at)
        if (note != null) {
            taken[note.index]?.let(::release) // a note taken early gives way to one begun nearer its time
            heard.written = note.index
            taken[note.index] = heard
            if (note.index in others) corrected += note.index
            cutShort(note, heard)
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
        candidates(at).filter { (isOpen(it.index) || takesOver(it, at)) && isNote(midi, lockHz, tune.midiAt(it.index)) }
            .minByOrNull { abs(it.start - at) }

    /**
     * Whether a note begun [at] clicks takes [note] from the note heard early that took it, its mark not yet given: it began
     * nearer [note]'s time (the user's word on the final review of 2026-11-27: "Wait for its own time").
     */
    private fun takesOver(note: Timed, at: Double): Boolean {
        if (note.index in given) return false
        val early = taken[note.index] ?: return false
        return isEarly(note, early) && abs(note.start - at) + EPSILON < abs(note.start - heardAt(early.startMs))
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
        cuts.removeAll { it.heard === early }
        val slot = timeOf(heardAt(early.startMs)) ?: return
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
        val alike = TuneCheck.samePitchClass(onset.midi, now.midi) || (written != null && isNote(onset.midi, lockHz, written))
        if (!alike) return false
        val at = heardAt(startMs)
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
        if (hz == null || heard.recent.isEmpty) return false
        return abs(TuneCheck.nearestOctave(NoteMath.centsApart(hz, heard.recent.median()))) <= ListenRules.LOCK_CENTS
    }

    /** [TuneCheck.isNote] at the run's [Rules.highCents]: whether a note heard as [heard], locked at [lockHz], is the written note [written]. */
    private fun isNote(heard: Int, lockHz: Double?, written: Int): Boolean = TuneCheck.isNote(heard, lockHz, written, run.highCents)

    /** [heard]'s sound ended at [atMs]: its written note is decided now. */
    private fun ended(heard: Heard, atMs: Double, changes: MutableList<Given>) {
        heard.endMs = atMs
        if (current === heard) current = null
        val index = heard.written?.takeIf { it !in given } ?: return
        val note = noteOf.getValue(index)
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
        val next = beside(note, 1)
        return minOf(note.end + 1.0, next?.end ?: Double.POSITIVE_INFINITY)
    }

    /**
     * [note] gets its mark: with a heard note, how it was timed (a correction is the faint star and never early or late);
     * with none, the faint star for a repeat held on ([heldRepeat]), else another note when one began in its time, else
     * what the finer listening heard for it ([finer]: its mark and its record, when that is a note of the tune and not
     * another note nor nothing), else nothing.
     */
    private fun decide(note: Timed, changes: MutableList<Given>) {
        val index = note.index
        val heard = taken[index]
        var byFiner: Given? = null
        val mark = when {
            heard != null -> heardMark(note, heard)
            heldRepeat(note) -> StepMark.RETRY
            index in others -> StepMark.OTHER
            else -> finer?.records?.get(index)?.takeIf { it.mark != StepMark.NOTHING && it.mark != StepMark.OTHER }
                ?.also { byFiner = it }?.mark ?: StepMark.NOTHING
        }
        given[index] = mark
        val record = when {
            heard != null -> given(note, heard, mark)
            else -> byFiner ?: Given(index, mark, heldFor[index]?.midi ?: others[index], null, null, null)
        }
        changes += record
        records[index] = record
        speak(index, mark, heard)
    }

    /**
     * What the right note [heard] for [note] earns, the strongest first (the spec's order): ⏳ or ✋, then ⬅️ or ➡️ (never for
     * a correction, and never ➡️ right after a fermata's hold, whose end the child cannot hear), then ✂️, then ⬆️ or ⬇️, then
     * the faint star for a correction, else the star.
     */
    private fun heardMark(note: Timed, heard: Heard): StepMark {
        val corrects = note.index in corrected
        return when {
            isTooShort(note, heard) -> StepMark.SHORT
            (heard.long || isTooLong(note, heard)) && !endedByFiner(note) -> StepMark.LONG
            else -> timeMark(offMs(note, heard).takeUnless { corrects })?.takeUnless { it == StepMark.LATE && afterHold(note) }
                ?: StepMark.TONGUED.takeIf { isTongued(note, heard, corrects) }
                ?: pitchMark(heard)
                ?: if (corrects) StepMark.RETRY else StepMark.FIRST_TRY
        }
    }

    /**
     * Rule 1 (with the ledger's ruling): [heard] ended more than [Rules.lengthSlack] half beats before [note]'s time ends
     * (its written end, a hold in it aside), and sounded less than a note of its length needs (its length less the slack,
     * at most [Rules.maxNeedMs]). Never a staccato note, played short on purpose.
     */
    private fun isTooShort(note: Timed, heard: Heard): Boolean {
        if (marked(note) { Articulation.STACCATO in it.articulations }) return false
        val end = heard.endMs ?: return false
        val halfBeats = (note.end - note.start) * pulse.click.halfBeats
        val needMs = minOf(maxOf(0.0, halfBeats - run.lengthSlack) * pulse.halfBeatMs, run.maxNeedMs)
        // The time's end less the holds in it (since 2026-12-10): a hold moves the slot's end and never makes a note too short.
        val endMs = msOf(note.end) - heldIn(note)
        return end + EPSILON < endMs - run.lengthSlack * pulse.halfBeatMs && end - heard.startMs + EPSILON < needMs
    }

    /**
     * Rule 4: [note] is written joined to a note of another letter and [heard] began fresh, after a gap or after a stop at
     * least [Rules.slurStopDrop] deep; never as a correction, nor after another note or nothing: the mark of the slot
     * before it, which for notes heard as one stands at their first and not at the step before (the review of 2026-11-28).
     */
    private fun isTongued(note: Timed, heard: Heard, corrects: Boolean): Boolean {
        if (corrects || !HeardAsOne.fromOtherLetter(tune, note.index) || !heard.fresh) return false
        // A staccato note is let go and the next struck, slurred or not, as Play plays it (`Playback.steps`; since 2026-12-09).
        if (tune.getOrNull(note.index - 1)?.let { Articulation.STACCATO in it.marks.articulations } == true) return false
        if (heard.stopDrop != null && heard.stopDrop < run.slurStopDrop) return false
        // A part's first note is struck, as Play of the part strikes it (`Performance.window`): nothing before it to join to.
        val slotBefore = beside(note, -1) ?: return false
        val before = given[slotBefore.index]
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
     * The run's line after [mark] was given to the step at [index]: a remark stays until the next one or for
     * [Rules.lineBeats] beats, with the wrong note ("Check your fingers") after another note and the out-of-air guess after a note
     * that faded as it stopped too early ([Rules.fadeRatio]); a star leaves the line as it is.
     */
    private fun speak(index: Int, mark: StepMark, heard: Heard?) {
        if (mark == StepMark.FIRST_TRY || mark == StepMark.RETRY) return
        lineMs = nowMs
        listening = listening.copy(
            remark = mark,
            wrong = others[index]?.takeIf { mark == StepMark.OTHER }?.let { WrongNote(index, it) },
            tongued = mark == StepMark.TONGUED,
            faded = mark == StepMark.SHORT && heard != null && heard.silenced &&
                Fade.faded(heard.levels, gap = tracker.rules.onsetGapFrames, ratio = run.fadeRatio),
        )
    }

    /** The line under the staff taken away: its remark and what went with it. */
    private fun Listening.withoutLine(): Listening = copy(remark = null, wrong = null, tongued = false, faded = false)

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
        val before = beside(note, -1)?.takeIf { it.item is Sounding } ?: return false
        if (!TuneCheck.samePitchClass(tune.midiAt(before.index), tune.midiAt(note.index))) return false
        val held = taken[before.index] ?: heldFor[before.index] ?: return false
        if (held.sureMs + EPSILON < repeatHeardMs(note)) return false
        heldFor[note.index] = held
        return true
    }

    /** The slot [by] places after [slot] in the timetable (before it, for a negative [by]); null past either end. */
    private fun beside(slot: Timed, by: Int): Timed? = timetable.slots.getOrNull(slotPlace.getValue(slot.index) + by)

    /**
     * Rule 7, mark by mark (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Your turn"; the test
     * build's approach 3): whether any item of [slot] has marks that [has] says yes to. Notes heard as one are one slot,
     * so a mark on any of them counts for it, up to a part's last step (the slot stops there, `Timetable.ofPart`). Written
     * time stays; only staccato and a fermata change the judging.
     */
    private fun marked(slot: Timed, has: (Marks) -> Boolean): Boolean {
        val last = HeardAsOne.last(tune, slot.index).let { end -> setup.part?.let { minOf(end, it.last) } ?: end }
        return (slot.index..last).any { has(tune[it].marks) }
    }

    /**
     * Whether [note] comes after a fermata's hold, a note's or a rest's, with only rests (and breaths, which have no slot)
     * between: the hold eats the rest after it, so the note after the rest comes late too (the final review of 2026-12-09).
     */
    private fun afterHold(note: Timed): Boolean {
        var before = beside(note, -1)
        while (before != null) {
            if (marked(before) { it.fermata }) return true
            if (before.item !is Silence) return false
            before = beside(before, -1)
        }
        return false
    }

    /** Where [clicks] into the tune's first bar is heard on the run's clock. */
    private fun msOf(clicks: Double): Double = (anchorMs ?: 0.0) + timetable.msAt(clicks)

    /**
     * Where the run's time is [clicks] into the tune: the note whose time it is, the note heard now, and the tune's end.
     * Through a hold ([holding]) it is still the held slot's time, the last note's too: the tune ends after its hold.
     */
    private fun place(clicks: Double, holding: Boolean, slot: Timed?) {
        val first = timetable.slots.firstOrNull()
        val heard = current
        val sounding = tracker.sounding
        val written = heard?.written?.let(tune::midiAt)
        listening = listening.copy(
            index = noteAt(clicks, holding, slot),
            countIn = first != null && clicks < first.start,
            // The note heard now; the right note blown off its pitch shows its written letter, never its neighbour's.
            heardNow = if (sounding != null && written != null && !TuneCheck.samePitchClass(sounding, written)) written else sounding,
            pitch = heard?.takeIf { sounding != null && written != null }?.shown,
            finishing = listening.finishing || (!holding && clicks >= (timetable.slots.lastOrNull()?.end ?: 0.0)),
        )
    }

    /** The note whose time [clicks] is: through the count-in the first, in a rest the one before it (the first when none is), after the tune the last. */
    private fun noteAt(clicks: Double, holding: Boolean, slot: Timed?): Int? {
        return when {
            slot?.item is Sounding -> slot.index
            // In a rest's hold the note after it, at the hold's place, has not begun.
            else -> notes.lastOrNull { begun(it, clicks, holding) }?.index ?: notes.firstOrNull()?.index
        }
    }

    /**
     * Whether [Rules.silentBars] bars have passed with no note shown, counted from the later of the count-in's end and the
     * last frame a note was shown on (the spec's "nothing heard for two bars").
     */
    private fun silentLongEnough(clicks: Double): Boolean {
        val first = timetable.slots.firstOrNull() ?: return false
        if (clicks < first.start) return false
        val countInEndMs = msOf(first.start)
        val since = maxOf(countInEndMs, lastShownMs ?: countInEndMs)
        // A written rest is not the child's silence (the final review of 2026-11-27: a rest of two bars ended the run), nor a
        // note's hold (since 2026-12-10; a rest's is in the rest's time).
        val restMs = rests.sumOf { maxOf(0.0, minOf(nowMs, msOf(it.end)) - maxOf(since, msOf(it.start))) }
        val heldMs = noteHolds.sumOf { hold -> maxOf(0.0, minOf(nowMs, msOf(hold.at)) - maxOf(since, msOf(hold.at) - hold.ms)) }
        return nowMs - since - restMs - heldMs + EPSILON >= run.silentBars * pulse.timeSignature.beatsPerBar * pulse.clickMs
    }

    /** The run's clock at [ms] in clicks into the tune's first bar (negative through the count-in; in a hold, its place). */
    private fun clicksAt(ms: Double): Double = timetable.clicksAt(ms - (anchorMs ?: 0.0))

    /** Whether the run's clock at [ms] is in a hold (since 2026-12-10): written time stands still, with no click. */
    private fun holdingAt(ms: Double): Boolean = timetable.holdAt(ms - (anchorMs ?: 0.0)) != null

    /**
     * Where a note begun at [ms] on the run's clock began, in clicks into the tune: [clicksAt], and in a hold as far
     * before the hold's end as it began (since 2026-12-10). The next note's time is the hold's end, so a start a moment
     * before the tick comes back is that near the next note, and one early in the hold is in the held note's time.
     */
    private fun startedAt(ms: Double): Double {
        val clock = ms - (anchorMs ?: 0.0)
        val hold = timetable.holdAt(clock) ?: return timetable.clicksAt(clock)
        // Never before the held slot: a hold longer than its note (a click's for a sixteenth) is all that note's time.
        val held = timetable.slots.lastBefore(hold.at)?.start ?: Double.NEGATIVE_INFINITY
        return maxOf(held, hold.at - (timetable.msAt(hold.at) - clock) / pulse.clickMs)
    }

    /**
     * Where a note begun at [ms] began on the child's time: [startedAt], and after a hold the child cut short ([cuts]) that
     * much later (the final review of Task 11, 2026-12-10), so a child who plays on through a pause has each later note found
     * where they played it, and marked on the tick's time. With no cut, [startedAt].
     */
    private fun heardAt(ms: Double): Double {
        if (cuts.isEmpty()) return startedAt(ms)
        return startedAt(ms + cuts.sumOf { if (it.heard.startMs + EPSILON < ms && ms < it.untilMs) it.ms else 0.0 })
    }

    /**
     * Whether [heard], begun while the child's time runs ahead ([cuts]), is on time on the tick's for an open written note of
     * its pitch: the child came in early after a hold and then followed the tick, so from [heard] on the cuts end (the
     * advisor's check of the final review's fix, 2026-12-10: a repeat played on the tick was ➡️ and ⬅️ on the child's time).
     */
    private fun backOnTick(heard: Heard) {
        val running = cuts.filter { it.untilMs == Double.POSITIVE_INFINITY }
        if (running.isEmpty()) return
        val onTick = notes.any {
            isOpen(it.index) && abs(heard.startMs - msOf(it.start)) <= onTimeMs() + EPSILON &&
                isNote(heard.midi, heard.lockHz, tune.midiAt(it.index))
        }
        if (onTick) running.forEach { it.untilMs = heard.startMs }
    }

    /**
     * [heard] began [note] before its on-time window, and holds lie between the note before and [note]: the child cut them
     * short, or played on through them, by that much, at most their length. Only a start from where the first of them
     * begins (less the on-time window) cuts one: earlier, the child was not holding on, and the sound is no sign of the
     * child's own time. Kept in [cuts] while [heard] is [note]'s.
     */
    private fun cutShort(note: Timed, heard: Heard) {
        if (timetable.holds.isEmpty() || !isEarly(note, heard)) return
        val before = notes.lastBefore(note.start)?.start ?: return
        val between = timetable.holds.filter { it.within(before, note.start) }
        val first = between.firstOrNull() ?: return
        if (heard.startMs + onTimeMs() + EPSILON < msOf(first.at) - first.ms) return
        cuts += Cut(heard, minOf(between.sumOf { it.ms }, msOf(note.start) - heard.startMs))
    }

    /** The slot whose time [clicks] is; in a hold ([holding], [clicks] its place) the held one, whose time goes on through it. */
    private fun slotNow(clicks: Double, holding: Boolean): Timed? =
        if (holding) timetable.slots.lastBefore(clicks) else timetable.slotAt(clicks)

    /** The last of these, in the tune's order, that starts before [clicks]. */
    private fun List<Timed>.lastBefore(clicks: Double): Timed? = lastOrNull { it.start + EPSILON < clicks }

    /** Whether this hold's place is after [from] and at [to] or before it: a hold at a slot's end is that slot's (since 2026-12-10). */
    private fun TimedHold.within(from: Double, to: Double): Boolean = at > from + EPSILON && at <= to + EPSILON

    /**
     * Whether [note]'s time has begun by [clicks]; in a hold ([holding], [clicks] its place) the note at the hold's place
     * has not. A start up to [slack] after [clicks] has begun too.
     */
    private fun begun(note: Timed, clicks: Double, holding: Boolean, slack: Double = 0.0): Boolean =
        if (holding) note.start + EPSILON < clicks else note.start <= clicks + slack

    /**
     * When the run's time is [Rules.repeatHeldBeats] into [note]'s time, on its clock (rule 6). With a hold in that span
     * (a note shorter than a quarter beat, its own or the next one's), a quarter beat's ms after its start (since
     * 2026-12-10): the tune waits there, so the sound need last no longer than unmarked.
     */
    private fun repeatHeardMs(note: Timed): Double {
        val place = note.start + run.repeatHeldBeats
        val held = timetable.holds.any { it.within(note.start, place) }
        return if (held) msOf(note.start) + run.repeatHeldBeats * pulse.clickMs else msOf(place)
    }

    /** The ms of the holds inside [slot]'s time, its end's included (since 2026-12-10); 0 with none. */
    private fun heldIn(slot: Timed): Double =
        timetable.holds.sumOf { if (it.within(slot.start, slot.end)) it.ms else 0.0 }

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

        /** Room for the sum of frame lengths to miss an exact click by a rounding error. */
        private const val EPSILON = 1e-6

        /** How many of the clocks' newest measures of the beat [clockAnchorMs] is the median of. */
        private const val CLOCK_MEASURES = 8

        /**
         * Finer frames that must agree for the finer listening to name a note ([finer]); 0 listens to none. Five are 64 ms
         * of agreeing sound. Measured on all 125 tunes on 2026-12-02 (a flawless player, then every fifth note wrong): with
         * five, 0.8% of the notes under 175 ms unheard (66.6% without), with six 2.7%, with eight 11.1%; wrong notes not
         * credited 99.1% with each.
         */
        const val FINE_LOCK = 5

        /** Finer frames to a hop, as the engine reads them (`audio/tuner/FinerFrames`). */
        private const val FINER_FRAMES = 4

        /** Clicks of the count-in that must be heard the same time after the clocks' for that time to be the tick's ([lagOf]); 0 measures nothing. */
        const val TICK_LAG_CLICKS = 3

        /** How far apart, in ms, the clicks' times after the clocks' may lie and be one time: the tested phone's lie within 4, a click found to 1.5. */
        private const val TICK_LAG_SPREAD_MS = 6.0

        /** Clicks of the count-in found where an earlier run heard the tick, for that to be this run's beat ([confirmed]). */
        private const val TICK_LAG_CONFIRM_CLICKS = 2

        /** The times after the clocks' a phone's tick can be heard at, in ms: from a little before (clocks that say late) to twice the tested phone's 70. */
        private const val TICK_LAG_MIN_MS = -30.0
        private const val TICK_LAG_MAX_MS = 150.0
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
