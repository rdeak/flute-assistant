// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.score.Hand

/**
 * The piano's notes on the flute's keys (spec `2026-12-08-flute-piano-design.md`, "Writing it (stage 2)"): the same seven
 * letters and ♯♭, in four octaves of their own, C2 to B5, chosen with the same pills (`C2–B2` to `C5–B5`). A letter writes its
 * white note in the chosen octave, its black note in the app's one spelling while the ♯♭ key waits (C♯ E♭ F♯ G♯ B♭; none for D
 * and A, [inOctave]). A note from c¹ (MIDI 60) up is the upper hand's, a lower one the lower hand's.
 */
object PianoKeys : KeyRange() {
    /** The octaves the pills offer while the piano is chosen: C2–B2 to C5–B5 (a white note there: C2 is 36, B5 83). */
    override val octaves: IntRange = 2..5

    /** The octave the piano's keys write in first: C3 to B3, under the flute. */
    const val FIRST_OCTAVE = 3

    /** Middle c, c¹: the upper hand's lowest note. */
    private const val MIDDLE_C = 60

    /** The hand that plays [midi]: the upper from c¹ up, else the lower. */
    fun handOf(midi: Int): Hand = if (midi >= MIDDLE_C) Hand.UPPER else Hand.LOWER

    /** The C [octave] starts on: C2 (36) for 2. */
    override fun cOf(octave: Int): Int = 12 * (octave + 1)
}
