// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.audio.tuner.AudioRecordTunerEngine
import hr.bertlab.fluteassistant.audio.tuner.ClickFinder
import hr.bertlab.fluteassistant.audio.tuner.FrameLevels
import hr.bertlab.fluteassistant.audio.tuner.YinPitchDetector
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.ListenFrame
import hr.bertlab.fluteassistant.domain.flute.ListenRun
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.Verdict
import hr.bertlab.fluteassistant.domain.flute.Walk
import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem

/**
 * "Your turn" on the JVM: frames audio as [AudioRecordTunerEngine] frames the microphone (a
 * [AudioRecordTunerEngine.WINDOW_SIZE] window advanced by [AudioRecordTunerEngine.HOP_SIZE],
 * zero-filled before the first hop) and runs the real [YinPitchDetector] and the [ListenRun]
 * the app runs, at the given [Pulse] with the given [NoteOnsetTracker.Rules], room floor and
 * [ListenRun.Rules] ([ListenRun.Rules.PITCH_ONLY]: as before 2026-11-11), on past the end of the
 * tune, where a note is still heard but no longer judged. The detector is no part of the rules:
 * [frames] detects a recording once, and [run] hears those frames under any rules. The synthetic cases of
 * [ListenPathTest] and the replay of a recorded session (`debug/session`) both run on it.
 */
object ListenPath {

    /**
     * What hop [frame] (from 1) became: the [row] the session recorder keeps of it, the phone's own table. The
     * properties are the row's cells a replay compares and prints; a new column needs only the row and the table.
     */
    data class Step(val frame: Int, val row: ListenFrame) {
        val pitch: PitchFrame get() = row.frame
        val decision: FrameDecision get() = row.decision
        val sounding: Int? get() = row.sounding
        val onset: NoteOnsetTracker.Onset? get() = row.onset
        val floor: Float? get() = row.floor
        val verdict: Verdict? get() = row.verdict
        val waited: Int? get() = row.waited
        val expected: Int? get() = row.expected
        val walk: Walk? get() = row.walk
    }

    /** A note that began: the step it was judged against (null once the tune was done), the onset, and when. */
    data class Heard(val index: Int?, val onset: NoteOnsetTracker.Onset, val atMs: Long)

    class Run(val steps: List<Step>, val heard: List<Heard>, val marks: Map<Int, StepMark>)

    /** A recording as the engine frames it, detected once: [frames] at [rate] Hz. */
    class Frames(val rate: Int, val frames: List<PitchFrame>)

    /** Frames [samples] and runs the detector over them: the costly part, the same under every rule. */
    fun frames(samples: FloatArray, rate: Int): Frames = frames(samples, rate, finder = null)

    /** As [frames], each frame also saying where the metronome's click begins in its hop, as the engine finds it ([ClickFinder]). */
    fun framesWithClicks(samples: FloatArray, rate: Int): Frames = frames(samples, rate, ClickFinder(rate))

    private fun frames(samples: FloatArray, rate: Int, finder: ClickFinder?): Frames {
        val window = AudioRecordTunerEngine.WINDOW_SIZE
        val hop = AudioRecordTunerEngine.HOP_SIZE
        val detector = YinPitchDetector.forFlute(rate, bufferSize = window)
        val w = FloatArray(window)
        val frames = mutableListOf<PitchFrame>()
        var pos = 0
        while (pos + hop <= samples.size) {
            System.arraycopy(w, hop, w, 0, window - hop)
            System.arraycopy(samples, pos, w, window - hop, hop)
            pos += hop
            val estimate = detector.detect(w)
            frames += PitchFrame(
                estimate?.frequency, estimate?.probability ?: 0.0, FrameLevels.level(w), FrameLevels.minLevel(w, hop),
                PitchFrame.hopMsAt(rate), clickAtMs = finder?.find(w, hop),
            )
        }
        return Frames(rate, frames)
    }

    /**
     * Hears [frames] as one beat run over [tune], laid on [timetable]: click k is told to the run, at [clockMs] (what the
     * clocks say of it; null: nothing), before the frame its due time falls in; [steps] collects every frame's step.
     */
    fun runBeat(
        frames: Frames,
        tune: List<LineItem>,
        timetable: Timetable,
        clockMs: (Int) -> Double? = { null },
        rules: BeatRun.Rules = BeatRun.Rules(),
        tickHeard: Boolean = true,
        steps: MutableList<BeatRun.Step>? = null,
    ): BeatRun {
        val run = BeatRun(BeatRun.Setup(tune, timetable, run = rules, tickHeard = tickHeard))
        var nowMs = 0.0
        var click = 0
        for (frame in frames.frames) {
            nowMs += frame.hopMs
            while (click * timetable.pulse.clickMs < nowMs) {
                run.onClick(click, clockMs(click))
                click++
            }
            val step = run.onFrame(frame)
            steps?.add(step)
            if (run.isOver) break
        }
        return run
    }

    /** Hears [frames] as one "Your turn" over [tune], which starts [startAt] into its bar (a pickup's place; none by default). */
    fun run(
        frames: Frames,
        tune: List<LineItem>,
        pulse: Pulse,
        rules: NoteOnsetTracker.Rules = NoteOnsetTracker.Rules(),
        floor: Float? = null,
        run: ListenRun.Rules = ListenRun.Rules(),
        startAt: Duration = Duration.ZERO,
    ): Run {
        val hop = AudioRecordTunerEngine.HOP_SIZE
        val listen = ListenRun(ListenRun.Setup(tune, pulse, rules, floor, run, startAt))
        val steps = mutableListOf<Step>()
        val heard = mutableListOf<Heard>()
        for ((i, pitch) in frames.frames.withIndex()) {
            val frame = i + 1
            val row = listen.onFrame(pitch).row
            row.onset?.let { heard += Heard(row.waited, it, frame * hop * 1000L / frames.rate) }
            steps += Step(frame, row)
        }
        return Run(steps, heard, listen.marks)
    }

    /** [frames] of [samples], then [run]. */
    fun run(
        samples: FloatArray,
        rate: Int,
        tune: List<LineItem>,
        pulse: Pulse,
        rules: NoteOnsetTracker.Rules = NoteOnsetTracker.Rules(),
        floor: Float? = null,
        run: ListenRun.Rules = ListenRun.Rules(),
        startAt: Duration = Duration.ZERO,
    ): Run = run(frames(samples, rate), tune, pulse, rules, floor, run, startAt)
}
