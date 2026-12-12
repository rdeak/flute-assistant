// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The flute's Load drawer's 🌍 (since 2026-12-11; the credits' Tune library from stage 2 until then) and the credits' address
 * open a page in the phone's browser; with no browser it does nothing. A context that records what it is asked to start stands in for the phone, on the JVM and on
 * the emulator alike, so no browser opens during a test.
 */
@RunWith(AndroidJUnit4::class)
class BrowserTest {
    private val target: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun it_starts_a_view_of_the_address() {
        val started = mutableListOf<Intent>()
        val phone = object : ContextWrapper(target) {
            override fun startActivity(intent: Intent) {
                started += intent
            }
        }
        assertTrue(phone.openInBrowser("https://flute-assistant.bertlab.hr/tunes/"))
        val view = started.single()
        assertEquals(Intent.ACTION_VIEW, view.action)
        assertEquals(Uri.parse("https://flute-assistant.bertlab.hr/tunes/"), view.data)
    }

    @Test
    fun with_no_browser_it_says_so_and_does_nothing() {
        val phone = object : ContextWrapper(target) {
            override fun startActivity(intent: Intent) = throw ActivityNotFoundException("no browser")
        }
        assertFalse(phone.openInBrowser("https://flute-assistant.bertlab.hr/tunes/"))
    }
}
