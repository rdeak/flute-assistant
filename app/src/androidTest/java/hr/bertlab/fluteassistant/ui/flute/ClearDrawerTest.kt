// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.
package hr.bertlab.fluteassistant.ui.flute

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.assertWholeWords
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The drawer a 🗑️ of the first screen opens (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`, "The
 * drawer"): one line that asks, a red 🗑️ Erase and a white ↩️ Keep, and under them what goes. Back, the scrim and a swipe
 * down dismiss it with nothing erased.
 */
@RunWith(AndroidJUnit4::class)
class ClearDrawerTest {

    @get:Rule
    val compose = createComposeRule()

    private val back = BackKey()
    private var erases = 0
    private var keeps = 0
    private var dismissals = 0

    private val hr = Locale.forLanguageTag("hr")

    private data class Frame(val what: ClearWhat, val size: DpSize, val phone: Phone?, val locale: Locale, val fontScale: Float)

    private var frame: MutableState<Frame>? = null

    private fun show(
        what: ClearWhat = ClearWhat.ALL,
        size: DpSize = DpSize(412.dp, 653.dp),
        phone: Phone? = null,
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
    ) {
        val next = Frame(what, size, phone, locale, fontScale)
        frame?.let { shown ->
            compose.runOnIdle { shown.value = next }
            compose.waitForIdle()
            return
        }
        val shown = mutableStateOf(next).also { frame = it }
        compose.setContent {
            back.Watch()
            val now = shown.value
            LocaleProvider(now.locale) {
                val content = @androidx.compose.runtime.Composable {
                    Box(Modifier.fillMaxSize().testTag(ROOM)) {
                        ClearDrawer(what = now.what, onErase = { erases++ }, onKeep = { keeps++ }, onDismiss = { dismissals++ })
                    }
                }
                val phone = now.phone
                if (phone != null) SidewaysHost(phone.width, phone.height, now.fontScale) { content() } else UprightHost(now.size, now.fontScale) { content() }
            }
        }
        compose.waitForIdle()
    }

    private fun drawer(title: String) = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title))

    @Test
    fun the_whole_tunes_drawer_asks_and_its_tiles_erase_and_keep() {
        show(ClearWhat.ALL)
        drawer("Erase the whole tune").assertExists()
        compose.onNodeWithText("🗑️ Erase the whole tune?").assertExists()
        compose.onNodeWithText("🪈 and 🎹").assertExists()
        // To a screen reader the lines' own words (the final review of stage 2: "🪈" has no name on an older phone).
        compose.onNodeWithContentDescription("Erase the whole tune?").assertExists()
        compose.onNodeWithContentDescription("The flute and the piano").assertExists()
        compose.onNodeWithText("Erase", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Erase").assertHasClickAction().performClick()
        assertEquals(1, erases)
        compose.onNodeWithText("Keep").assertHasClickAction().performClick()
        assertEquals(1, keeps)
        assertEquals(1, erases)
        assertEquals(0, dismissals)
    }

    @Test
    fun the_pianos_drawer_says_the_flute_stays() {
        show(ClearWhat.PIANO)
        drawer("Erase the piano").assertExists()
        compose.onNodeWithText("🗑️ Erase the piano?").assertExists()
        compose.onNodeWithText("🪈 stays").assertExists()
        compose.onNodeWithText("🪈 and 🎹").assertDoesNotExist()
        compose.onNodeWithContentDescription("Erase the piano?").assertExists()
        compose.onNodeWithContentDescription("The flute stays").assertExists()
    }

    @Test
    fun in_croatian_the_drawer_reads_as_drawn() {
        show(ClearWhat.ALL, locale = hr)
        compose.onNodeWithText("🗑️ Obrisati cijelu pjesmicu?").assertExists()
        compose.onNodeWithText("Obriši").assertExists()
        compose.onNodeWithText("Ostavi").assertExists()
        compose.onNodeWithText("🪈 i 🎹").assertExists()
        compose.onNodeWithContentDescription("Obrisati cijelu pjesmicu?").assertExists()
        compose.onNodeWithContentDescription("Flauta i klavir").assertExists()
        show(ClearWhat.PIANO, locale = hr)
        compose.onNodeWithText("🗑️ Obrisati klavir?").assertExists()
        compose.onNodeWithText("🪈 ostaje").assertExists()
        compose.onNodeWithContentDescription("Obrisati klavir?").assertExists()
        compose.onNodeWithContentDescription("Flauta ostaje").assertExists()
    }

    @Test
    fun back_and_the_scrim_dismiss_it_and_erase_nothing() {
        show()
        back.press(compose)
        assertEquals(1, dismissals)
        compose.onNodeWithTag(ROOM).performTouchInput { click(Offset(centerX, 20f)) }
        assertEquals(2, dismissals)
        assertEquals(0, erases + keeps)
    }

    /** The words of [locale]'s own resources: what the drawer shows when the phone speaks it. */
    private fun resources(locale: Locale): Resources {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        return base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocales(LocaleList(locale)) }).resources
    }

    /** Every line of both drawers, and both tiles, whole in each of the app's languages, on a 360 dp phone at twice the text and on its side. */
    @Test
    fun every_word_is_whole_in_every_language_at_360_dp_wide_and_twice_the_text_and_on_its_side() {
        val lines = mapOf(
            ClearWhat.ALL to listOf(R.string.flute_clear_all_ask, R.string.flute_clear_all_note),
            ClearWhat.PIANO to listOf(R.string.flute_clear_piano_ask, R.string.flute_clear_piano_note),
        )
        val misses = mutableListOf<String>()
        for (language in APP_LOCALES) {
            val words = resources(language)
            for (what in ClearWhat.entries) {
                for ((case, place) in listOf("360 dp, twice the text" to 2f, "640 x 360 on its side" to 1f)) {
                    if (place == 2f) show(what, size = DpSize(360.dp, 618.dp), locale = language, fontScale = 2f) else show(what, phone = Phone(640, 360), locale = language)
                    (lines.getValue(what) + listOf(R.string.flute_clear_erase, R.string.flute_clear_keep)).map { words.getString(it) }.forEach {
                        runCatching { compose.assertWholeWords("${language.language}, $what, $case", it) }.onFailure { error -> misses += error.message ?: error.toString() }
                    }
                }
            }
        }
        assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

    private companion object {
        const val ROOM = "room"
    }
}
