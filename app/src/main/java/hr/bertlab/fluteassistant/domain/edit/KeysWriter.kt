// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

/**
 * What the keys write through, whichever part is chosen: the flute's line ([ScoreWriter]) or the piano's part
 * ([PianoWriter]). What the screen asks the same way of both (a tap on a step, the caret, an octave pill, ♯♭, 🧽, a key let
 * go) is asked here, so it is written once. What one part alone has stays with its writer: the flute's ⌒, breath and
 * stickers, and how each takes a press.
 */
interface KeysWriter {
    /** The key held now; null when none. */
    val held: KeysHold?

    /** The step chosen for the keys to change, an index into the part's steps; null when none. */
    val selected: Int?

    /** Where the keys write, a place between steps: 0 before the first, [stepCount] at the end. */
    val caret: Int

    /** How many steps the part has. */
    val stepCount: Int

    /** The held key's note or silence reached [length]. */
    fun grow(length: HoldLength)

    /**
     * The held key was let go at [now]: its note or silence takes the length [heldMs] makes, by default the time since its
     * press. Null when no key is held.
     */
    fun release(now: Long, heldMs: Long? = null): ScoreWriter.Ended?

    /** A tap on the step at [index], by the one table ([CaretTaps]). Refused (false) while a key is held or for no such step. */
    fun tapStep(index: Int): Boolean

    /** The caret at [at], kept in the part, and nothing chosen. Refused (false) while a key is held. */
    fun placeCaret(at: Int): Boolean

    /** A tap of the ♯♭ key; says whether a sign waits now. */
    fun sign(): Boolean

    /** A tap of an octave pill: true when the letter keys write in [octave] from now on, false when nothing changed. */
    fun chooseOctave(octave: Int): Boolean

    /** 🧽: what waited goes first, else the chosen step, or the one before the caret, is erased. */
    fun erase(): ScoreWriter.Erase
}

/**
 * A key under a finger, the flute's ([Held]) or the piano's ([PianoHeld]): the note it wrote and sounds ([midi]; null for
 * the rest key), the letter key itself ([key], 0 = C to 6 = B) and whether its step took the place of the chosen one
 * ([replaces]).
 */
interface KeysHold {
    val midi: Int?
    val key: Int?
    val replaces: Boolean

    /** Whether the key is the rest key. */
    val isRest: Boolean get() = midi == null
}
