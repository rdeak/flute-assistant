// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The taps' table both writing staves share (spec `2026-12-15-piano-caret-design.md`, "Taps on the 🎹 stage"; the flute's is
 * `2026-12-12-flute-writing-caret-and-length-round-design.md`, "Taps on the writing staff"): the four rows.
 */
@Suppress("KotlinMisorderedAssertEqualsArguments")
class CaretTapsTest {

    @Test
    fun `a tap with the caret not after the step puts it there and chooses nothing`() {
        assertEquals(Tapped(selected = null, caret = 3), CaretTaps.tap(index = 2, selected = null, caret = 0))
        assertEquals(Tapped(selected = null, caret = 1), CaretTaps.tap(index = 0, selected = null, caret = 4))
    }

    @Test
    fun `a tap with the caret after the step and nothing chosen chooses it, the caret staying`() {
        assertEquals(Tapped(selected = 2, caret = 3), CaretTaps.tap(index = 2, selected = null, caret = 3))
        assertEquals(Tapped(selected = 0, caret = 1), CaretTaps.tap(index = 0, selected = null, caret = 1))
    }

    @Test
    fun `a tap on the chosen step lets it go, the caret after it`() {
        // A chosen step has the caret right after it.
        assertEquals(Tapped(selected = null, caret = 3), CaretTaps.tap(index = 2, selected = 2, caret = 3))
    }

    @Test
    fun `a tap on another step while one is chosen puts the caret after it and chooses nothing`() {
        assertEquals(Tapped(selected = null, caret = 1), CaretTaps.tap(index = 0, selected = 2, caret = 3))
        assertEquals(Tapped(selected = null, caret = 4), CaretTaps.tap(index = 3, selected = 0, caret = 1))
    }
}
