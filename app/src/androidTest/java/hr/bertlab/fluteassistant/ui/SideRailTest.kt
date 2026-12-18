// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import android.app.UiAutomation
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onSiblings
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.common.AppLanguage
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.assertTabFits
import hr.bertlab.fluteassistant.ui.common.assertTabsStandAlike
import hr.bertlab.fluteassistant.ui.common.needsDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class SideRailTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var selected by mutableStateOf(AppTab.FLUTE)

    /** The rail's height once it is on the screen, for a test that changes it ([railIs]); until then [show]'s own. */
    private var railHeight by mutableStateOf<Int?>(null)

    /** The words' language and the text size, [show]'s until a test changes them on the screen. */
    private var railLocale by mutableStateOf(Locale.ENGLISH)
    private var railFontScale by mutableStateOf(1f)

    private fun show(
        height: Int = 411,
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
        drumBeating: Boolean = false,
        width: Int = 915,
    ) {
        railLocale = locale
        railFontScale = fontScale
        compose.setContent {
            LocaleProvider(railLocale) {
                SidewaysHost(width = width, height = railHeight ?: height, fontScale = railFontScale) {
                    // In a Row as in MainScreen: the host alone would stretch it to its own width.
                    Row {
                        SideRail(
                            selected = selected,
                            onSelect = { selected = it },
                            drumBeating = drumBeating,
                            beatPulse = 0L,
                            modifier = Modifier.testTag(RAIL),
                        )
                    }
                }
            }
        }
    }

    private fun logo() = compose.onNodeWithContentDescription("Flute Assistant")

    /** The bottom is a number, not `assertIsDisplayed`: an upright emulator has room past the forced height. */
    private fun assertTheFlagAndItsShadowEndInside(height: Int, button: String = "Language") {
        val flag = compose.onNodeWithContentDescription(button).assertIsDisplayed()
        val bottom = flag.getUnclippedBoundsInRoot().bottom + FLAG_SHADOW
        assertTrue("the flag ends at $bottom", bottom <= height.dp)
    }

    /** The app's words in [language]: what a test asks of a language it has no typed copy of is read here, never typed. */
    private fun resources(language: Locale): Resources {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val configuration = Configuration(base.resources.configuration).apply { setLocales(LocaleList(language)) }
        return base.createConfigurationContext(configuration).resources
    }

    /**
     * Runs [check] on the rail once for each of the app's languages ([APP_LOCALES]), the words moved to that language through state (a
     * rule allows one `setContent` a test), and fails at the end with every language that missed.
     */
    private fun forEveryLanguage(check: (Locale) -> Unit) {
        val misses = mutableListOf<String>()
        for (language in APP_LOCALES) {
            compose.runOnIdle { railLocale = language }
            compose.waitForIdle()
            runCatching { check(language) }.onFailure { misses += "${language.language}: ${it.message ?: it}" }
        }
        assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

    /**
     * Every language's words stand whole under their pills on a rail [height] tall in a window [width] wide, at each of [fontScales]
     * (the first is the one the rail is shown at), and with [withFlag] the flag and its shadow end inside it too, the button named as that
     * language names it.
     */
    private fun assertTheWordsStayInside(height: Int, width: Int, vararg fontScales: Float, withFlag: Boolean = true) {
        show(height = height, width = width, fontScale = fontScales.first())
        for (scale in fontScales) {
            compose.runOnIdle { railFontScale = scale }
            compose.waitForIdle()
            forEveryLanguage { language ->
                AppTab.entries.zip(tabWords(language)).forEach { (tab, word) -> compose.assertTabFits(tab, word, case = "text $scale: ") }
                if (withFlag) assertTheFlagAndItsShadowEndInside(height, button = resources(language).getString(R.string.language))
            }
        }
    }

    private fun assertEverythingOnTheRail(height: Int, railWidth: Int) {
        show(height = height)
        AppTab.entries.zip(TAB_WORDS).forEach { (tab, word) ->
            compose.onNodeWithText(word).assertIsDisplayed()
            compose.assertTabFits(tab, word)
        }
        logo().assertIsDisplayed()
        assertTheFlagAndItsShadowEndInside(height)
        compose.onNodeWithTag(RAIL).assertWidthIsEqualTo(railWidth.dp)
    }

    @Test
    fun shows_the_five_tabs_the_logo_and_the_flag() = assertEverythingOnTheRail(height = 411, railWidth = 92)

    @Test
    fun shows_the_five_tabs_the_logo_and_the_flag_on_a_short_window() = assertEverythingOnTheRail(height = 360, railWidth = 84)

    @Test
    fun tapping_a_tab_selects_it() {
        show()
        compose.onNodeWithText("Tunes").assertIsSelected()
        compose.onNodeWithText("Tuner").assertIsNotSelected().performClick()
        compose.onNodeWithText("Tuner").assertIsSelected()
        compose.onNodeWithText("Tunes").assertIsNotSelected()
        assertEquals(AppTab.TUNER, selected)
    }

    @Test
    fun a_screen_reader_hears_the_tabs_as_tabs_now_that_the_title_is_gone() {
        show()
        compose.onNodeWithText("Tunes").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
    }

    @Test
    fun the_drum_reads_playing_while_it_beats() {
        show(drumBeating = true)
        compose.onNodeWithText("Metronome")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Playing"))
    }

    @Test
    fun words_stay_inside_the_rail_in_every_language_at_large_text() = assertTheWordsStayInside(360, 915, 1.5f)

    /**
     * The largest text size, on the narrowest and shortest phone (640 x 360): the rail's words are
     * whole in every language and the flag still ends inside the rail. The words' floor is in dp, so it
     * does not double with the text, as a floor of 7 sp did ("Metronome" was cut above about 1.7 times).
     */
    @Test
    fun words_stay_inside_the_rail_in_every_language_at_the_largest_text() = assertTheWordsStayInside(360, 640, 2f)

    /**
     * Every language's words stand whole under their pills on the rail (since 2026-12-17, four more languages): at every
     * height and text size, on the narrowest phone, and the flag ends inside the rail. It reports every miss at once.
     */
    @Test
    fun every_word_stays_inside_the_rail_in_every_language() {
        show(width = 640)
        val misses = mutableListOf<String>()
        for (height in listOf(300, 320, 360, 411)) for (fontScale in listOf(1f, 1.5f, 2f)) for (locale in APP_LOCALES) {
            compose.runOnIdle {
                railHeight = height
                railFontScale = fontScale
                railLocale = locale
            }
            compose.waitForIdle()
            AppTab.entries.zip(tabWords(locale)).forEach { (tab, word) ->
                runCatching { compose.assertTabFits(tab, word, case = "$height tall, text $fontScale, ${locale.language}: ") }
                    .onFailure { misses += it.message ?: it.toString() }
            }
        }
        assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

    /**
     * A phone on its side with the display size set larger leaves a window only about 320 dp tall: five tabs' cells
     * are then about 40 dp, and the words must still stand whole under their pills (the final review, 2026-11-17; the
     * open tab's outline, which they had to clear until 2026-11-25, stands round the emoji now).
     */
    @Test
    fun words_stay_inside_the_rail_on_a_window_320_tall_in_every_language() =
        assertTheWordsStayInside(320, 640, 1f, 2f, withFlag = false)

    /**
     * The box of a tab's emoji as it is drawn: `boundsInRoot`, which counts the layer a short cell draws it smaller
     * with, as `getUnclippedBoundsInRoot` does not. The emoji has no semantics of its own but its place in its
     * tab's pill (since 2026-11-25), the word's sibling.
     */
    private fun emojiBox(word: String): DpRect = drawnBox(compose.onNodeWithText(word, useUnmergedTree = true).onSiblings()[0].onChildren()[0])

    /** The box of a tab's pill as it is drawn, the chosen colour behind the open tab's emoji (2026-11-25; yellow until 2026-12-01). */
    private fun pillBox(word: String): DpRect = drawnBox(compose.onNodeWithText(word, useUnmergedTree = true).onSiblings()[0])

    private fun drawnBox(interaction: SemanticsNodeInteraction): DpRect {
        val node = interaction.fetchSemanticsNode()
        val box = node.boundsInRoot
        return with(node.layoutInfo.density) { DpRect(box.left.toDp(), box.top.toDp(), box.right.toDp(), box.bottom.toDp()) }
    }

    private fun emojiHeight(word: String) = emojiBox(word).let { (it.bottom - it.top).value }

    private fun railIs(height: Int) {
        compose.runOnIdle { railHeight = height }
        compose.waitForIdle()
    }

    /**
     * Each tab fits its emoji to its own cell (since 2026-11-17: the rail used to work the cell out by hand and guess
     * the lines' heights): the pill around the emoji (since 2026-11-25) starts inside the cell and ends where the word
     * starts, whatever the window's height and the text size. `assertTabFits` holds the word's own end and the emoji
     * in its pill. In every language (since 2026-12-17).
     */
    private fun assertTheEmojiAndTheWordShareTheCell(height: Int, fontScale: Float = 1f) {
        show(height = height, width = 640, fontScale = fontScale)
        forEveryLanguage { locale ->
            AppTab.entries.zip(tabWords(locale)).forEach { (tab, word) ->
                val cell = compose.onNodeWithText(word).getUnclippedBoundsInRoot()
                val text = compose.onNodeWithText(word, useUnmergedTree = true).getUnclippedBoundsInRoot()
                val pill = pillBox(word)
                assertTrue("$height tall: $word's pill starts at ${pill.top}, its cell at ${cell.top}", pill.top >= cell.top - 1.dp)
                assertTrue("$height tall: $word's pill ends at ${pill.bottom}, the word starts at ${text.top}", pill.bottom <= text.top + 1.dp)
                compose.assertTabFits(tab, word)
            }
        }
    }

    @Test
    fun the_emoji_and_the_word_share_the_cell_at_360() = assertTheEmojiAndTheWordShareTheCell(height = 360)

    @Test
    fun the_emoji_and_the_word_share_the_cell_at_360_at_the_largest_text() = assertTheEmojiAndTheWordShareTheCell(height = 360, fontScale = 2f)

    @Test
    fun the_emoji_and_the_word_share_the_cell_at_411_at_the_largest_text() = assertTheEmojiAndTheWordShareTheCell(height = 411, fontScale = 2f)

    @Test
    fun the_emoji_and_the_word_share_the_cell_on_a_window_300_tall() = assertTheEmojiAndTheWordShareTheCell(height = 300)

    /**
     * Every tab stands alike in its cell (2026-11-28, as on the bar): its pill as tall and as low as every other's and
     * its word on the same line, at every height and text size, though the long words are drawn smaller.
     */
    @Test
    fun every_tab_stands_alike_in_its_cell() {
        show(width = 640)
        val misses = mutableListOf<String>()
        for (height in listOf(300, 320, 360, 411)) for (fontScale in listOf(1f, 2f)) for (locale in APP_LOCALES) {
            compose.runOnIdle {
                railHeight = height
                railFontScale = fontScale
                railLocale = locale
            }
            compose.waitForIdle()
            runCatching { compose.assertTabsStandAlike(tabWords(locale), case = "$height tall, text $fontScale, ${locale.language}: ") }
                .onFailure { misses += it.message ?: it.toString() }
        }
        assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

    /** On a window too short for the rail's cells the emoji gives way to the word. */
    @Test
    fun the_emoji_is_smaller_on_a_window_320_tall() {
        show(height = 399, width = 640)
        val withRoom = emojiHeight("Tunes")
        railIs(320)
        val short = emojiHeight("Tunes")
        assertTrue("the emoji is $short tall at 320 and $withRoom with room to spare", short < withRoom - 2f)
        assertTrue("the emoji is $short tall, no less than its floor", short >= withRoom * 0.6f - 1f)
    }

    /**
     * The emoji's size, which nothing held (the review of 2026-11-17: the documents said 20 dp on the 360 dp rail and
     * the rail drew 19). Where a cell has room to spare the emoji is its full size, the taller rail's 24 to the short
     * rail's 20. On the phones the rail was drawn for the cell leaves it no less than nine tenths at 360 (about 19 of
     * the 20 in 2026-11) and nineteen twentieths at 411 (about 23.5 of the 24).
     */
    @Test
    fun the_emoji_is_its_size_where_there_is_room_and_a_hair_less_on_the_phones_the_rail_was_drawn_for() {
        show(height = 399, width = 640) // the short rail, with room to spare
        val short = emojiHeight("Tunes")
        railIs(360)
        TAB_WORDS.forEach {
            val at360 = emojiHeight(it)
            assertTrue("$it's emoji at 360 is $at360 of $short", at360 >= short * 0.9f && at360 <= short + 0.5f)
        }
        railIs(560) // the taller rail, with room to spare
        val tall = emojiHeight("Tunes")
        assertEquals("the taller rail's emoji is 24 to the short rail's 20", short * 24 / 20, tall, 1f)
        railIs(411)
        TAB_WORDS.forEach {
            val at411 = emojiHeight(it)
            assertTrue("$it's emoji at 411 is $at411 of $tall", at411 >= tall * 0.95f && at411 <= tall + 0.5f)
        }
    }

    /**
     * At the top of its hop the metronome's drum stands its look's `hop` higher than at rest, unclipped (since
     * 2026-11-25): its line must stay under the letters of the word above, which stand on their baseline. With the bar's
     * 8 dp the short rail's drum reached the bottom of "Flauta", the tab's word then, in the emulator's render, so the
     * rail's hop is smaller. A letter's tail under the baseline, the j of "Pjesmice" (the tab's word since 2026-12-17),
     * is counted in pixels on a device below (`assertTheDrumAtTheTopOfItsHopClearsTheWordsInk`).
     */
    private fun assertTheDrumAtTheTopOfItsHopStaysUnderTheWordAbove(height: Int, look: TabLook, fontScale: Float = 1f) {
        show(height = height, width = 640, fontScale = fontScale)
        forEveryLanguage { locale ->
            val words = tabWords(locale)
            val word = compose.onNodeWithText(words[0], useUnmergedTree = true)
            val layouts = mutableListOf<TextLayoutResult>()
            word.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val baseline = with(word.fetchSemanticsNode().layoutInfo.density) { word.getUnclippedBoundsInRoot().top + layouts.single().getLineBaseline(0).toDp() }
            val top = emojiBox(words[1]).top - look.hop
            assertTrue("$height tall at $fontScale: the drum's line at the top of its hop starts at $top, ${words[0]}'s letters end at $baseline", top >= baseline)
        }
    }

    @Test
    fun the_drum_at_the_top_of_its_hop_stays_under_the_word_above_on_the_short_rail_in_every_language() =
        assertTheDrumAtTheTopOfItsHopStaysUnderTheWordAbove(height = 360, look = RailLookShort)

    @Test
    fun the_drum_at_the_top_of_its_hop_stays_under_the_word_above_on_the_short_rail_in_every_language_at_the_largest_text() =
        assertTheDrumAtTheTopOfItsHopStaysUnderTheWordAbove(height = 360, look = RailLookShort, fontScale = 2f)

    @Test
    fun the_drum_at_the_top_of_its_hop_stays_under_the_word_above_on_the_taller_rail_in_every_language() =
        assertTheDrumAtTheTopOfItsHopStaysUnderTheWordAbove(height = 411, look = RailLook)

    @Test
    fun the_drum_at_the_top_of_its_hop_stays_under_the_word_above_on_the_taller_rail_in_every_language_at_the_largest_text() =
        assertTheDrumAtTheTopOfItsHopStaysUnderTheWordAbove(height = 411, look = RailLook, fontScale = 2f)

    /**
     * The check above holds the drum to the word's baseline, and a letter with a tail hangs under it: the j of "Pjesmice",
     * the tab's word since 2026-12-17. Counted in the phone's pixels at the largest text: between the word's lowest ink
     * and the drum's highest there is more room than the hop, so the drum at the top of its hop does not touch the tail.
     */
    private fun assertTheDrumAtTheTopOfItsHopClearsTheWordsInk(height: Int, look: TabLook) {
        needsDevice()
        show(height = height, width = 640, fontScale = LARGEST_TEXT)
        forEveryLanguage { locale ->
            val words = tabWords(locale)
            val word = compose.onNodeWithText(words[0], useUnmergedTree = true).fetchSemanticsNode()
            val drum = compose.onNodeWithText(words[1], useUnmergedTree = true).onSiblings()[0].onChildren()[0].fetchSemanticsNode()
            val hop = with(word.layoutInfo.density) { look.hop.toPx() }
            // From the whole window: a capture of one node draws it on white, without the rail under it.
            val pixels = compose.onRoot().captureToImage().toPixelMap()
            val (w, d) = word.boundsInRoot to drum.boundsInRoot
            val xs = minOf(w.left, d.left).roundToInt() until maxOf(w.right, d.right).roundToInt()
            val ys = w.top.roundToInt() until d.bottom.roundToInt()
            val rail = xs.flatMap { x -> ys.map { y -> pixels[x, y] } }.groupingBy { it }.eachCount().maxBy { it.value }.key
            fun Color.isInk() = abs(red - rail.red) + abs(green - rail.green) + abs(blue - rail.blue) > 0.15f
            val inked = ys.filter { y -> xs.any { x -> pixels[x, y].isInk() } }
            val wordEnd = inked.zipWithNext().firstOrNull { (a, b) -> b != a + 1 }?.first
            val drumStart = wordEnd?.let { end -> inked.first { it > end } }
            val case = "$height tall, ${locale.language} at $LARGEST_TEXT"
            assertTrue("$case: ${words[0]}'s ink runs into the drum's, no blank row between them", wordEnd != null && drumStart != null)
            assertTrue(
                "$case: ${words[0]}'s ink ends at $wordEnd px, the drum's starts at $drumStart, and it hops ${hop.roundToInt()} px",
                drumStart!! - hop > wordEnd!!,
            )
        }
    }

    @Test
    fun the_drum_at_the_top_of_its_hop_clears_the_tail_of_the_word_above_on_the_short_rail_in_every_language() =
        assertTheDrumAtTheTopOfItsHopClearsTheWordsInk(height = 360, look = RailLookShort)

    @Test
    fun the_drum_at_the_top_of_its_hop_clears_the_tail_of_the_word_above_on_the_taller_rail_in_every_language() =
        assertTheDrumAtTheTopOfItsHopClearsTheWordsInk(height = 411, look = RailLook)

    /**
     * On a window too short for its cells the pill is laid out smaller, not drawn smaller: its outline stays the
     * 3 dp of every open tab's (a layer that scaled the whole pill drew it 2.3 dp at 320, the review of 2026-11-25).
     */
    @Test
    fun the_pill_is_laid_out_at_the_size_it_is_drawn_on_a_window_320_tall() {
        show(height = 320, width = 640)
        TAB_WORDS.forEach { word ->
            val laidOut = compose.onNodeWithText(word, useUnmergedTree = true).onSiblings()[0].getUnclippedBoundsInRoot()
            val drawn = pillBox(word)
            assertEquals("$word's pill is laid out ${laidOut.bottom - laidOut.top} tall, drawn ${drawn.bottom - drawn.top}", (laidOut.bottom - laidOut.top).value, (drawn.bottom - drawn.top).value, 0.5f)
        }
    }

    /**
     * Five tabs (since 2026-11-17) leave the taller rail's cells about 55 dp: its larger emoji and word must still fit
     * them at the largest text, in every language.
     */
    @Test
    fun words_stay_inside_the_taller_rail_in_every_language_at_the_largest_text() = assertTheWordsStayInside(411, 915, 2f, withFlag = false)

    /**
     * The flag is read from the resources the words come from, so it cannot disagree with them: the
     * button's state is the language it shows. (The test's `LocaleProvider` moves the resources with
     * the words, as the activity's do on a turn.)
     */
    @Test
    fun the_flag_names_the_language_of_the_words_in_every_language() {
        show(height = 360)
        // English's and Croatian's endonym is typed; the other four's is the one its language's entry of the list has.
        val typed = mapOf("en" to "English", "hr" to "Hrvatski")
        forEveryLanguage { language ->
            val endonym = typed[language.language] ?: AppLanguage.entries.single { it.tag == language.language }.endonym
            compose.onNodeWithContentDescription(resources(language).getString(R.string.language))
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, endonym))
        }
    }

    @Test
    fun the_language_list_opens_from_the_rail() {
        show(height = 360)
        compose.onNodeWithContentDescription("Language").performClick()
        AppLanguage.entries.forEach {
            compose.onNodeWithContentDescription(it.endonym).assertIsDisplayed()
            compose.onNodeWithText(it.endonym).assertDoesNotExist()
        }
    }

    /** Above the flag it would cover the tabs, and the menu's own margin would push it onto the flag. */
    @Test
    fun the_language_list_opens_beside_the_rail() {
        show(height = 360)
        compose.onNodeWithContentDescription("Language").performClick()
        val rail = compose.onNodeWithTag(RAIL).fetchSemanticsNode()
        val railEnd = rail.positionOnScreen.x + rail.size.width
        AppLanguage.entries.forEach {
            val flag = compose.onNodeWithContentDescription(it.endonym).fetchSemanticsNode()
            assertTrue("${it.endonym} starts at ${flag.positionOnScreen.x}, the rail ends at $railEnd", flag.positionOnScreen.x > railEnd)
        }
    }

    /**
     * The flag is sized in dp, so large text cannot grow it past its round button: at 1.5 times the
     * text size a flag of 24 sp is 36 dp and its line 43, taller than the short rail's 38 dp button.
     * A text that wants more room than its parent gives is measured at the room it is given, so too
     * big a flag shows as a box exactly as tall as the button's face; a flag that fits stands clear of it.
     */
    private fun assertTheFlagFitsItsButton(height: Int, fontScale: Float) {
        show(height = height, fontScale = fontScale)
        val button = compose.onNodeWithContentDescription("Language", useUnmergedTree = true)
        val face = button.getUnclippedBoundsInRoot()
        val flag = button.onChildren()
        flag.assertCountEquals(1)
        val box = flag[0].getUnclippedBoundsInRoot()
        assertTrue(
            "$height tall at $fontScale: the flag's box is ${box.bottom - box.top} tall, its button's face ${face.bottom - face.top}",
            box.bottom - box.top <= face.bottom - face.top - 2.dp,
        )
    }

    @Test
    fun the_flag_fits_its_button_on_the_short_rail() = assertTheFlagFitsItsButton(height = 360, fontScale = 1f)

    @Test
    fun the_flag_fits_its_button_on_the_short_rail_at_large_text() = assertTheFlagFitsItsButton(height = 360, fontScale = 1.5f)

    @Test
    fun the_flag_fits_its_button_on_the_rail_at_the_largest_text() {
        assertTheFlagFitsItsButton(height = 411, fontScale = 2f)
    }

    // ---- A turn between the two bars ----

    private var sideways by mutableStateOf(true)
    private val panels = BarPanels()

    /**
     * What `MainScreen` does with the bars: the rail beside the tab when the phone is on its side,
     * the title bar over it when upright, and what is open above both, so a turn between the two
     * does not close it.
     */
    private fun showBothBars(height: Int = 411, locale: Locale = Locale.ENGLISH) {
        compose.setContent {
            LocaleProvider(locale) {
                SidewaysHost(height = height, sideways = sideways) {
                    if (sideways) {
                        Row {
                            SideRail(
                                selected = selected,
                                onSelect = { selected = it },
                                drumBeating = false,
                                beatPulse = 0L,
                                panels = panels,
                            )
                        }
                    } else {
                        TitleBar(
                            tab = selected,
                            dark = false,
                            onDarkChange = {},
                            panels = panels,
                        )
                    }
                }
            }
        }
    }

    private fun turn() {
        compose.runOnIdle { sideways = !sideways }
        compose.waitForIdle()
    }

    private fun holder() = compose.onNodeWithText("Bertlab d.o.o.", substring = true)

    @Test
    fun the_credits_stay_open_when_the_phone_turns() {
        showBothBars()
        logo().performTouchInput { longClick() }
        holder().assertIsDisplayed()
        turn()
        holder().assertIsDisplayed()
        turn()
        holder().assertIsDisplayed()
        // And OK still closes them, for the next turn too.
        compose.onNodeWithText("OK").performClick()
        holder().assertDoesNotExist()
        turn()
        holder().assertDoesNotExist()
    }

    @Test
    fun the_credits_stay_shut_when_the_phone_turns() {
        showBothBars()
        turn()
        holder().assertDoesNotExist()
        turn()
        holder().assertDoesNotExist()
    }

    @Test
    fun the_language_list_stays_open_when_the_phone_turns() {
        showBothBars(height = 360)
        compose.onNodeWithContentDescription("Language").performClick()
        compose.onNodeWithContentDescription("Hrvatski").assertIsDisplayed()
        turn()
        compose.onNodeWithContentDescription("Hrvatski").assertIsDisplayed()
        turn()
        compose.onNodeWithContentDescription("Hrvatski").assertIsDisplayed()
        // Picking the language it is already in closes it, for the next turn too.
        compose.onNodeWithContentDescription("English").performClick()
        compose.onNodeWithContentDescription("Hrvatski").assertDoesNotExist()
        turn()
        compose.onNodeWithContentDescription("Hrvatski").assertDoesNotExist()
    }

    /**
     * The dialog has a window of its own, which neither the forced size nor the forced font scale
     * reaches, so this turns the real window and sets the phone's own text size: on an upright
     * emulator the credits would fit and prove nothing, and since the licence and privacy lines
     * left them (2026-11-11) they fit a short window at normal text too. The largest text on a
     * phone on its side is the case the scroll is there for. Only a device has that setting.
     */
    @Test
    fun the_credits_scroll_on_a_short_window() {
        needsDevice()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val ownTextSize = shell(automation, "settings get system font_scale")
        shell(automation, "settings put system font_scale $LARGEST_TEXT")
        automation.setRotation(UiAutomation.ROTATION_FREEZE_90)
        try {
            compose.waitUntil(ROTATION_TIMEOUT_MS) {
                val now = compose.activity.resources.configuration
                now.orientation == Configuration.ORIENTATION_LANDSCAPE && now.fontScale == LARGEST_TEXT
            }
            show(height = 360, fontScale = LARGEST_TEXT)
            logo().performTouchInput { longClick() }
            val lastLine = compose.onNodeWithText("OK")
            lastLine.assertIsNotDisplayed()
            lastLine.performScrollTo().assertIsDisplayed()
        } finally {
            // Back to what the phone had: a run without ANDROID_SERIAL also reaches a real phone.
            shell(
                automation,
                if (ownTextSize == "null" || ownTextSize.isEmpty()) {
                    "settings delete system font_scale"
                } else {
                    "settings put system font_scale $ownTextSize"
                },
            )
            automation.setRotation(UiAutomation.ROTATION_FREEZE_0)
            automation.setRotation(UiAutomation.ROTATION_UNFREEZE)
        }
    }

    /** Runs [command] on the device, waits for it to finish and gives back what it printed. */
    private fun shell(automation: UiAutomation, command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use {
            it.readBytes().decodeToString().trim()
        }

    private companion object {
        const val RAIL = "rail"
        const val ROTATION_TIMEOUT_MS = 10_000L

        /** The largest text size Android's settings offer. */
        const val LARGEST_TEXT = 2f

        /** `ChunkyButton`'s default depth. */
        val FLAG_SHADOW = 4.dp
    }
}
