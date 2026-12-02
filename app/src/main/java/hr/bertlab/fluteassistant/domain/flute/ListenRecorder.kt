// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

/** The step at [index] is marked [mark]: a mark given, or one already given changed (to [StepMark.LONG]), as a frame's row keeps it ([BeatFrame.given]). */
data class MarkChange(val index: Int, val mark: StepMark)

/**
 * Keeps a "Your turn" run for inspection afterwards, a run on the beat ([BeatRun], since 2026-11-27): [start] when the
 * child presses the button (before the microphone opens, with what the run runs under, [BeatRun.Setup]: the tune on the
 * staff, its timetable, the room's floor the tracker still holds and the rules in force), [click] for every click told to
 * the run, in order with the frames, [frame] for every [BeatFrame], [timing] once, when the count-in is over, and [end]
 * with the marks when the run is over. The debug build records every run into a folder on the phone
 * (`ui/flute/CLAUDE.md`, "Sessions"); the release build binds [None] and keeps nothing. The run that waited for each note,
 * and its own start and frame, went in Task 12 of 2026-11-27.
 */
interface ListenRecorder {
    fun start(setup: BeatRun.Setup)
    fun click(click: Int, clockMs: Double?)
    fun frame(frame: BeatFrame)
    /** Where the clicks' time came from, and with the clocks how long after their time the count-in heard the tick ([BeatRun.tickLagMs]). */
    fun timing(timing: BeatRun.Timing, lagMs: Double?)
    fun end(marks: Map<Int, StepMark>)

    /** Keeps nothing: the release build's recorder. */
    object None : ListenRecorder {
        override fun start(setup: BeatRun.Setup) = Unit
        override fun click(click: Int, clockMs: Double?) = Unit
        override fun frame(frame: BeatFrame) = Unit
        override fun timing(timing: BeatRun.Timing, lagMs: Double?) = Unit
        override fun end(marks: Map<Int, StepMark>) = Unit
    }
}
