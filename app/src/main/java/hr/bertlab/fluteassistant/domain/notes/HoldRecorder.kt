// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame

/**
 * What a Hold round tells whoever keeps it (since 2026-11-28): the debug build's session recorder keeps it as it keeps
 * Listen to me's runs, so a round replays on the laptop as the phone ran it; the release build binds [None].
 */
interface HoldRecorder {
    /**
     * A round's listening opened for the first time: its [notes], the length it starts at ([stair]), the rules in force,
     * the tracker's [floor], and what drew its notes: the [seed] of its random and the note on screen before it
     * ([previous]), which its first balloon is not.
     */
    fun start(notes: Set<Int>, stair: Int, rules: HoldRules, trackerRules: NoteOnsetTracker.Rules, floor: Float?, seed: Long, previous: Int?)

    /** One frame, what the tracker made of it ([result], the note [sounding], the room's [floor]) and the state after it. */
    fun frame(frame: PitchFrame, result: NoteOnsetTracker.Result, sounding: Int?, floor: Float?, state: HoldState)

    /** The round is over, or was thrown away, as [state] stands. */
    fun end(state: HoldState)

    /** Keeps nothing: the release build's recorder. */
    object None : HoldRecorder {
        override fun start(notes: Set<Int>, stair: Int, rules: HoldRules, trackerRules: NoteOnsetTracker.Rules, floor: Float?, seed: Long, previous: Int?) =
            Unit
        override fun frame(frame: PitchFrame, result: NoteOnsetTracker.Result, sounding: Int?, floor: Float?, state: HoldState) = Unit
        override fun end(state: HoldState) = Unit
    }
}
