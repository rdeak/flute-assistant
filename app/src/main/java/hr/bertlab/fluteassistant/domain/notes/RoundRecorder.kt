// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame

/**
 * What a listening round of the notes tab tells whoever keeps it: the debug build's session recorder keeps it as it keeps
 * Listen to me's runs, so a round replays on the laptop as the phone ran it; the release build binds one that keeps nothing
 * ([NoRounds]). One interface since 2026-12-19 for Hold ([HoldRecorder], since 2026-11-28) and the scales game
 * ([ScaleRecorder], since 2026-12-03), which were two copies of it: a third listening game names its four types and no more.
 *
 * [Round] is what the round asks (Hold's notes, a scale), [Before] what was on screen before it, [Rules] the game's rules
 * and [State] its state.
 */
interface RoundRecorder<Round, Before, Rules, State> {
    /**
     * A round's listening opened for the first time: what it asks ([round]), the rules in force, the tracker's [floor], and
     * what drew it: the [seed] of its random and what was on screen before it ([previous]), which the draw keeps away from.
     * Both null where nothing drew it (the scales game since 2026-12-22, whose sticker says what is played); Hold's seed never is.
     */
    fun start(round: Round, rules: Rules, trackerRules: NoteOnsetTracker.Rules, floor: Float?, seed: Long?, previous: Before?)

    /** One frame, what the tracker made of it ([result], the note [sounding], the room's [floor]) and the state after it. */
    fun frame(frame: PitchFrame, result: NoteOnsetTracker.Result, sounding: Int?, floor: Float?, state: State)

    /** The round is over, or was thrown away, as [state] stands. */
    fun end(state: State)
}

/** Keeps nothing: the release build's recorder, under each game's own name (`HoldRecorder.None`, `ScaleRecorder.None`). */
open class NoRounds<Round, Before, Rules, State> : RoundRecorder<Round, Before, Rules, State> {
    override fun start(round: Round, rules: Rules, trackerRules: NoteOnsetTracker.Rules, floor: Float?, seed: Long?, previous: Before?) = Unit
    override fun frame(frame: PitchFrame, result: NoteOnsetTracker.Result, sounding: Int?, floor: Float?, state: State) = Unit
    override fun end(state: State) = Unit
}
