// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.audio.tuner.AudioRecordTunerEngine
import hr.bertlab.fluteassistant.audio.tuner.ClickFinder
import hr.bertlab.fluteassistant.audio.tuner.FinerFrames
import hr.bertlab.fluteassistant.audio.tuner.FrameLevels
import hr.bertlab.fluteassistant.audio.tuner.YinPitchDetector
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.ListenRecorder
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.LineItem

/**
 * "Your turn" on the JVM: frames audio as [AudioRecordTunerEngine] frames the microphone (a
 * [AudioRecordTunerEngine.WINDOW_SIZE] window advanced by [AudioRecordTunerEngine.HOP_SIZE],
 * zero-filled before the first hop), runs the real [YinPitchDetector] over it ([frames], once per
 * recording: the detector is no part of the rules) and hears those frames with the [BeatRun] the app
 * runs ([runBeat]). [BeatPathTest], [SixteenthsHearingTest] and the replay of a recorded session
 * (`debug/session`: `BeatReplay`, `TickTargetTest`) run on it. Until Task 12 of 2026-11-27 it also
 * ran the old run, which waited for each note.
 */
object ListenPath {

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
        val finer = FinerFrames(rate) // as Listen to me asks the engine for them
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
                PitchFrame.hopMsAt(rate), clickAtMs = finder?.find(w, hop), finer = finer.of(w, hop),
            )
        }
        return Frames(rate, frames)
    }

    /**
     * Hears [frames] as one beat run over [tune], laid on [timetable]: click k is told to the run, at [clockMs] (what the
     * clocks say of it; null: nothing), before the frame its due time falls in (`Timetable.msAt`, after the holds before it
     * when the timetable has any, as the run's tick waits through them); [steps] collects every frame's step. The
     * tracker runs under [tracker] from the room's [floor].
     */
    fun runBeat(
        frames: Frames,
        tune: List<LineItem>,
        timetable: Timetable,
        clockMs: (Int) -> Double? = { null },
        rules: BeatRun.Rules = BeatRun.Rules(),
        tickHeard: Boolean = true,
        steps: MutableList<BeatRun.Step>? = null,
        tracker: NoteOnsetTracker.Rules = NoteOnsetTracker.Rules(),
        floor: Float? = null,
    ): BeatRun = runBeat(frames, BeatRun.Setup(tune, timetable, tracker, floor, run = rules, tickHeard = tickHeard), clockMs, steps)

    /**
     * As [runBeat], under [setup] as it stands; with a [recorder], kept as the app keeps a run (`FluteViewModel`): each
     * click as it is told, each frame's row, and the timing once the count-in is over and whenever it changes. Starting
     * and ending the session, and its sound, are the caller's.
     */
    fun runBeat(
        frames: Frames,
        setup: BeatRun.Setup,
        clockMs: (Int) -> Double? = { null },
        steps: MutableList<BeatRun.Step>? = null,
        recorder: ListenRecorder? = null,
    ): BeatRun {
        val run = BeatRun(setup)
        val timetable = setup.timetable
        var nowMs = 0.0
        var click = 0
        var told: BeatRun.Timing? = null
        for (frame in frames.frames) {
            nowMs += frame.hopMs
            // With no hold, click k's time is k clicks, to the bit.
            while (timetable.msAt((click - timetable.countIn).toDouble()) < nowMs) {
                val at = clockMs(click)
                run.onClick(click, at)
                recorder?.click(click, at)
                click++
            }
            val step = run.onFrame(frame)
            steps?.add(step)
            recorder?.frame(step.row)
            if (recorder != null && !step.listening.countIn && told != run.timing) {
                told = run.timing
                recorder.timing(run.timing, run.tickLagMs)
            }
            if (run.isOver) break
        }
        return run
    }
}
