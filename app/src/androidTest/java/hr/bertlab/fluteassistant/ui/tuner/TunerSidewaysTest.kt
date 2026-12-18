// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.tuner

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasNoClickAction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.MicAccess
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import hr.bertlab.fluteassistant.domain.tuner.TunerMode
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.MicrophonePermissionCard
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.assertAnnounced
import hr.bertlab.fluteassistant.ui.common.assertInside
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertNearBySize
import hr.bertlab.fluteassistant.ui.common.assertWholeWords
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.height
import hr.bertlab.fluteassistant.ui.common.labelRes
import hr.bertlab.fluteassistant.ui.common.layoutOf
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.width
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * The tuner and the microphone card on a phone on its side: the pitch window grown to the card's
 * height between its arrows, the words and the fingering beside it (under it in a window under 750 dp
 * wide, the 640 wide phone), and the buttons in the right column. Upright is `TunerScreenTest`'s. The sizes are
 * compared with the room rather than asked of `assertIsDisplayed`, as `SidewaysHost` forces its
 * size through the density and what spills past it is still on the emulator's screen.
 */
@RunWith(AndroidJUnit4::class)
class TunerSidewaysTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<TunerUiState>
    private var phone by mutableStateOf(Phone(915, 411))

    /** The words' language on the screen: [show]'s until a test changes it ([forEveryLanguage]). */
    private var shown by mutableStateOf(Locale.ENGLISH)
    private val notes = mutableListOf<Int>()
    private val modes = mutableListOf<TunerMode>()
    private var hears = 0
    private val opened = mutableListOf<GuideCard>()
    private var requests = 0
    private var settings = 0
    private var dismissals = 0

    private val Phone.modeHeight: Float get() = if (height < 400) 80f else 92f

    private val actions = TunerActions(
        onTargetNoteChange = { notes += it },
        onModeChange = { modes += it },
        onPlayNote = { hears++ },
        onRequestPermission = { requests++ },
        onOpenSettings = { settings++ },
        onOpenGuide = { opened += it },
    )

    private fun show(
        initial: TunerUiState,
        at: Phone = Phone(915, 411),
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
    ) {
        phone = at
        shown = locale
        state = mutableStateOf(initial)
        compose.setContent {
            LocaleProvider(shown) {
                SidewaysHost(width = phone.width, height = phone.height, fontScale = fontScale) {
                    TunerContent(state.value, actions)
                }
            }
        }
    }

    /** The card the flute's Your turn shares, with its way back when [dismissible], filling the tab as the flute gives it. */
    private fun showCard(
        dismissible: Boolean,
        at: Phone = Phone(915, 411),
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
    ) {
        phone = at
        shown = locale
        compose.setContent {
            LocaleProvider(shown) {
                SidewaysHost(width = phone.width, height = phone.height, fontScale = fontScale) {
                    MicrophonePermissionCard(
                        onRequestPermission = { requests++ },
                        onOpenSettings = { settings++ },
                        modifier = Modifier.fillMaxSize(),
                        onDismiss = if (dismissible) ({ dismissals++ }) else null,
                    )
                }
            }
        }
    }

    private fun on(each: Phone) {
        compose.runOnIdle { phone = each }
        compose.waitForIdle()
    }

    /** The app's words in [language]: what a test asks of a language it has no typed copy of is read here, never typed. */
    private fun resources(language: Locale): Resources {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val configuration = Configuration(base.resources.configuration).apply { setLocales(LocaleList(language)) }
        return base.createConfigurationContext(configuration).resources
    }

    /**
     * Runs [check] on what is shown once for each of [languages], the words moved to that language through state (a rule allows one
     * `setContent` a test), and fails at the end with every language that missed.
     */
    private fun forEveryLanguage(languages: List<Locale> = APP_LOCALES, check: (Locale) -> Unit) {
        val misses = mutableListOf<String>()
        for (language in languages) {
            compose.runOnIdle { shown = language }
            compose.waitForIdle()
            runCatching { check(language) }.onFailure { misses += "${language.language}: ${it.message ?: it}" }
        }
        assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

    private fun window() = compose.onNodeWithTag("pitch_window")
    private fun fingering() = compose.onNodeWithTag("fingering")
    private fun word(text: String) = compose.onNodeWithText(text)
    private fun lower() = compose.onNodeWithContentDescription("Lower note")
    private fun higher() = compose.onNodeWithContentDescription("Higher note")

    /** What the words may use: the card ends where the column begins, less the margin between them. */
    private fun assertBesideTheColumn(phone: Phone, what: String, node: SemanticsNodeInteraction) {
        val cardRight = (8f + phone.cardWidth).dp + SLACK
        assertTrue("$phone: $what ends at ${bounds(node).right}, the card at $cardRight", bounds(node).right <= cardRight)
    }

    @Test
    fun which_mode_has_no_arrows_and_no_hear() {
        show(listening(null, mode = TunerMode.IDENTIFY))
        window().assertIsDisplayed()
        lower().assertDoesNotExist()
        higher().assertDoesNotExist()
        word("Hear").assertDoesNotExist()
        word("Which?").assertIsDisplayed().assertIsSelected()
        word("Tune").assertIsDisplayed()
    }

    @Test
    fun tune_mode_has_arrows_and_no_hear_or_how() {
        show(listening(null))
        window().assertIsDisplayed()
        lower().assertIsDisplayed()
        higher().assertIsDisplayed()
        // Since 2026-11-18 the window is Hear and the line opens the guide: no buttons for them.
        word("Hear").assertDoesNotExist()
        word("How?").assertDoesNotExist()
        word("Tune").assertIsDisplayed().assertIsSelected()
        word("Which?").assertIsDisplayed()
        // The arrows are the window's neighbours, 52 dp round, one either side.
        assertNear("the minus", 52.dp, width(lower()))
        assertTrue("the arrows stand either side of the window", bounds(lower()).right <= bounds(window()).left && bounds(window()).right <= bounds(higher()).left)
    }

    @Test
    fun the_ring_stays_put_when_the_mode_changes() {
        show(listening(null, mode = TunerMode.IDENTIFY))
        PHONES.forEach { each ->
            on(each)
            compose.runOnIdle { state.value = state.value.copy(mode = TunerMode.IDENTIFY) }
            compose.waitForIdle()
            val which = bounds(window())
            compose.runOnIdle { state.value = state.value.copy(mode = TunerMode.TARGET) }
            compose.waitForIdle()
            assertEquals("$each: the window moved when Tune came", which, bounds(window()))
            compose.runOnIdle { state.value = state.value.copy(mode = TunerMode.IDENTIFY) }
            compose.waitForIdle()
            assertEquals("$each: the window moved when Which? came back", which, bounds(window()))
        }
    }

    @Test
    fun the_window_grows_with_the_height() {
        show(listening(null), Phone(915, 411))
        val tall = bounds(window())
        assertTrue("the window is ${tall.bottom - tall.top} tall, more than the 300 upright draws", tall.bottom - tall.top > 300.dp)
        assertNear("the window's height", 357.dp, tall.bottom - tall.top, tolerance = 3f)
        assertNear("the window's width", 157.dp, tall.right - tall.left, tolerance = 3f)
    }

    @Test
    fun the_fingering_sits_beside_the_window() {
        show(listening(440.0), Phone(915, 411))
        val window = bounds(window())
        val fingering = bounds(fingering())
        assertTrue("the fingering starts at ${fingering.left}, the window ends at ${window.right}", fingering.left > window.right)
        assertTrue("the fingering is ${fingering.right - fingering.left} wide, under the 205 it needs", fingering.right - fingering.left >= 205.dp)
    }

    /**
     * The decision to put the fingering beside the window counts the same arrows and gaps the layout
     * draws, so what the geometry says is left for it is what it gets: 324 dp at 915 x 411.
     */
    @Test
    fun the_fingering_is_as_wide_as_the_geometry_leaves_it() {
        show(listening(440.0))
        listOf(Phone(915, 411), Phone(800, 360), Phone(780, 360), Phone(750, 360)).forEach { each ->
            on(each)
            val room = SidewaysGeometry.fingeringRoom(each.cardWidth, each.height.toFloat())
            // The card's real inset is 6 dp under the CARD_CHROME the geometry counts, and that spare falls to the fingering.
            assertNearBySize("$each: the fingering", (room + 6f).dp, width(fingering()))
        }
        on(Phone(915, 411))
        assertNearBySize("the fingering at 915 x 411", 324.dp, width(fingering()))
    }

    /**
     * Upright's `ButtonGap` of 20 beside the window, so the sound bubble's arrow, which reaches
     * past the window, does not run into the › button just outside Perfect; the narrowest phone
     * draws the buttons and the gap smaller.
     */
    @Test
    fun the_arrows_stand_20_dp_from_the_window_and_12_on_the_narrowest_phone() {
        show(listening(null))
        listOf(Phone(915, 411), Phone(800, 360), Phone(780, 360), Phone(750, 360)).forEach { each ->
            on(each)
            assertNear("$each: the gap before the window", 20.dp, bounds(window()).left - bounds(lower()).right)
            assertNear("$each: the gap after the window", 20.dp, bounds(higher()).left - bounds(window()).right)
        }
        on(Phone(640, 360))
        assertNear("the narrow gap before the window", 12.dp, bounds(window()).left - bounds(lower()).right)
        assertNear("the narrow gap after the window", 12.dp, bounds(higher()).left - bounds(window()).right)
    }

    @Test
    fun the_fingering_stays_beside_the_window_at_800_by_360() {
        show(listening(440.0), Phone(800, 360))
        val window = bounds(window())
        val fingering = bounds(fingering())
        assertTrue("the fingering starts at ${fingering.left}, the window ends at ${window.right}", fingering.left > window.right)
    }

    /**
     * An error comes when the microphone will not open, so nothing is heard and there is no advice:
     * the one line says it, in its own box. Nothing around it moves, and it stays in that box at any text
     * size, on every phone, in each of [languages] (its words read from that language's resources).
     */
    private fun assertAnErrorMovesNothing(scale: Float, languages: List<Locale> = listOf(Locale.ENGLISH)) {
        show(listening(null), fontScale = scale)
        forEveryLanguage(languages) { language ->
            val message = resources(language).getString(R.string.mic_failed)
            PHONES.forEach { each ->
                on(each)
                compose.runOnIdle { state.value = listening(null) }
                compose.waitForIdle()
                val before = bounds(fingering())
                val ring = bounds(window())
                compose.runOnIdle { state.value = state.value.copy(isListening = false, micFailed = true) }
                compose.waitForIdle()
                assertEquals("$each at $scale x: the fingering moved", before, bounds(fingering()))
                assertEquals("$each at $scale x: the window moved", ring, bounds(window()))
                val box = bounds(word(message))
                assertInside(each, "the message", word(message))
                assertTrue("$each at $scale x: the message ends at ${box.bottom}, the fingering starts at ${before.top}", box.bottom <= before.top + SLACK)
                val layout = compose.layoutOf(message)
                assertTrue("$each at $scale x: the message is cut short", !layout.hasVisualOverflow)
                assertEquals("$each at $scale x: the message lost its end", message.length, layout.getLineEnd(layout.lineCount - 1))
            }
        }
    }

    @Test
    fun an_error_moves_nothing_and_stays_in_its_box() = assertAnErrorMovesNothing(1f)

    @Test
    fun an_error_moves_nothing_in_every_language_at_the_largest_text() = assertAnErrorMovesNothing(2f, APP_LOCALES)

    /**
     * A camera hole takes width from the tab, so an 800 wide phone may leave 780 or 750: they keep the
     * full-size ring (the window grown to the card's height) with the fingering beside it, as 800 does.
     * Only a window under 750 puts the fingering under the window and shrinks the ring.
     */
    @Test
    fun the_ring_keeps_its_full_size_down_to_750_wide() {
        show(listening(440.0))
        listOf(Phone(800, 360), Phone(780, 360), Phone(750, 360)).forEach { each ->
            on(each)
            val full = 300f * SidewaysGeometry.pitchWindowScale(each.height.toFloat())
            assertNearBySize("$each: the window's height", full.dp, height(window()))
            assertTrue("$each: the fingering starts at ${bounds(fingering()).left}, the window ends at ${bounds(window()).right}", bounds(fingering()).left > bounds(window()).right)
            assertNear("$each: the arrows", 52.dp, width(lower()))
        }
        // The edge is 749.64, so 740 is clear of it however the forced density rounds.
        on(Phone(740, 360))
        assertTrue("740: the fingering is under the window", bounds(fingering()).top >= bounds(window()).bottom)
        assertTrue("740: the window is smaller, ${height(window())} tall", height(window()) < 260.dp)
    }

    @Test
    fun the_fingering_goes_under_the_window_on_the_narrowest_phone() {
        show(listening(440.0), Phone(640, 360))
        val window = bounds(window())
        val fingering = bounds(fingering())
        assertTrue("the fingering starts at ${fingering.top}, the window ends at ${window.bottom}", fingering.top >= window.bottom)
        // Under the window, no wider than 300 (since 2026-11-17, the flute picture is taller): wider, the window
        // would give up more than the strip it replaced took.
        assertNearBySize("the fingering", 300.dp, width(fingering()))
    }

    @Test
    fun every_control_is_on_screen_on_every_phone() {
        show(listening(440.0))
        PHONES.forEach { each ->
            listOf(TunerMode.IDENTIFY, TunerMode.TARGET).forEach { mode ->
                on(each)
                compose.runOnIdle { state.value = listening(440.0, mode = mode) }
                compose.waitForIdle()
                val label = "$each in $mode"
                assertInside(each, "$label: the window", window().assertIsDisplayed())
                assertInside(each, "$label: the fingering", fingering().assertIsDisplayed())
                assertInside(each, "$label: Which?", word("Which?").assertIsDisplayed(), shadow = 5.dp)
                assertInside(each, "$label: Tune", word("Tune").assertIsDisplayed(), shadow = 5.dp)
                // Which? over Tune at the bottom of the column, as wide as the column, 92 tall or 80 when short.
                val which = bounds(word("Which?"))
                val tune = bounds(word("Tune"))
                assertNear("$label: Which?'s width", each.column.dp, which.right - which.left)
                assertNear("$label: Which?'s height", each.modeHeight.dp, which.bottom - which.top)
                assertNear("$label: Tune's height", each.modeHeight.dp, tune.bottom - tune.top)
                assertTrue("$label: Which? ends at ${which.bottom}, Tune starts at ${tune.top}", which.bottom <= tune.top)
                assertNear("$label: Tune's bottom", each.height.dp - 16.dp, tune.bottom)
                assertNear("$label: Tune's right edge", each.contentWidth.dp - 8.dp, tune.right)
                assertTrue("$label: the window ends at ${bounds(window()).right}, the column starts at ${which.left}", bounds(window()).right < which.left)
                if (mode == TunerMode.TARGET) {
                    listOf("Lower note", "Higher note").forEach { name ->
                        assertInside(each, "$label: $name", compose.onNodeWithContentDescription(name).assertIsDisplayed(), shadow = 4.dp)
                    }
                }
                word("Hear").assertDoesNotExist()
                word("How?").assertDoesNotExist()
            }
        }
    }

    /** Which? and Tune share the size the phone's height gives them: 92 at 411, 80 on a short phone. */
    @Test
    fun the_arrows_shrink_on_the_narrowest_phone() {
        show(listening(null), Phone(915, 411))
        assertNear("the arrows beside the window", 52.dp, width(lower()))
        on(Phone(640, 360))
        assertNear("the arrows under it", 44.dp, width(lower()))
        assertNear("the other arrow", 44.dp, width(higher()))
    }

    @Test
    fun the_buttons_do_what_they_say() {
        show(listening(null, targetMidi = 70))
        lower().performClick()
        higher().performClick()
        assertEquals(listOf(69, 71), notes)
        window().performClick() // the window is Hear in Tune mode (2026-11-18)
        assertEquals(1, hears)
        word("Which?").performClick()
        assertEquals(listOf(TunerMode.IDENTIFY), modes)
    }

    @Test
    fun the_window_waits_while_the_note_plays_and_is_no_button_in_which_mode() {
        show(listening(null).copy(isPlayingReference = true))
        window().assert(hasNoClickAction())
        compose.runOnIdle { state.value = state.value.copy(isPlayingReference = false) }
        compose.waitForIdle()
        window().assert(hasClickAction())
        // Only in silence (2026-11-18): while the child plays, a finger on the bubble starts nothing.
        compose.runOnIdle { state.value = listening(430.0) }
        compose.waitForIdle()
        window().assert(hasNoClickAction())
        compose.runOnIdle { state.value = listening(null, mode = TunerMode.IDENTIFY) }
        compose.waitForIdle()
        window().assert(hasNoClickAction())
    }

    /** The one line keeps the room the two lines had, so nothing beside it moves whatever it says. */
    @Test
    fun the_fingering_stays_put_whatever_the_line_says() {
        show(listening(null))
        PHONES.forEach { each ->
            on(each)
            compose.runOnIdle { state.value = listening(null) }
            compose.waitForIdle()
            val silent = bounds(fingering())
            compose.runOnIdle { state.value = listening(430.0) }
            compose.waitForIdle()
            assertEquals("$each: the fingering moved", silent, bounds(fingering()))
        }
    }

    @Test
    fun the_modes_are_one_group_for_a_screen_reader() {
        show(listening(null))
        // The group is the pair of buttons in the right column, right of the card.
        val group = bounds(compose.onNodeWithContentDescription("Tuner mode").assertIsDisplayed())
        val which = bounds(word("Which?"))
        val tune = bounds(word("Tune"))
        assertTrue("the group $group holds Which? $which and Tune $tune", group.left <= which.left && group.right >= which.right && group.top <= which.top && group.bottom >= tune.bottom)
        assertTrue("the group starts at ${group.left}, the card ends at ${(8f + Phone(915, 411).cardWidth).dp}", group.left >= (8f + Phone(915, 411).cardWidth).dp)
    }

    @Test
    fun the_arrows_fade_at_the_ends_of_the_flute() {
        show(listening(null, targetMidi = FluteRange.LOWEST_MIDI))
        lower().assertIsNotEnabled()
        higher().assertIsEnabled()
    }

    /** The one line (2026-11-18) stands right of the window, over the fingering, and says the advice, not the status. */
    @Test
    fun the_words_stand_to_the_right_of_the_window() {
        show(listening(430.0), Phone(915, 411))
        val window = bounds(window())
        val line = bounds(word("🔧 Push the head joint in a little"))
        word("⬆️ A little higher").assertDoesNotExist()
        assertTrue("the line starts at ${line.left}, the window ends at ${window.right}", line.left >= window.right)
        assertTrue("the fingering is under the line", bounds(fingering()).top >= line.bottom - SLACK)
    }

    @Test
    fun the_head_joint_line_opens_the_guide_on_its_card() {
        show(listening(430.0))
        word("🔧 Push the head joint in a little").performClick()
        assertEquals(listOf(GuideCard.HEAD_JOINT), opened)
    }

    /** On its side the line is said to a screen reader and opens the guide from a double-tap, as upright (2026-12-02). */
    @Test
    fun on_its_side_the_line_is_said_to_a_screen_reader() {
        show(listening(430.0))
        compose.assertAnnounced("🔧 Push the head joint in a little", said = "Push the head joint in a little")
        compose.onNodeWithContentDescription("Push the head joint in a little", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(GuideCard.HEAD_JOINT), opened)
    }

    /**
     * The longest words in each language: the one line says the advice, or the prompt when there is none. English and Croatian are
     * typed (the Croatian is the exact one); the other four's line is read from their resources by [line].
     */
    private class Case(val state: TunerUiState, val english: String, val croatian: String, val line: (Resources) -> String)

    private val longest = listOf(
        Case(listening(880.0), "🍃 Gentler air", "🍃 Nježniji zrak") { it.getString(R.string.advice_gentler_air) },
        Case(listening(261.63, targetMidi = 72), "💨 Faster air", "💨 Brži zrak") { it.getString(R.string.advice_faster_air) },
        Case(listening(329.63), "👀 Check your fingers", "👀 Provjeri prste") { it.getString(R.string.advice_check_fingers) },
        Case(listening(430.0), "🔧 Push the head joint in a little", "🔧 Gurni glavu flaute malo unutra") { it.getString(R.string.advice_head_joint_in) },
        Case(listening(443.0), "🔧 Pull the head joint out a little", "🔧 Izvuci glavu flaute malo van") { it.getString(R.string.advice_head_joint_out) },
        Case(
            listening(NoteMath.midiToFrequency(72) * 0.985, targetMidi = 72),
            "🔄 Roll the flute out a little",
            "🔄 Zakreni flautu malo od sebe",
        ) { it.getString(R.string.advice_roll_out) },
        Case(
            listening(NoteMath.midiToFrequency(72) * 1.015, targetMidi = 72),
            "🔄 Roll the flute in a little",
            "🔄 Zakreni flautu malo k sebi",
        ) { it.getString(R.string.advice_roll_in) },
        Case(
            listening(null).copy(hearing = Hearing.LOUD_UNCLEAR),
            "🎵 Play one long, clear note",
            "🎵 Odsviraj jedan dug, čist ton",
        ) { it.getString(R.string.advice_clear_note) },
        Case(listening(null), "👂 Play A4", "👂 Odsviraj a1") { it.getString(R.string.play_note_prompt, noteLabel(it, 69)) },
    )

    /** Every line whole, only between words, and out of the right column, on each phone, in every language. */
    private fun assertTheWordsFit(fontScale: Float) {
        show(longest.first().state, fontScale = fontScale)
        forEveryLanguage { language ->
            PHONES.forEach { each ->
                on(each)
                longest.forEach { case ->
                    compose.runOnIdle { state.value = case.state }
                    compose.waitForIdle()
                    val line = when (language.language) {
                        "en" -> case.english
                        "hr" -> case.croatian
                        else -> case.line(resources(language))
                    }
                    val node = word(line).assertIsDisplayed()
                    compose.assertWholeWords(each, line)
                    assertInside(each, "\"$line\"", node)
                    assertBesideTheColumn(each, "\"$line\"", node)
                    assertTrue("$each: \"$line\" runs over the window", bounds(node).left >= bounds(window()).left)
                    assertInside(each, "the fingering", fingering().assertIsDisplayed())
                }
            }
        }
    }

    @Test
    fun the_longest_words_fit_in_every_language() = assertTheWordsFit(1f)

    @Test
    fun the_longest_words_fit_in_every_language_at_large_text() = assertTheWordsFit(1.5f)

    /** Since 2026-11-18 the advice goes through the one line, so its floor is in dp, as `AdviceLine`'s was (the review). */
    @Test
    fun the_longest_words_fit_in_every_language_at_the_largest_text() = assertTheWordsFit(2f)

    @Test
    fun the_modes_fit_in_every_language_at_large_text() {
        show(listening(null), fontScale = 1.5f)
        forEveryLanguage { language ->
            val names = TunerMode.entries.map { resources(language).getString(it.labelRes()) }
            PHONES.forEach { each ->
                on(each)
                names.forEach { name ->
                    assertInside(each, name, word(name).assertIsDisplayed(), shadow = 5.dp)
                    compose.assertWholeWords(each, name)
                }
            }
        }
    }

    /** The pair stays where it stands whatever the mode: since 2026-11-18 nothing stands over it in either. */
    @Test
    fun the_mode_pair_stays_put_when_the_mode_changes() {
        show(listening(null, mode = TunerMode.IDENTIFY))
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            compose.runOnIdle { state.value = listening(null, mode = TunerMode.IDENTIFY) }
            compose.waitForIdle()
            val which = bounds(word("Which?"))
            val tune = bounds(word("Tune"))
            compose.runOnIdle { state.value = listening(null, mode = TunerMode.TARGET) }
            compose.waitForIdle()
            assertNear("$each: Which?'s top", which.top, bounds(word("Which?")).top)
            assertNear("$each: Which?'s bottom", which.bottom, bounds(word("Which?")).bottom)
            assertNear("$each: Tune's top", tune.top, bounds(word("Tune")).top)
        }
    }

    // ---- Asking for the microphone ----

    @Test
    fun the_microphone_card_fits() {
        show(TunerUiState(mic = MicAccess(blocked = true)))
        PHONES.forEach { each ->
            on(each)
            listOf("Can I listen?", "Yes", "Settings").forEach { text ->
                assertInside(each, text, word(text).assertIsDisplayed(), shadow = 8.dp)
            }
            word("Not now").assertDoesNotExist()
            word("Tune").assertDoesNotExist()
        }
    }

    @Test
    fun the_microphone_card_with_a_way_back_fits() {
        showCard(dismissible = true)
        PHONES.forEach { each ->
            on(each)
            listOf("Can I listen?", "Yes", "Settings", "Not now").forEach { text ->
                assertInside(each, text, word(text).assertIsDisplayed(), shadow = 8.dp)
            }
        }
    }

    /** Settings and Not now at the top of the column, Yes low on the right where Play always is. */
    @Test
    fun the_microphone_card_puts_yes_low_and_the_quiet_buttons_high() {
        showCard(dismissible = true)
        PHONES.forEach { each ->
            on(each)
            val settingsBox = bounds(word("Settings"))
            val notNow = bounds(word("Not now"))
            val yes = bounds(word("Yes"))
            assertNear("$each: Yes's width", each.column.dp, yes.right - yes.left)
            assertNear("$each: Yes's height", 104.dp, yes.bottom - yes.top)
            assertNear("$each: Yes's bottom", each.height.dp - 16.dp, yes.bottom)
            assertNear("$each: Settings is at the top of the column", 14.dp, settingsBox.top)
            assertTrue("$each: Not now (${notNow.top}) is under Settings (${settingsBox.bottom})", notNow.top >= settingsBox.bottom)
            assertTrue("$each: Not now ends at ${notNow.bottom}, Yes starts at ${yes.top}", notNow.bottom <= yes.top)
            assertNear("$each: Not now's width", each.column.dp, notNow.right - notNow.left)
            assertNear("$each: Settings starts where Yes does", yes.left, settingsBox.left)
        }
    }

    @Test
    fun the_microphone_card_without_a_way_back_has_one_quiet_button() {
        showCard(dismissible = false)
        word("Not now").assertDoesNotExist()
        val settingsBox = bounds(word("Settings").assertIsDisplayed())
        assertNear("Settings is at the top of the column", 14.dp, settingsBox.top)
        word("Settings").performClick()
        word("Yes").performClick()
        assertEquals(1, settings)
        assertEquals(1, requests)
    }

    @Test
    fun the_microphone_cards_way_back_goes_back() {
        showCard(dismissible = true)
        word("Not now").performClick()
        assertEquals(1, dismissals)
    }

    /** The disc and the words beside it, left to right, inside the card and not under the column. */
    @Test
    fun the_microphone_words_stay_in_the_card() {
        showCard(dismissible = true)
        PHONES.forEach { each ->
            on(each)
            listOf("Can I listen?", "I only listen. Nothing is saved.").forEach { line ->
                val node = word(line).assertIsDisplayed()
                compose.assertWholeWords(each, line)
                assertInside(each, "\"$line\"", node)
                assertBesideTheColumn(each, "\"$line\"", node)
            }
            // Inside the card, which starts at the page's 8 dp margin and pads its content 16 more, and in its left half.
            val title = bounds(word("Can I listen?")).left
            assertTrue("$each: the title starts at $title, inside the card's padding", title >= 8.dp + 16.dp - SLACK)
            assertTrue("$each: the title starts at $title, in the card's left half", title < each.cardWidth.dp / 2 + 8.dp)
        }
    }

    /** The card's title, its line and its three buttons, each in its own language's words (read from its resources), at large text on every phone. */
    @Test
    fun the_microphone_card_fits_in_every_language_at_large_text() {
        showCard(dismissible = true, fontScale = 1.5f)
        forEveryLanguage { language ->
            val words = resources(language)
            PHONES.forEach { each ->
                on(each)
                listOf(R.string.mic_permission_title, R.string.mic_permission_body).map { words.getString(it) }.forEach { line ->
                    val node = word(line).assertIsDisplayed()
                    compose.assertWholeWords(each, line)
                    assertInside(each, "\"$line\"", node)
                    assertBesideTheColumn(each, "\"$line\"", node)
                }
                listOf(R.string.allow_microphone, R.string.open_settings, R.string.mic_not_now).map { words.getString(it) }.forEach { name ->
                    assertInside(each, name, word(name).assertIsDisplayed(), shadow = 8.dp)
                    compose.assertWholeWords(each, name)
                }
            }
        }
    }

    private companion object {

        /**
         * The three phones the layout was drawn for, and two a camera hole makes of the 800 wide one: 780 is
         * a phone of that width, and 750 is the least width that keeps the full-size ring at 360 tall.
         */
        val PHONES = listOf(Phone(915, 411), Phone(800, 360), Phone(780, 360), Phone(750, 360), Phone(640, 360))

        /** Rounding of the forced density, in dp. */
        val SLACK = 1.dp
    }
}
