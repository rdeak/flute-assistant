// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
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

    private fun show(locale: Locale = Locale.ENGLISH) {
        compose.setContent {
            LocaleProvider(locale) {
                var open by remember { mutableStateOf(false) }
                CreditsLogo(isOpen = open, onOpenChange = { open = it }, onLibrary = { asked += it }, onOpenFile = { filesAsked++ })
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

    @Test
    fun the_website_address_is_plain_text_so_a_child_cannot_leave_the_app() {
        show()
        logo().performTouchInput { longClick() }
        website().assertHasNoClickAction()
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
        show(Locale("hr"))
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Verzija", substring = true).assertIsDisplayed()
    }

    @Test
    fun the_credits_attribute_the_android_robot() {
        show()
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Creative Commons 3.0 Attribution", substring = true).assertIsDisplayed()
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
        show(Locale("hr"))
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Autorska prava", substring = true).assertIsDisplayed()
        compose.onNodeWithText("U redu").assertIsDisplayed()
    }

    // ---- The Tune library (stage 2, spec "The credits"): one button, the one way out of the app ----

    @Test
    fun the_library_button_stands_under_the_address() {
        show()
        logo().performTouchInput { longClick() }
        val button = library().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(button.top >= website().fetchSemanticsNode().boundsInRoot.bottom)
        assertTrue(button.bottom <= holder().fetchSemanticsNode().boundsInRoot.top)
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
        show(Locale("hr"))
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
        show(Locale("hr"))
        logo().performTouchInput { longClick() }
        compose.onNodeWithText("Otvori datoteku s pjesmom", substring = true).assertIsDisplayed()
    }
}
