// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** What a line says to a screen reader: its words, without the emoji every line starts with (2026-12-02). */
class SpokenWordsTest {

    @Test
    fun `a line's leading emoji and the space after it are not said`() {
        assertEquals("A little higher", spokenWords("⬆️ A little higher")) // an emoji with a variation selector
        assertEquals("Get ready: B4", spokenWords("🪈 Get ready: B4"))
        assertEquals("Perfect!", spokenWords("🎉 Perfect!"))
        assertEquals("Malo više", spokenWords("⬆️ Malo više"))
    }

    @Test
    fun `words with no emoji are said as they are`() {
        assertEquals("Which notes?", spokenWords("Which notes?"))
        assertEquals("", spokenWords(""))
        assertEquals("", spokenWords("🎉 "))
    }
}
