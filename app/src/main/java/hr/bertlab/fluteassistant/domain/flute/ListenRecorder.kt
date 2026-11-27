// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice

/**
 * What the phone did with one microphone frame of a "Your turn" run: the frame itself, what
 * the tracker made of it ([decision], [sounding], [onset], its room [floor] after the frame),
 * the [verdict] if a note was judged on it, the step waited on before that judgement ([waited],
 * its note [expected]) and what the child saw after it ([heardNow], [advice], [repeatHeld],
 * [finishing], [hearing], [walk]).
 */
data class ListenFrame(
    val frame: PitchFrame,
    val decision: FrameDecision,
    val sounding: Int?,
    val onset: NoteOnsetTracker.Onset?,
    val floor: Float?,
    val verdict: Verdict?,
    val waited: Int?,
    val expected: Int?,
    val heardNow: Int?,
    val advice: TunerAdvice,
    val repeatHeld: Boolean,
    val finishing: Boolean,
    val hearing: Hearing,
    /** Where the animal was after the frame when it was not simply waiting ([Listening.walk]). */
    val walk: Walk? = null,
    /** Which way the note walked sounded off its pitch after the frame ([Listening.pitch], since 2026-11-14). */
    val pitch: Pitch? = null,
    /** A mark already given that changed on this frame (since 2026-11-16: held too long). */
    val changed: MarkChange? = null,
)

/** The step at [index], already marked, is marked [mark] instead (since 2026-11-16). */
data class MarkChange(val index: Int, val mark: StepMark)

/**
 * Keeps a "Your turn" run for inspection afterwards: [start] when the child presses the button
 * (before the microphone opens, with what the run runs under, [ListenRun.Setup]: the tune on the staff, the pulse,
 * the room's floor the tracker still holds and the rules in force), [frame] for every frame the run processed, in
 * order, [end] with the marks when the run is over. The debug build records every run into a
 * folder on the phone (`ui/flute/CLAUDE.md`, "Sessions"); the release build binds [None] and
 * keeps nothing.
 *
 * A beat run (since 2026-11-27, [BeatRun]) is kept the same way: [start] with its [BeatRun.Setup], [click] for every
 * click told to the run, in order with the frames, [frame] for every [BeatFrame], [timing] once, when the count-in is
 * over, and [end].
 */
interface ListenRecorder {
    fun start(setup: ListenRun.Setup)
    fun frame(frame: ListenFrame)
    fun end(marks: Map<Int, StepMark>)

    fun start(setup: BeatRun.Setup)
    fun click(click: Int, clockMs: Double?)
    fun frame(frame: BeatFrame)
    fun timing(timing: BeatRun.Timing)

    /** Keeps nothing: the release build's recorder. */
    object None : ListenRecorder {
        override fun start(setup: ListenRun.Setup) = Unit
        override fun frame(frame: ListenFrame) = Unit
        override fun end(marks: Map<Int, StepMark>) = Unit
        override fun start(setup: BeatRun.Setup) = Unit
        override fun click(click: Int, clockMs: Double?) = Unit
        override fun frame(frame: BeatFrame) = Unit
        override fun timing(timing: BeatRun.Timing) = Unit
    }
}
