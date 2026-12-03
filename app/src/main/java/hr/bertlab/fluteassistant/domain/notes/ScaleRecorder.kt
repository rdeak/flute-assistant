// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.scales.Scale

/**
 * What a scales round tells whoever keeps it, as [HoldRecorder] does for Hold: the debug build's session recorder keeps
 * it, so a round replays on the laptop as the phone ran it; the release build binds [None].
 */
interface ScaleRecorder {
    /**
     * A round's listening opened for the first time: its [scale], the rules in force, the tracker's [floor], and what drew
     * it: the [seed] of its random and the scale played before it ([previous]), which it is not when there is a choice.
     */
    fun start(scale: Scale, rules: ScaleRules, trackerRules: NoteOnsetTracker.Rules, floor: Float?, seed: Long, previous: Scale?)

    /** One frame, what the tracker made of it ([result], the note [sounding], the room's [floor]) and the state after it. */
    fun frame(frame: PitchFrame, result: NoteOnsetTracker.Result, sounding: Int?, floor: Float?, state: ScaleState)

    /** The round is over, or was thrown away, as [state] stands. */
    fun end(state: ScaleState)

    /** Keeps nothing: the release build's recorder. */
    object None : ScaleRecorder {
        override fun start(scale: Scale, rules: ScaleRules, trackerRules: NoteOnsetTracker.Rules, floor: Float?, seed: Long, previous: Scale?) =
            Unit
        override fun frame(frame: PitchFrame, result: NoteOnsetTracker.Result, sounding: Int?, floor: Float?, state: ScaleState) = Unit
        override fun end(state: ScaleState) = Unit
    }
}
