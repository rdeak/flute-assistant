// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What Compose tells a screen reader about a tab's one line ([AnnouncedLine], 2026-12-02), read from the events
 * themselves: the tree tests see the words a line holds, and the final review found a line whose words were right in the
 * tree but whose coming was never told. A screen reader is on (the shadow of the accessibility manager) and the line
 * stands in a view that keeps every event Compose sends up.
 */
@RunWith(AndroidJUnit4::class)
class AnnouncedLineEventsTest : SentEventsTestBase() {

    private var line by mutableStateOf("🪈 Get ready: C4")

    private fun show(sayOnArrival: Boolean = false, steadyMillis: Long = 0) = showRecording {
        AnnouncedLine(text = rememberSteady(line, steadyMillis), sayOnArrival = sayOnArrival) { hidden ->
            Text(line, modifier = hidden)
        }
    }

    @Test
    fun a_line_said_on_arrival_is_told_to_a_screen_reader() {
        show(sayOnArrival = true)
        pass(SAY_ANEW_MS + 300)
        assertTrue("told \"Get ready: C4\" as it came: $sent", told("Get ready: C4"))
    }

    @Test
    fun a_line_not_said_on_arrival_is_told_only_when_its_words_change() {
        show()
        pass(SAY_ANEW_MS + 300)
        assertFalse("not told as it came: $sent", told("Get ready: C4"))
        line = "📱 Come closer to the phone"
        pass(300)
        assertTrue("told the new words: $sent", told("Come closer to the phone"))
    }

    @Test
    fun a_held_line_s_flicker_is_never_told_and_its_settled_change_is() {
        line = "⬆️ A little higher"
        show(steadyMillis = 1000)
        pass(300)
        line = "🎉 Perfect!"
        pass(400)
        line = "⬆️ A little higher"
        pass(2000)
        assertFalse("the flicker was not told: $sent", told("Perfect!"))
        line = "🎉 Perfect!"
        pass(1300)
        assertTrue("the settled line was told: $sent", told("Perfect!"))
    }
}
