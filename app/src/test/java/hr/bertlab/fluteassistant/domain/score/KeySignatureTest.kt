// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.score.Letter.A
import hr.bertlab.fluteassistant.domain.score.Letter.B
import hr.bertlab.fluteassistant.domain.score.Letter.C
import hr.bertlab.fluteassistant.domain.score.Letter.E
import hr.bertlab.fluteassistant.domain.score.Letter.F
import hr.bertlab.fluteassistant.domain.score.Letter.G
import org.junit.Assert.assertEquals
import org.junit.Test

class KeySignatureTest {
    @Test
    fun `sharps are written F C G, flats B E`() {
        assertEquals(listOf(F, C, G), KeySignature(3).letters)
        assertEquals(listOf(B, E), KeySignature(-2).letters)
        assertEquals(emptyList<Letter>(), KeySignature.NONE.letters)
    }

    @Test
    fun `it alters the letters it signs and no other`() {
        assertEquals(listOf(0, 0, 0, 1, 0, 0, 0), Letter.entries.map { KeySignature(1).alterOf(it) })
        assertEquals(listOf(0, 0, -1, 0, 0, 0, -1), Letter.entries.map { KeySignature(-2).alterOf(it) })
    }

    @Test
    fun `a number from a file past seven never throws`() {
        // A file's fifths is kept as it was read and refused by the check later: nothing on the way may throw.
        for (fifths in listOf(Int.MIN_VALUE, -99, 8, 99, Int.MAX_VALUE)) {
            KeySignature(fifths).letters
            Letter.entries.forEach { KeySignature(fifths).alterOf(it) }
        }
        assertEquals(7, KeySignature(99).letters.size)
        assertEquals(-1, KeySignature(Int.MIN_VALUE).alterOf(A))
    }
}
