// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import kotlin.math.sign

/**
 * A key signature, MusicXML's `key/fifths` (since stage 2, 2026-11-26, spec `2026-11-26-musicxml-tunes-in-design.md`):
 * sharps when positive, in the order F C G D A E B, flats when negative, in the order B E A D G C F. Any number is held
 * as it was read, so a file's is judged by the check and never throws on the way; past seven it signs all seven.
 */
@JvmInline
value class KeySignature(val fifths: Int) {
    /** The letters it signs, in the order they are written. */
    val letters: List<Letter>
        get() {
            val signs = fifths.coerceIn(-SHARPS.size, SHARPS.size)
            return if (signs >= 0) SHARPS.take(signs) else FLATS.take(-signs)
        }

    /** What it alters [letter] by: 1 (a sharp), −1 (a flat) or 0. */
    fun alterOf(letter: Letter): Int = if (letter in letters) fifths.sign else 0

    override fun toString(): String = "KeySignature($fifths)"

    companion object {
        /** No sharp and no flat: C major, the key of every tune the keys write. */
        val NONE = KeySignature(0)

        /**
         * Those a tune may have: seven flats to seven sharps (since 2026-12-02, when a file's notes began to keep their own
         * spelling; two flats to three sharps before, the keys whose signs are the app's five black notes). The keys write
         * no key signature of their own: one comes only with a file.
         */
        val WRITTEN = -7..7

        private val SHARPS = listOf(Letter.F, Letter.C, Letter.G, Letter.D, Letter.A, Letter.E, Letter.B)
        private val FLATS = SHARPS.reversed()
    }
}
