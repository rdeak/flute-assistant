// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whether the phone will show its microphone question again after a no ([phoneAsksAgain]): the card offers the phone's
 * settings, the one button that leaves the app, only when it will not. A question put away with no answer is not a
 * block (the review of 2026-11-27: it showed Settings at once).
 */
class MicrophonePermissionTest {
    private val shown = 5_000L // the child read the question and answered
    private val unseen = 40L // the phone answered itself

    @Test
    fun `after a first no the phone asks again`() =
        assertTrue(phoneAsksAgain(explainBefore = false, explainAfter = true, answeredAfterMs = shown))

    @Test
    fun `after the last no it does not`() =
        assertFalse(phoneAsksAgain(explainBefore = true, explainAfter = false, answeredAfterMs = shown))

    @Test
    fun `a question put away with no answer is asked again`() {
        assertTrue("the first question", phoneAsksAgain(explainBefore = false, explainAfter = false, answeredAfterMs = shown))
        assertTrue("a later one", phoneAsksAgain(explainBefore = true, explainAfter = true, answeredAfterMs = shown))
    }

    @Test
    fun `a no the phone gives by itself is a block`() =
        assertFalse(phoneAsksAgain(explainBefore = false, explainAfter = false, answeredAfterMs = unseen))

    @Test
    fun `the line between them is the time no question could be seen and put away in`() {
        assertFalse(phoneAsksAgain(explainBefore = false, explainAfter = false, answeredAfterMs = UNSEEN_MS - 1))
        assertTrue(phoneAsksAgain(explainBefore = false, explainAfter = false, answeredAfterMs = UNSEEN_MS))
    }
}
