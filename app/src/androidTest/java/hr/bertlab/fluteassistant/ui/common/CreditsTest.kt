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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.APP_LOCALES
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

    /** The addresses a tap on the website's address asked to open. */
    private val websites = mutableListOf<String>()

    /** How often the robot was asked for help. */
    private var helps = 0

    private fun show(locale: Locale = Locale.ENGLISH) {
        compose.setContent {
            LocaleProvider(locale) {
                var open by remember { mutableStateOf(false) }
                CreditsLogo(
                    isOpen = open,
                    onOpenChange = { open = it },
                    onHelp = { helps++ },
                    onWebsite = { websites += it },
                )
            }
        }
    }

    /** The robot, by its name in English or Croatian. */
    private fun logo() = compose.onNode(hasContentDescription("Help") or hasContentDescription("Pomoć"))

    private fun holder() = compose.onNodeWithText("Bertlab d.o.o.", substring = true)

    private fun website() = compose.onNodeWithText("flute-assistant.bertlab.hr")

    @Test
    fun a_tap_on_the_logo_asks_for_help_and_opens_no_credits() {
        show()
        logo().performTouchInput { click() }
        holder().assertDoesNotExist()
        assertEquals(1, helps)
    }

    @Test
    fun a_long_press_shows_who_holds_the_copyright() {
        show()
        logo().performTouchInput { longClick() }
        holder().assertIsDisplayed()
        assertEquals("a long press is not the tap", 0, helps)
    }

    @Test
    fun a_screen_reader_hears_a_button_with_both_ways() {
        show()
        logo().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        logo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, helps)
        compose.onNodeWithText("?").assertDoesNotExist()
        logo().performSemanticsAction(SemanticsActions.OnLongClick)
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
    }

    @Test
    fun in_croatian_the_website_is_its_croatian_home_page() {
        show(Locale.forLanguageTag("hr"))
        logo().performTouchInput { longClick() }
        website().performClick()
        assertEquals(listOf("https://flute-assistant.bertlab.hr/hr/"), websites)
    }

    /**
     * The website speaks the four languages added on 2026-12-17 since 2026-12-18 (German, Spanish, Italian, French): in each of them
     * a tap on the address asks for that language's home page, as Croatian's asks for `/hr/` above.
     */
    @Test
    fun in_the_four_other_languages_the_website_is_that_languages_home_page() {
        var locale by mutableStateOf(Locale.ENGLISH)
        compose.setContent {
            LocaleProvider(locale) {
                UprightHost(DpSize(411.dp, 900.dp)) {
                    CreditsCard(
                        words = creditsWords("2.0.2"),
                        onClose = {},
                        onWebsite = { websites += it },
                        modifier = Modifier.padding(horizontal = TabSide).fillMaxWidth(),
                    )
                }
            }
        }
        for (language in APP_LOCALES.filter { it.language != "en" && it.language != "hr" }) {
            websites.clear()
            compose.change { locale = language }
            website().performClick()
            assertEquals(language.language, listOf("https://flute-assistant.bertlab.hr/${language.language}/"), websites.toList())
        }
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
    fun the_credits_leave_out_the_license() {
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
     * (2026-12-09): the line names both, its makers and the license.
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

    /**
     * Since 2026-12-11 (the redesign's stage 6; spec, "The credits lose the 🌍 Tune library button and the 📂 Open a tune file
     * button") the website's tunes page and the file picker are the flute's Load drawer's: the credits keep the address.
     */
    @Test
    fun the_credits_hold_no_way_to_the_web_but_the_address_and_no_file_button() {
        show()
        logo().performTouchInput { longClick() }
        holder().assertIsDisplayed()
        compose.onNodeWithText("Tune library", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Open a tune file", substring = true).assertDoesNotExist()
        website().performClick()
        assertEquals(listOf("https://flute-assistant.bertlab.hr/"), websites)
    }

    // ---- The card ----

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

    /**
     * A 360 dp phone at twice the text, in every language: every word whole, and OK's word inside OK (the two buttons over the small
     * print went on 2026-12-11). English's and Croatian's word for OK is typed; the other four's is read from their resources.
     */
    @Test
    fun every_word_fits_at_twice_the_text_on_a_small_phone_in_every_language() {
        var locale by mutableStateOf(Locale.ENGLISH)
        compose.setContent {
            LocaleProvider(locale) {
                UprightHost(DpSize(360.dp, 900.dp), fontScale = 2f) {
                    CreditsCard(
                        words = creditsWords("2.0.2"),
                        onClose = {},
                        onWebsite = {},
                        modifier = Modifier.padding(horizontal = TabSide).fillMaxWidth(),
                    )
                }
            }
        }
        val typed = mapOf("en" to "OK", "hr" to "U redu")
        val misses = mutableListOf<String>()
        for (language in APP_LOCALES) {
            val word = typed[language.language] ?: resourcesIn(language).getString(R.string.credits_done)
            compose.change { locale = language }
            val case = language.language
            runCatching {
                val text = compose.onNodeWithText(word, useUnmergedTree = true)
                assertWhole("$word in $case", text, textScale = 2f)
                val inner = text.fetchSemanticsNode().boundsInRoot
                val outer = compose.onNode(hasClickAction() and hasText(word)).fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "$word in $case: $inner is outside its button $outer",
                    inner.left >= outer.left - 1 && inner.right <= outer.right + 1 &&
                        inner.top >= outer.top - 1 && inner.bottom <= outer.bottom + 1,
                )
                val words = resourcesIn(language)
                assertWhole("the robot's line in $case", compose.onNodeWithText(words.getString(R.string.credits_android_robot), substring = true), textScale = 2f)
                assertWhole("the flute's line in $case", compose.onNodeWithText(words.getString(R.string.credits_flute_sound), substring = true), textScale = 2f)
            }.onFailure { misses += "$case: ${it.message ?: it}" }
        }
        assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

}
