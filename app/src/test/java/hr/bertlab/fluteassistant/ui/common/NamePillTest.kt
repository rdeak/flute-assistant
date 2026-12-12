// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** Every note-name pill's corners are the same share of its height, 7 dp on the flute's 36 dp names (the user's pick A, 2026-12-12). */
class NamePillTest {

    @Test
    fun `the flute's names keep exactly seven`() {
        assertEquals(7f, NamePill.corner(36f))
    }

    @Test
    fun `a shorter pill has smaller corners, the same share of its height`() {
        assertEquals("Fingers' 24 dp pill", 7f * 24f / 36f, NamePill.corner(24f), 0f)
        assertEquals("the scales game's 26 dp pills", 7f * 26f / 36f, NamePill.corner(26f), 0f)
    }

    @Test
    fun `the share does not care about the unit`() {
        val density = 2.625f
        assertEquals(NamePill.corner(24f) * density, NamePill.corner(24f * density), 0.0001f)
    }
}
