// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class CreditsTest {

    @get:Rule
    val compose = createComposeRule()

    /** The addresses the credits' Tune library asked to open. */
    private val asked = mutableListOf<String>()

    /** How often the credits asked for a tune file to be picked. */
    private var filesAsked = 0

    /** The addresses a tap on the website's address asked to open. */
    private val websites = mutableListOf<String>()

    private fun show(locale: Locale = Locale.ENGLISH) {
        compose.setContent {
            LocaleProvider(locale) {
                var open by remember { mutableStateOf(false) }
                CreditsLogo(
                    isOpen = open,
                    onOpenChange = { open = it },
                    onLibrary = { asked += it },
                    onOpenFile = { filesAsked++ },
                    onWebsite = { websites += it },
                )
            }
        }
    }

    private fun library() = compose.onNodeWithText("Tune library", substring = true)

    private fun openFile() = compose.onNodeWithText("Open a tune file", substring = true)

    private fun logo() = compose.onNodeWithContentDescription("Flute Assistant")

    private fun holder() = compose.onNodeWithText("Bertlab d.o.o.", substring = true)

    private fun website() = compose.onNodeWithText("flute-assistant.bertlab.hr")

    @Test
    fun a_tap_on_the_logo_opens_nothing() {
        show()
        logo().performTouchInput { click() }
        holder().assertDoesNotExist()
    }

    @Test
    fun a_long_press_shows_who_holds_the_copyright() {
        show()
        logo().performTouchInput { longClick() }
        holder().assertIsDisplayed()
    }

    @Test
    fun the_credits_leave_out_the_repository_address() {
        show()
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("github.com/rdeak/", substring = true).assertDoesNotExist()
    }

    @Test
    fun a_long_press_shows_the_installed_version() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val version = app.packageManager.getPackageInfo(app.packageName, 0).versionName
        show()
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Version $version").assertIsDisplayed()
    }

    @Test
    fun a_long_press_shows_the_website_address() {
        show()
        logo().performTouchInput { longClick() }
        website().assertIsDisplayed()
    }

    /** The user, 2026-11-28: "make web page clickable to open in browser" (it was plain text until then). */
    @Test
    fun a_tap_on_the_website_address_asks_for_the_home_page() {
        show()
        logo().performTouchInput { longClick() }
        website().performClick()
        assertEquals(listOf("https://flute-assistant.bertlab.hr/"), websites)
        assertTrue("no library address is asked for", asked.isEmpty())
    }

    @Test
    fun in_croatian_the_website_is_its_croatian_home_page() {
        show(Locale.forLanguageTag("hr"))
        logo().performTouchInput { longClick() }
        website().performClick()
        assertEquals(listOf("https://flute-assistant.bertlab.hr/hr/"), websites)
    }

    @Test
    fun the_website_address_is_big_enough_to_tap() {
        show()
        logo().performTouchInput { longClick() }
        val height = website().fetchSemanticsNode().boundsInRoot.height / compose.density.density
        assertTrue("the address is $height dp tall", height >= 48f - 0.5f)
    }

    @Test
    fun the_website_comes_above_the_copyright() {
        show()
        logo().performTouchInput { longClick() }
        val site = website().fetchSemanticsNode().boundsInRoot.top
        val copyright = holder().fetchSemanticsNode().boundsInRoot.top
        assertTrue(site < copyright)
    }

    @Test
    fun the_credits_leave_out_the_privacy_policy() {
        show()
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Privacy", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun the_credits_leave_out_the_licence() {
        show()
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("General Public License", substring = true).assertDoesNotExist()
        compose.onNodeWithText("gnu.org", substring = true).assertDoesNotExist()
    }

    @Test
    fun the_version_is_in_croatian_on_a_croatian_phone() {
        show(Locale.forLanguageTag("hr"))
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Verzija", substring = true).assertIsDisplayed()
    }

    @Test
    fun the_credits_attribute_the_android_robot() {
        show()
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Creative Commons 3.0 Attribution", substring = true).assertIsDisplayed()
    }

    /**
     * The flute's sound is the flute of the soundfont MuseScore General (MIT, since 2026-11-30), and the piano's its piano
     * (2026-12-09): the line names both, its makers and the licence.
     */
    @Test
    fun the_credits_attribute_the_flute_s_sound() {
        show()
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("MuseScore General, a soundfont by Frank Wen, Michael Cowgill and S. Christian Collins", substring = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("The flute's and the piano's sounds", substring = true).assertIsDisplayed()
        compose.onNodeWithText("used under the MIT License", substring = true).assertIsDisplayed()
    }

    @Test
    fun the_flute_s_credit_speaks_croatian() {
        show(Locale.forLanguageTag("hr"))
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Zvukovi flaute i klavira su iz zbirke zvukova MuseScore General", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Frank Wen, Michael Cowgill i S. Christian Collins", substring = true).assertIsDisplayed()
        compose.onNodeWithText("licencije MIT", substring = true).assertIsDisplayed()
    }

    @Test
    fun ok_closes_the_credits() {
        show()
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("OK").performClick()
        holder().assertDoesNotExist()
    }

    @Test
    fun a_screen_reader_can_open_the_credits() {
        show()
        logo().performSemanticsAction(SemanticsActions.OnLongClick)
        holder().assertIsDisplayed()
    }

    @Test
    fun the_credits_are_in_croatian_on_a_croatian_phone() {
        show(Locale.forLanguageTag("hr"))
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Autorska prava", substring = true).assertIsDisplayed()
        compose.onNodeWithText("U redu").assertIsDisplayed()
    }

    // ---- The Tune library (stage 2, spec "The credits"): one button, the one way out of the app ----

    /** Version A of 2026-11-28: the two buttons under the name, the small print (the address first) under them. */
    @Test
    fun the_buttons_stand_above_the_small_print() {
        show()
        logo().performTouchInput { longClick() }
        val button = library().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(button.bottom <= website().fetchSemanticsNode().boundsInRoot.top)
        assertTrue(button.bottom <= holder().fetchSemanticsNode().boundsInRoot.top)
    }

    /** As wide as a tab's column (the window less 20 dp a side), at most the upright phone's 372 dp. */
    @Test
    fun the_card_is_a_tab_s_column_wide() {
        show()
        logo().performTouchInput { longClick() }
        val screen = InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration.screenWidthDp
        val card = minOf(screen - 40, 372)
        val ok = compose.onNode(hasClickAction() and hasText("OK")).fetchSemanticsNode().boundsInRoot.width / compose.density.density
        // OK fills the card less its 20 dp padding a side.
        assertEquals((card - 40).toFloat(), ok, 1.5f)
    }

    /** A 360 dp phone at twice the text: every word whole, and each button's words inside the button. */
    @Test
    fun every_word_fits_at_twice_the_text_on_a_small_phone() {
        var locale by mutableStateOf(Locale.ENGLISH)
        compose.setContent {
            LocaleProvider(locale) {
                UprightHost(DpSize(360.dp, 900.dp), fontScale = 2f) {
                    CreditsCard(
                        words = creditsWords("2.0.2"),
                        onClose = {},
                        onLibrary = {},
                        onWebsite = {},
                        onOpenFile = {},
                        modifier = Modifier.padding(horizontal = TabSide).fillMaxWidth(),
                    )
                }
            }
        }
        val words = mapOf(
            Locale.ENGLISH to listOf("Tune library", "Open a tune file", "OK"),
            Locale.forLanguageTag("hr") to listOf("Knjižnica pjesama", "Otvori datoteku s pjesmom", "U redu"),
        )
        for ((language, buttons) in words) {
            compose.runOnIdle { locale = language }
            compose.waitForIdle()
            for (word in buttons) {
                val text = compose.onNodeWithText(word, useUnmergedTree = true)
                assertWhole("$word in $language", text, textScale = 2f)
                val inner = text.fetchSemanticsNode().boundsInRoot
                val outer = compose.onNode(hasClickAction() and hasText(word)).fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "$word in $language: $inner is outside its button $outer",
                    inner.left >= outer.left - 1 && inner.right <= outer.right + 1 &&
                        inner.top >= outer.top - 1 && inner.bottom <= outer.bottom + 1,
                )
            }
            assertWhole("the robot's line in $language", compose.onNodeWithText("Creative Commons 3.0", substring = true), textScale = 2f)
            assertWhole("the flute's line in $language", compose.onNodeWithText("MuseScore General", substring = true), textScale = 2f)
        }
    }

    /** The ↗ is drawn, not spoken: a screen reader hears the library button's words alone. */
    @Test
    fun the_library_s_arrow_is_not_read() {
        show()
        logo().performTouchInput { longClick() }
        val node = compose.onNode(hasClickAction() and hasText("Tune library", substring = true)).fetchSemanticsNode()
        assertEquals(listOf("Tune library"), node.config[SemanticsProperties.Text].map { it.text })
        assertFalse(SemanticsProperties.ContentDescription in node.config)
    }

    @Test
    fun a_tap_asks_for_the_library_s_address_in_the_app_s_language() {
        show()
        logo().performTouchInput { longClick() }
        library().performClick()
        assertEquals(listOf("https://flute-assistant.bertlab.hr/tunes/"), asked)
    }

    @Test
    fun in_croatian_the_library_is_its_croatian_page() {
        show(Locale.forLanguageTag("hr"))
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Knjižnica pjesama", substring = true).performClick()
        assertEquals(listOf("https://flute-assistant.bertlab.hr/hr/tunes/"), asked)
    }

    // ---- Open a tune file (after stage 2's last gate, the user: "add button for loading musicxml files from device") ----

    @Test
    fun the_file_button_stands_under_the_library_button() {
        show()
        logo().performTouchInput { longClick() }
        val button = openFile().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(button.top >= library().fetchSemanticsNode().boundsInRoot.bottom)
        assertTrue(button.bottom <= holder().fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun a_tap_on_the_file_button_asks_for_a_file_once() {
        show()
        logo().performTouchInput { longClick() }
        openFile().performClick()
        assertEquals(1, filesAsked)
        assertTrue("no address is asked for", asked.isEmpty())
    }

    @Test
    fun in_croatian_the_file_button_says_so() {
        show(Locale.forLanguageTag("hr"))
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Otvori datoteku s pjesmom", substring = true).assertIsDisplayed()
    }
}
