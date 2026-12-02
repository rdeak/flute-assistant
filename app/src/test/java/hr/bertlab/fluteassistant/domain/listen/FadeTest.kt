// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.listen

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FadeTest {

    /** The two frames that ended the note, the tracker's gap: under any note's level. */
    private val gapFrames = listOf(0.10f, 0.10f)

    private val sinking = List(25) { 0.70f } + listOf(0.55f, 0.50f, 0.45f) + gapFrames

    @Test
    fun `a steady note did not fade`() {
        assertFalse(Fade.faded(List(30) { 0.70f }, gap = 2))
    }

    @Test
    fun `a note that sank at its end faded`() {
        assertTrue(Fade.faded(sinking, gap = 2))
    }

    @Test
    fun `a note too short to say did not fade`() {
        assertFalse(Fade.faded(listOf(0.70f, 0.70f, 0.30f, 0.30f), gap = 2))
    }

    @Test
    fun `the ratio is a rule`() {
        assertFalse(Fade.faded(sinking, gap = 2, ratio = 0.5f))
    }
}
