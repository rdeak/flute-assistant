// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A file opened with the app, once the flute has dealt with it (`FluteUiState.fileCame`, since 2026-12-10): the credits and
 * the language list close, the flute tab shows and the flute is told it was shown (Review focus 4 of the redesign's plan,
 * the frame's half; the final review of stage 2 found it tested only by hand). `MainScreen` needs Hilt view models, so this
 * composes its [FileCameEffect] as `MainScreen` does.
 */
@RunWith(AndroidJUnit4::class)
class FileCameTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun a_file_closes_the_credits_and_the_language_list_shows_the_flute_and_says_so_once() {
        var came by mutableStateOf(false)
        var shown = 0
        var seen = 0
        val panels = BarPanels(creditsOpen = true).apply { languageOpen = true }
        compose.setContent {
            FileCameEffect(
                came = came,
                panels = panels,
                showFlute = { shown++ },
                seen = {
                    seen++
                    came = false // as the view model's fileSeen
                },
            )
        }
        compose.waitForIdle()
        assertEquals("nothing before a file", 0, shown)
        assertEquals(true, panels.creditsOpen)

        compose.runOnIdle { came = true }
        compose.waitForIdle()
        assertFalse(panels.creditsOpen)
        assertFalse(panels.languageOpen)
        assertEquals(1, shown)
        assertEquals(1, seen)

        // The next file does it again.
        compose.runOnIdle {
            panels.creditsOpen = true
            came = true
        }
        compose.waitForIdle()
        assertFalse(panels.creditsOpen)
        assertEquals(2, shown)
        assertEquals(2, seen)
    }
}
