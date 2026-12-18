// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertWholeWords
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.FluteColors
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Load drawer (since 2026-12-11, spec `2026-12-10-flute-tab-redesign-design.md`, "Load"; plan Task 20): opened by the
 * tune's tab's 📂, one line saying where the new tune goes ("🎵 The new tune goes into 3") and two tiles, 🌍 the website's
 * tunes and 📂 a file on the phone. Back, the scrim and a swipe down close it with nothing changed.
 */
@RunWith(AndroidJUnit4::class)
class LoadDrawerTest {

    @get:Rule
    val compose = createComposeRule()

    private val back = BackKey()
    private var webs = 0
    private var files = 0
    private var dismissals = 0

    private val hr = Locale.forLanguageTag("hr")

    private data class Frame(val slot: Int, val size: DpSize, val phone: Phone?, val locale: Locale, val fontScale: Float)

    private var frame: MutableState<Frame>? = null

    /** The colours of the theme the drawer is drawn in (LocaleProvider's, which follows the phone). */
    private var colors: FluteColors? = null

    /** The drawer alone over a tab of [size] upright, or a phone [phone] on its side; a second call changes what it shows. */
    private fun show(
        slot: Int = 2,
        size: DpSize = DpSize(412.dp, 653.dp),
        phone: Phone? = null,
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
    ) {
        val next = Frame(slot, size, phone, locale, fontScale)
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
                val content = @Composable {
                    colors = FluteTheme.colors
                    Box(Modifier.fillMaxSize().testTag(ROOM)) {
                        LoadDrawer(slot = now.slot, onWeb = { webs++ }, onFile = { files++ }, onDismiss = { dismissals++ })
                    }
                }
                val phone = now.phone
                if (phone != null) SidewaysHost(phone.width, phone.height, now.fontScale) { content() } else UprightHost(now.size, now.fontScale) { content() }
            }
        }
        compose.waitForIdle()
    }

    /** The words of [locale]'s own resources: what the drawer shows when the phone speaks it. */
    private fun resources(locale: Locale): Resources {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        return base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocales(LocaleList(locale)) }).resources
    }

    private fun drawer(title: String = "Bring in a tune") = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title))

    private fun web(words: String = "Tunes on the website") = compose.onNodeWithText(words)
    private fun file(words: String = "A file on the phone") = compose.onNodeWithText(words)

    /** [actual] is [expected] within a little, as a picture's edges blend. */
    private fun assertColour(case: String, expected: Color, actual: Color) = assertTrue(
        "$case: $actual, not $expected",
        abs(expected.red - actual.red) < 0.06f && abs(expected.green - actual.green) < 0.06f && abs(expected.blue - actual.blue) < 0.06f,
    )

    private fun assertInside(case: String, inner: DpRect, outer: DpRect) = assertTrue(
        "$case: $inner inside $outer",
        inner.left >= outer.left - 0.5.dp && inner.right <= outer.right + 0.5.dp && inner.top >= outer.top - 0.5.dp && inner.bottom <= outer.bottom + 0.5.dp,
    )

    @Test
    fun the_line_names_the_open_slots_number() {
        show(slot = 2)
        // Drawn: its words, then the slot's number (the gate's pictures); said: one node, the slot by its name.
        compose.onNodeWithText("🎵 The new tune goes into", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("The new tune goes into Book 3").assertExists()
        show(slot = 3, locale = hr)
        compose.onNodeWithText("🎵 Nova pjesmica ide ovdje:", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Nova pjesmica ide u pjesmicu 4").assertExists()
        // The four other languages, from their own resources: the slot's number is 4 here too.
        for (language in APP_LOCALES - listOf(Locale.ENGLISH, hr)) {
            val words = resources(language)
            show(slot = 3, locale = language)
            compose.onNodeWithText(words.getString(R.string.flute_load_line), useUnmergedTree = true).assertExists()
            compose.onNodeWithContentDescription(words.getString(R.string.flute_load_line_spoken, 4)).assertExists()
        }
    }

    @Test
    fun the_website_tile_reports_onWeb_and_the_file_tile_onFile() {
        show()
        for (tile in listOf(web(), file())) {
            tile.assertHasClickAction()
            tile.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        }
        web().performClick()
        assertEquals(1, webs)
        assertEquals(0, files)
        file().performClick()
        assertEquals(1, files)
        assertEquals("a tile closes nothing by itself: the view model does", 0, dismissals)
    }

    @Test
    fun back_and_the_scrim_dismiss_it() {
        show()
        back.press(compose)
        assertEquals(1, dismissals)
        // A tap high on the room is on the scrim, over the drawer.
        compose.onNodeWithTag(ROOM).performTouchInput { click(Offset(centerX, 20f)) }
        assertEquals(2, dismissals)
        assertEquals(0, webs + files)
    }

    /** A screen reader hears the drawer's name as it opens (its pane title, never drawn): the 📂's own words. */
    @Test
    fun a_screen_reader_hears_bring_in_a_tune_as_it_opens() {
        show()
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Bring in a tune")).assertExists()
        show(locale = hr)
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Učitaj pjesmicu")).assertExists()
        for (language in APP_LOCALES - listOf(Locale.ENGLISH, hr)) {
            show(locale = language)
            drawer(resources(language).getString(R.string.flute_load_button)).assertExists()
        }
    }

    /** The mockup's tiles ("Tap 📂"): two side by side, 12 dp apart, 132 dp tall, the line over them. */
    @Test
    fun upright_the_two_tiles_stand_side_by_side_132_dp_tall_12_apart_under_the_line() {
        show()
        val room = bounds(compose.onNodeWithTag(ROOM))
        val line = bounds(compose.onNodeWithContentDescription("The new tune goes into Book 3"))
        val a = bounds(web())
        val b = bounds(file())
        assertNear("one row", a.top, b.top)
        assertNear("132 dp tall", 132.dp, a.bottom - a.top)
        assertNear("132 dp tall", 132.dp, b.bottom - b.top)
        assertNear("12 dp apart", 12.dp, b.left - a.right)
        assertNear("as wide as each other", a.right - a.left, b.right - b.left)
        assertTrue("the line ${line.bottom} over the tiles ${a.top}", line.bottom <= a.top)
        assertNear("the line centred over the tiles", (a.left + b.right) / 2, (line.left + line.right) / 2)
        listOf(a, b, line).forEach { assertInside("upright", it, room) }
    }

    /** The line and both tiles are whole, and inside the drawer, in each of the app's languages on a 360 dp phone at twice the text. */
    @Test
    fun every_word_is_whole_in_every_language_at_360_dp_wide_and_twice_the_text() {
        val least = DpSize(360.dp, 560.dp)
        val misses = mutableListOf<String>()
        for (language in APP_LOCALES) {
            val own = resources(language)
            val words = listOf(R.string.flute_load_line, R.string.flute_load_web, R.string.flute_load_file).map { own.getString(it) }
            show(size = least, locale = language, fontScale = 2f)
            val room = bounds(compose.onNodeWithTag(ROOM))
            words.forEach {
                runCatching {
                    compose.assertWholeWords("${language.language} at twice the text", it)
                    assertInside("${language.language}: \"$it\"", bounds(compose.onNodeWithText(it, useUnmergedTree = true)), room)
                }.onFailure { error -> misses += error.message ?: error.toString() }
            }
        }
        assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

    @Test
    fun on_its_side_the_two_tiles_stand_in_one_row_inside_the_drawer_at_640_x_360() {
        for (phone in listOf(Phone(640, 360), Phone(915, 411))) {
            show(phone = phone)
            val room = bounds(compose.onNodeWithTag(ROOM))
            val a = bounds(web())
            val b = bounds(file())
            assertNear("$phone: one row", a.top, b.top)
            assertNear("$phone: the sideways gap", SidewaysGeometry.MARGIN.dp, b.left - a.right)
            assertTrue("$phone: each at least 48 dp tall: $a", a.bottom - a.top >= 48.dp)
            listOf(a, b).forEach { assertInside("$phone", it, room) }
        }
    }

    /**
     * The drawer is the view model's, so it outlives a turn; after it, the phone's Back still closes it first. One host whose
     * shape turns in place, as `MainFrame` turns (as `SlotDrawerTest`'s).
     */
    @Test
    fun the_drawer_stays_open_through_a_turn() {
        val state = mutableStateOf(FluteUiState(drawer = FluteDrawer.LOAD, openBook = 2))
        val side = mutableStateOf(false)
        var dismissals = 0
        val back = BackKey()
        compose.setContent {
            back.Watch()
            LocaleProvider(Locale.ENGLISH) {
                SidewaysHost(width = if (side.value) 800 else 504, height = if (side.value) 360 else 915, sideways = side.value) {
                    FluteContent(
                        state = state.value,
                        metronome = MetronomeUiState(config = MetronomeConfig(bpm = 120)),
                        actions = FluteActions(
                            onDrawerDismiss = {
                                dismissals++
                                state.value = state.value.copy(drawer = null)
                            },
                        ),
                    )
                }
            }
        }
        web().assertExists()
        compose.onNodeWithContentDescription("The new tune goes into Book 3").assertExists()
        compose.runOnIdle { side.value = true }
        compose.waitForIdle()
        web().assertExists()
        file().assertExists()
        back.press(compose)
        assertEquals("Back closes the drawer", 1, dismissals)
        web().assertDoesNotExist()
    }

    private companion object {
        const val ROOM = "room"
    }

    /**
     * A tile is a raised button, as the mockup the user picked draws it (`.tile2`) and as the slot drawer's covers are: the
     * plain raised fill, the ink outline and the ink shadow under it (the final review of 2026-12-11, Important 1: the tiles
     * were the card's own colours with its pale border and no shadow, which is what a place that cannot be pressed looks like).
     */
    @Test
    fun a_tile_is_a_raised_button_with_the_ink_outline_and_its_shadow() {
        needsDevice()
        show()
        val theme = colors!!
        val room = bounds(compose.onNodeWithTag(ROOM))
        val picture = compose.onNodeWithTag(ROOM).captureToImage().toPixelMap()
        fun at(x: Dp, y: Dp): Color = with(compose.density) { picture[(x - room.left).roundToPx(), (y - room.top).roundToPx()] }
        for ((name, tile) in listOf("the website tile" to bounds(web()), "the file tile" to bounds(file()))) {
            val middle = tile.top + (tile.bottom - tile.top) / 2
            assertColour("$name's outline", theme.outline, at(tile.left + OutlineWidth / 2, middle))
            assertColour("$name's fill", theme.raised, at(tile.left + OutlineWidth + 3.dp, middle))
            assertColour("$name's shadow", theme.outline, at(tile.left + (tile.right - tile.left) / 2, tile.bottom + 2.dp))
        }
    }

    /**
     * Where the room holds less than the tiles' 132 dp (two apps side by side on a phone on its side), the tiles take what the
     * line leaves, and the drawer keeps its [ScrimRoom] of scrim over itself: the line is measured, never counted (the final
     * review of 2026-12-11, Minor 2: it was counted at 1.2 times the sweet's size, where an emoji's line on a phone is about
     * 1.37, `ui/CLAUDE.md`).
     */
    @Test
    fun where_the_room_is_short_the_tiles_take_what_the_line_leaves_and_the_scrim_keeps_its_room() {
        // Each short enough that the tiles get less than their 132 dp (at 280 dp tall they have it whole).
        for (phone in listOf(Phone(640, 250), Phone(800, 262))) {
            show(phone = phone)
            val room = bounds(compose.onNodeWithTag(ROOM))
            val card = bounds(drawer())
            val tile = bounds(web())
            assertTrue("$phone: the tiles well under 132 dp here: $tile", tile.bottom - tile.top < 128.dp)
            assertNear("$phone: the scrim's room over the drawer", ScrimRoom, card.top - room.top)
            assertTrue("$phone: the tile and its shadow inside the drawer", tile.bottom + 4.dp <= card.bottom)
        }
    }
}
