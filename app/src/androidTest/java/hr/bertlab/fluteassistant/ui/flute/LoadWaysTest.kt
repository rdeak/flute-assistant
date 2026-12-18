// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.LocaleList
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Load drawer's two ways out (since 2026-12-11, plan Task 21): 🌍 says the pick, then opens the website's tunes page in
 * the phone's browser, in the app's language, and says whether a browser took it; 📂 says the pick, then opens Android's file
 * picker. A context that records what it is asked to start stands in for the phone (as `BrowserTest`'s), so no browser
 * opens during a test.
 */
@RunWith(AndroidJUnit4::class)
class LoadWaysTest {

    @get:Rule
    val compose = createComposeRule()

    /** What happened, in order: the picks, whether the library opened, the picker asked for, the activities started. */
    private val said = mutableListOf<String>()
    private val started = mutableListOf<Intent>()

    private lateinit var ways: LoadWays

    /** The phone's language: held in state so a test can change it under the one composition. */
    private var language by mutableStateOf(Locale.ENGLISH)

    /** The ways under a phone in [locale] that has a browser, or [none]; the view model's pick [acts], or does nothing. */
    private fun show(locale: Locale = Locale.ENGLISH, none: Boolean = false, acts: Boolean = true) {
        language = locale
        compose.setContent {
            LocaleProvider(language) {
                val inner = LocalContext.current
                val phone: Context = object : ContextWrapper(inner) {
                    override fun startActivity(intent: Intent) {
                        if (none) throw ActivityNotFoundException("no browser")
                        started += intent
                        said += "started"
                    }
                }
                CompositionLocalProvider(LocalContext provides phone) {
                    ways = rememberLoadWays(
                        pick = {
                            said += "pick ${it.name}"
                            acts
                        },
                        libraryOpened = { said += "opened $it" },
                        openFile = { said += "picker" },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun the_website_way_picks_web_opens_the_tunes_page_in_the_apps_language_and_says_it_opened() {
        show()
        compose.runOnIdle { ways.web() }
        assertEquals(listOf("pick WEB", "started", "opened true"), said)
        val view = started.single()
        assertEquals(Intent.ACTION_VIEW, view.action)
        assertEquals(Uri.parse("https://flute-assistant.bertlab.hr/tunes/"), view.data)
    }

    @Test
    fun in_croatian_the_website_way_opens_the_croatian_tunes_page() {
        show(Locale.forLanguageTag("hr"))
        compose.runOnIdle { ways.web() }
        assertEquals(Uri.parse("https://flute-assistant.bertlab.hr/hr/tunes/"), started.single().data)
    }

    /** German, Spanish, Italian and French open their own tunes pages, as Croatian does (the website speaks the four since 2026-12-18). */
    @Test
    fun in_the_four_other_languages_the_website_way_opens_that_languages_tunes_page() {
        show()
        for (code in listOf("de", "es", "it", "fr")) {
            compose.runOnIdle { language = Locale.forLanguageTag(code) }
            compose.waitForIdle()
            started.clear()
            compose.runOnIdle { ways.web() }
            assertEquals(code, Uri.parse("https://flute-assistant.bertlab.hr/$code/tunes/"), started.single().data)
        }
    }

    /** Each language opens the page its own resources name (`credits_library_url`): every language but English its own. */
    @Test
    fun in_every_language_the_website_way_opens_that_languages_tunes_page() {
        show()
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        for (each in APP_LOCALES) {
            compose.runOnIdle { language = each }
            compose.waitForIdle()
            val expected = base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocales(LocaleList(each)) })
                .resources.getString(R.string.credits_library_url)
            started.clear()
            compose.runOnIdle { ways.web() }
            assertEquals("the tunes page in ${each.language}", Uri.parse(expected), started.single().data)
        }
    }

    @Test
    fun with_no_browser_the_website_way_says_it_did_not_open() {
        show(none = true)
        compose.runOnIdle { ways.web() }
        assertEquals(listOf("pick WEB", "opened false"), said)
    }

    @Test
    fun the_file_way_picks_file_then_opens_the_picker() {
        show()
        compose.runOnIdle { ways.file() }
        assertEquals(listOf("pick FILE", "picker"), said)
        assertEquals("no browser for a file", 0, started.size)
    }

    /**
     * A second tap in the same frame (two fingers, or a child pressing again), after the first closed the drawer: the view
     * model's pick does nothing and says so, and neither the browser nor the picker opens (the final review, Minor 1).
     */
    @Test
    fun a_pick_that_did_nothing_opens_neither_the_browser_nor_the_picker() {
        show(acts = false)
        compose.runOnIdle {
            ways.web()
            ways.file()
        }
        assertEquals(listOf("pick WEB", "pick FILE"), said)
        assertEquals("no browser", 0, started.size)
    }
}
