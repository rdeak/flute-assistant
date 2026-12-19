// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling

/**
 * The notes a part's seven letter keys write, an octave a pill: the flute's (`FluteNotes`) and the piano's ([PianoKeys]). A
 * letter writes its white note in the chosen octave, its black note in the app's one spelling while the ♯♭ key waits (C♯ E♭
 * F♯ G♯ B♭; none for D and A, [NoteSpelling.keyPitchClass]). The keys and the pills ask the chosen part's range, and never
 * which part it is.
 */
abstract class KeyRange {
    /** The octaves the pills offer. */
    abstract val octaves: IntRange

    /** The C [octave] starts on. */
    protected abstract fun cOf(octave: Int): Int

    /** Whether the part has [midi]: every note of its octaves, but for a range that ends inside one (the flute's). */
    protected open fun has(midi: Int): Boolean = true

    /**
     * The white note of the letter key [letter] (0 = C to 6 = B) in [octave], whether the part has it or not: the name a key
     * shows (the flute's d⁴ has a name and writes nothing).
     */
    fun whiteIn(letter: Int, octave: Int): Int = cOf(octave) + NoteSpelling.whiteOf(letter)

    /**
     * The note the letter key [letter] writes in [octave]: its white note, or while the ♯♭ key waits ([signed]) its black
     * note (none for D and A). Null when it has none, when the part has no such note, and for a letter or an octave the keys
     * do not have.
     */
    fun inOctave(letter: Int, signed: Boolean, octave: Int): Int? {
        if (octave !in octaves) return null
        return NoteSpelling.keyPitchClass(letter, signed)?.let { cOf(octave) + it }?.takeIf(::has)
    }
}
