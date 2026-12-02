// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling
import kotlin.math.floor

/**
 * What a note earned in "Your turn": a star for the first try, a faint star when a wrong note was heard for it first
 * (or a written repeat the phone could not hear), and since 2026-11-14 ("feedback, not stars") a sign in the star's
 * place for the right fingering played off: [HIGH] too high, [LOW] too low, [SHORT] let go before it was long enough,
 * and since 2026-11-16 [LONG] held past its written length (a mark given and then changed, [MarkChange]) and
 * [TONGUED], ✂️, a note written joined to a note of another letter started with the tongue (legato).
 * A sign says more than the faint star, so a step that stumbled and was then played off keeps the sign; a length sign
 * says more than ✂️, and ✂️ more than an arrow.
 *
 * Since 2026-11-27 the beat run ([BeatRun]) gives four more: [EARLY] ⬅️ and [LATE] ➡️, the right note begun before or
 * after its time (after the length signs, before ✂️); [OTHER], another note heard in its time, and [NOTHING], nothing
 * heard in it. The run that waited for each note, removed in Task 12 of 2026-11-27, never gave them.
 */
enum class StepMark { FIRST_TRY, RETRY, HIGH, LOW, SHORT, LONG, TONGUED, EARLY, LATE, OTHER, NOTHING }

/**
 * Whether a note heard is a written one, for "Your turn" ([BeatRun]): its letter in any octave (a beginner overblows
 * into the octave above, and the detector itself speaks the lower octave at an onset), or since 2026-11-14 the semitone
 * above it locked within [highCents] of it: the right fingering blown high, which the tracker's nearest semitone names as
 * the next note up (on the evening's runs a B 48 to 71 cents high read as C). Under the written note the semitone's own
 * 50 cents hold: an F sharp fingered for G sounds just under the G and is a wrong note. `highCents` 0 is the rule before.
 *
 * Until Task 12 of 2026-11-27 it also checked the tune note by note for the run that waited for each note (the step
 * waited on, a written repeat forgiven, the marks); that went with that run, and since 2026-11-28 it holds nothing: its
 * one number is the run's rule, handed in. Pure Kotlin.
 */
object TuneCheck {
    /**
     * How far above the written note the right fingering blown high may sound and still be that note: the 25
     * notes of 2026-11-14 that the nearest semitone named as the next note up locked 48 to 71 cents high, and no
     * wrong note of that evening lay between 75 and 100. The rule `highCents` (`BeatRun.Rules`).
     */
    const val HIGH_CENTS = 75.0

    /**
     * Whether a note heard as [heard] (the tracker's nearest semitone), locked at [lockHz], is the written note
     * [written]: its letter in any octave, or the semitone above it locked within [highCents] of it in the nearest
     * octave (the right fingering blown high). With no pitch known, the letter alone.
     */
    fun isNote(heard: Int, lockHz: Double?, written: Int, highCents: Double = HIGH_CENTS): Boolean =
        samePitchClass(heard, written) ||
            (highCents > 0 && lockHz != null && samePitchClass(heard, written + 1) && centsFrom(lockHz, written) in 0.0..highCents)

    /**
     * Whether two MIDI notes are the same note in any octave, the same pitch class: C♯ is not C. The comments here
     * and in [BeatRun] call that a note's letter.
     */
    fun samePitchClass(a: Int, b: Int): Boolean = NoteSpelling.pitchClassOf(a) == NoteSpelling.pitchClassOf(b)

    /** Cents from the written note [written] to [hz] in the octave nearest to it, in (-600, 600]: sharp is positive. */
    fun centsFrom(hz: Double, written: Int): Double = nearestOctave(NoteMath.centsBetween(hz, written))

    /** A distance of [cents] folded into the nearest octave, in (-600, 600]: 1260 cents apart is 60 apart in another octave. */
    fun nearestOctave(cents: Double): Double {
        val near = cents - 1200.0 * floor((cents + 600.0) / 1200.0) // in [-600, 600)
        return if (near == -600.0) 600.0 else near
    }
}
