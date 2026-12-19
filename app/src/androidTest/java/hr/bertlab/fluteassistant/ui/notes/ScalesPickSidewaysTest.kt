// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.assertInside
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertTapAreasApart
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.resourcesIn
import hr.bertlab.fluteassistant.ui.common.tapArea
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The scales game's Pick on a phone on its side (since 2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick"): the four
 * pictures in one row of four in the card, each page's stickers in the card, the ⬅️ and OK in the column, and the ways between them; the
 * Scales page's own fit and line, as on its side since 2026-12-03. The rest of the scales game on its side (the question, the summary,
 * a turn) is `NotesSidewaysTest`'s, upright is `NotesScreenTest`'s; the tab on its side and the steps both classes take are
 * [ScalesOnItsSide]'s. The sizes are compared with the room, as `SidewaysHost` forces its size through the density.
 */
@RunWith(AndroidJUnit4::class)
class ScalesPickSidewaysTest {

    @get:Rule
    val compose = createComposeRule()

    private val scales = ScalesOnItsSide(compose)

    /** The tab is shown in [locale] from now on, as a phone set to it shows it: the language is state, so the one composition changes it. */
    private fun speak(locale: Locale) {
        compose.runOnIdle { scales.language = locale }
        compose.waitForIdle()
    }

    /**
     * The picker's card holds its title, the nine majors in one line and the eight minors in one, the three labels, the three chips and
     * nothing scrolls, in every language of the app at the normal text and at twice it, on the three phones and the cutout's 595 dp one: the keys are
     * 56, 51, 34 and 29 dp wide and
     * 46 tall, a chip 32 tall, and the learned stars that hang over the keys stand inside.
     */
    @Test
    fun scales_pick_sideways_fits_the_card() {
        class PickerWords(val locale: Locale, val title: String, val chips: List<String>, val labels: List<String>, val ok: String)
        // The words of the Scales page in each language, read from the language's own strings: the page's title is its picture's word, and OK is the notes picker's.
        fun wordsOf(locale: Locale): PickerWords {
            val resources = resourcesIn(locale)
            return PickerWords(
                locale, emojiAndWords(resources.getString(R.string.scale_kind_scales)).second,
                listOf(R.string.scale_form_natural, R.string.scale_form_harmonic, R.string.scale_form_melodic).map { resources.getString(it) },
                listOf(R.string.scale_row_major, R.string.scale_row_minor, R.string.scale_row_forms).map { resources.getString(it) },
                resources.getString(R.string.choose_notes_done),
            )
        }
        scales.show(scales.everyScaleKey)
        scales.openPage(ScaleKind.SCALE)
        val keyWidths = mapOf(Phone(915, 411).toString() to 56.dp, Phone(800, 360).toString() to 51.dp, Phone(640, 360).toString() to 34.dp, Phone(595, 360).toString() to 29.dp)
        // The unclipped bounds are in the host's forced dp, which a conversion of pixels by the emulator's density would not be.
        fun boundsOf(matcher: SemanticsMatcher): List<DpRect> {
            val all = compose.onAllNodes(matcher, useUnmergedTree = true)
            return (0 until all.fetchSemanticsNodes().size).map { all[it].getUnclippedBoundsInRoot() }
        }
        inEveryLanguage(this::speak) { locale, _ ->
            val words = wordsOf(locale)
            for (scale in listOf(1f, 2f)) {
                compose.runOnIdle { scales.textScale = scale }
                compose.waitForIdle()
                for (each in scales.phones) {
                    scales.on(each)
                    val case = "$each, ${words.locale.language}, text $scale"
                    val card = bounds(scales.card("scales_picker_card").assertIsDisplayed())
                    val inner = DpRect(card.left + OutlineWidth, card.top + OutlineWidth, card.right - OutlineWidth, card.bottom - OutlineWidth)
                    fun assertInsideTheCard(what: String, box: DpRect, hang: Dp = 0.dp) = assertTrue(
                        "$case: $what $box (and $hang under it) is not inside the card's inner box $inner",
                        box.left >= inner.left - 0.5.dp && box.right <= inner.right + 0.5.dp && box.top >= inner.top - 0.5.dp && box.bottom + hang <= inner.bottom + 0.5.dp,
                    )
                    assertEquals("$case: something scrolls", 0, compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
                    val title = compose.onNodeWithText(words.title).assertIsDisplayed()
                    assertWhole("$case: the title", title, textScale = scale)
                    assertInsideTheCard("the title", bounds(title))
                    // The seventeen stickers: two lines, the majors' nine over the minors' eight, each its size, all inside with their stars.
                    val stickers = boundsOf(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey))
                    assertEquals("$case: the seventeen stickers", 17, stickers.size)
                    assertEquals("$case: two lines of stickers", 2, stickers.map { it.top.value.roundToInt() }.distinct().size)
                    stickers.forEach {
                        assertNear("$case: a sticker's width", keyWidths.getValue(each.toString()), it.right - it.left)
                        assertNear("$case: a sticker's height", 46.dp, it.bottom - it.top)
                        assertInsideTheCard("a sticker", it, hang = 4.dp)
                    }
                    val stars = boundsOf(hasTestTag("key_star"))
                    assertEquals("$case: a star on each key", 17, stars.size)
                    stars.forEach { assertInsideTheCard("a star", it) }
                    words.labels.forEach {
                        val label = compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
                        assertWhole("$case: the label \"$it\"", label, textScale = scale)
                        assertInsideTheCard("the label \"$it\"", bounds(label))
                    }
                    words.chips.forEach {
                        val chip = compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
                        assertWhole("$case: the chip \"$it\"", chip, textScale = scale)
                        assertInsideTheCard("the chip \"$it\"", bounds(chip), hang = ScalesPickerGeometry.CHIP_DEPTH)
                        assertTrue("$case: the chip \"$it\" stands under the stickers", bounds(chip).top >= stickers.maxOf { sticker -> sticker.bottom })
                    }
                    // OK is the column's, low, as the notes picker's.
                    val ok = scales.word(words.ok).assertIsDisplayed()
                    assertInside(each, "OK", ok, shadow = 8.dp)
                    assertNear("$case: OK's bottom", each.height.dp - 16.dp, bounds(ok).bottom)
                }
            }
        }
    }

    /**
     * By the bounds the screen draws, not the formula: the picker's sticker line (from its label to the last major's right edge) stands in the
     * middle of the card, and the row of chips ends where the stickers end (within what the nineteen children of a line round to whole
     * pixels, half a pixel each: `rounding`, 6 dp at the 800 dp phone's 1.5 px a dp, less on a phone), on the three phones and the 595 dp
     * one, in every language of the app at the normal text and at twice it; and the title keeps clear of the card's edge at twice the text. The
     * rule over the chips went with the rows Play and How far (2026-12-04).
     */
    @Test
    fun scales_the_pickers_line_is_centred_and_its_chips_end_where_the_stickers_end() {
        scales.show(scales.everyScaleKey)
        scales.openPage(ScaleKind.SCALE)
        fun sticker(): List<DpRect> {
            val all = compose.onAllNodes(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey), useUnmergedTree = true)
            return (0 until all.fetchSemanticsNodes().size).map { all[it].getUnclippedBoundsInRoot() }
        }
        // The last chip of the row, the one that must end where the stickers do: the melodic form's, in each language's own word.
        inEveryLanguage(this::speak) { locale, resources ->
            val lastChips = listOf(resources.getString(R.string.scale_form_melodic))
            for (scale in listOf(1f, 2f)) {
                compose.runOnIdle { scales.textScale = scale }
                compose.waitForIdle()
                for (each in scales.phones) {
                    scales.on(each)
                    val case = "$each, ${locale.language}, text $scale"
                    val rounding = 10f / scales.density
                    val card = bounds(scales.card("scales_picker_card").assertIsDisplayed())
                    val majors = sticker().sortedBy { it.top.value }.take(9)
                    val label = bounds(scales.word(resources.getString(R.string.scale_row_major)))
                    val left = label.left
                    val right = majors.maxOf { it.right }
                    assertNear("$case: the line's middle", (card.left + card.right) / 2, (left + right) / 2, rounding / 2)
                    compose.onNodeWithTag("scales_picker_rule").assertDoesNotExist()
                    lastChips.forEach { chip ->
                        assertNear("$case: \"$chip\" ends where the stickers do", right, bounds(scales.word(chip).assertIsDisplayed()).right, rounding)
                    }
                    // The title's row ends where the stickers do too (it is wider than the title, which shrinks into it), so the title keeps clear of the edge.
                    val titleRow = bounds(compose.onNodeWithTag("scales_picker_title").assertIsDisplayed())
                    assertNear("$case: the title's row ends where the stickers do", right, titleRow.right, rounding)
                    val title = bounds(scales.word(emojiAndWords(resources.getString(R.string.scale_kind_scales)).second))
                    assertTrue("$case: the title $title is inside its row $titleRow", title.right <= titleRow.right + 0.5.dp)
                    assertTrue("$case: the title $title is 12 dp or more from the card's edge ${card.right}", card.right - title.right >= 12.dp)
                }
            }
        }
    }

    /**
     * On its side too the row of chips Minor as stands under the minors' line (at the card's foot, at least [ScalesPickerGeometry.FORMS_GAP]
     * under it), and no chip's tap area meets a sticker's, on the three phones and the cutout's 595 dp one: the upright page's rule
     * (`NotesScreenTest`'s `scales_no_chips_tap_area_meets_a_stickers`).
     */
    @Test
    fun scales_no_chips_tap_area_meets_a_stickers_on_its_side() {
        scales.show()
        scales.openPage(ScaleKind.SCALE)
        for (each in scales.phones) {
            scales.on(each)
            val chips = listOf("natural", "harmonic", "melodic").associateWith { tapArea(scales.word(it)) }
            val stickers = ScaleItems.of(ScaleKind.SCALE).associate { it.storedName to tapArea(compose.onNodeWithTag(scales.stickerTag(it))) }
            assertTapAreasApart("$each", chips, stickers)
        }
    }

    // ---- Pick on its side (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick"): the four pictures in one row of four in
    // the card, a page's stickers in the card, the ⬅️ and OK in the column; OK, the ⬅️ and the phone's Back go from a page to the four
    // pictures and from the four pictures out of Pick, as upright ----

    /**
     * Pick opens on its four pictures, in one row across the card: the title over the four tiles in the pages' order, each as wide and as
     * tall as the others, [ScalesSidewaysGeometry.PICTURES_GAP] apart and [ScalesSidewaysGeometry.PICTURES_SIDE] in from the card's inside,
     * their shadows inside it; no sticker, no staff and no dots; the ⬅️ ("Back to the game") at the column's head and OK low. On the three
     * phones and the cutout's 595 dp one.
     */
    @Test
    fun scales_pick_opens_on_its_four_pictures_in_one_row_on_every_phone() {
        scales.show(scales.everything)
        scales.openPicker()
        for (each in scales.phones) {
            scales.on(each)
            val card = bounds(scales.card("scales_picker_card").assertIsDisplayed())
            val inner = DpRect(card.left + OutlineWidth, card.top + OutlineWidth, card.right - OutlineWidth, card.bottom - OutlineWidth)
            val title = bounds(scales.word(scales.picturesTitle).assertIsDisplayed())
            val tiles = ScaleKind.entries.map { bounds(compose.onNodeWithTag(scales.tileTag(it)).assertIsDisplayed()) }
            val wide = ScalesSidewaysGeometry.tileWidth((inner.right - inner.left).value - 2 * ScalesSidewaysGeometry.PICTURES_SIDE).dp
            tiles.forEachIndexed { index, tile ->
                val kind = ScaleKind.entries[index]
                assertNear("$each: $kind's top is the first's", tiles.first().top, tile.top, tolerance = 0.5f)
                assertNear("$each: $kind's height is the first's", tiles.first().bottom - tiles.first().top, tile.bottom - tile.top, tolerance = 0.5f)
                assertNear("$each: $kind's width", wide, tile.right - tile.left, tolerance = 1f)
                assertTrue("$each: $kind $tile stands under the title $title", tile.top >= title.bottom)
                assertTrue(
                    "$each: $kind $tile and its shadow are not inside the card's inner box $inner",
                    tile.left >= inner.left && tile.right <= inner.right + 0.5.dp && tile.bottom + ScalesPickerGeometry.TILE_DEPTH <= inner.bottom + 0.5.dp,
                )
            }
            tiles.zipWithNext().forEach { (left, right) ->
                assertNear("$each: the gap between two tiles", ScalesSidewaysGeometry.PICTURES_GAP.dp, right.left - left.right, tolerance = 1f)
            }
            assertNear("$each: the first tile's room from the card's inside", ScalesSidewaysGeometry.PICTURES_SIDE.dp, tiles.first().left - inner.left, tolerance = 1f)
            assertNear("$each: the last tile's room from the card's inside", ScalesSidewaysGeometry.PICTURES_SIDE.dp, inner.right - tiles.last().right, tolerance = 1f)
            assertTrue("$each: the title $title is inside the card $inner", title.left >= inner.left && title.right <= inner.right && title.top >= inner.top)
            assertEquals("$each: no sticker on the four pictures", 0, scales.stickerCount())
            compose.onNodeWithContentDescription("Your scale").assertDoesNotExist()
            compose.onAllNodes(hasContentDescription("Round progress", substring = true)).assertCountEquals(0)
            scales.pick().assertDoesNotExist()
            val key = bounds(scales.backKey(scales.backToGame).assertIsDisplayed())
            val ok = bounds(scales.word("OK").assertIsDisplayed())
            assertTrue("$each: the ⬅️ $key heads the column over OK $ok", key.bottom <= ok.top && key.left >= card.right)
            assertNear("$each: OK's bottom", each.height.dp - 16.dp, ok.bottom)
        }
    }

    /**
     * A tile opens its page on its side too: the page's title (its tile's word, its emoji a picture before it), its own stickers and
     * no other page's, the row Minor as on the Scales page only, no tile; the ⬅️ says "Back to the pictures". OK goes back to the four
     * pictures, and closes nothing.
     */
    @Test
    fun scales_a_tile_opens_its_page_on_its_side() {
        scales.show(scales.everything)
        ScaleKind.entries.forEachIndexed { index, kind ->
            scales.openPage(kind)
            scales.word(scales.tileWords[index]).assertIsDisplayed()
            ScaleItems.of(kind).forEach { compose.onNodeWithTag(scales.stickerTag(it)).assertIsDisplayed() }
            (ScaleItems.ALL - ScaleItems.of(kind).toSet()).forEach { compose.onNodeWithTag(scales.stickerTag(it)).assertDoesNotExist() }
            assertEquals("$kind: a sticker for each of its things", ScaleItems.of(kind).size, scales.stickerCount())
            ScaleKind.entries.forEach { compose.onNodeWithTag(scales.tileTag(it)).assertDoesNotExist() }
            if (kind == ScaleKind.SCALE) scales.word("Minor as").assertIsDisplayed() else scales.word("Minor as").assertDoesNotExist()
            scales.backKey("Back to the pictures").assertIsDisplayed()
            scales.backKey(scales.backToGame).assertDoesNotExist()
            scales.pressOk()
            scales.assertOnTheFourPictures("$kind: OK on the page")
            scales.backKey(scales.backToGame).assertIsDisplayed()
            scales.pressOk()
        }
        assertTrue("Pick closed nothing", scales.closed.isEmpty())
    }

    /** The short pages on their side: each line under its label, the chromatic scales under "Start on", the sevenths under their two. */
    @Test
    fun scales_the_short_pages_labels_stand_over_their_lines_on_its_side() {
        scales.show(scales.everything)
        for (each in threePhones) {
            scales.on(each)
            scales.openPage(ScaleKind.CHROMATIC)
            val startOn = bounds(scales.word("Start on"))
            ChromaticScale.entries.map { bounds(compose.onNodeWithTag(scales.stickerTag(it))) }.forEach {
                assertTrue("$each: $it stands under \"Start on\" $startOn", it.top >= startOn.bottom)
            }
            assertEquals("$each: one line of four", 1, ChromaticScale.entries.map { bounds(compose.onNodeWithTag(scales.stickerTag(it))).top }.distinct().size)
            scales.pressOk()
            compose.onNodeWithTag(scales.tileTag(ScaleKind.SEVENTH)).performClick()
            scales.letPickSettle()
            val dominant = bounds(scales.word("Dominant, in"))
            val diminished = bounds(scales.word("Diminished, start on"))
            val dominants = SeventhChord.entries.filter { it.shape == Shape.DOMINANT_SEVENTH }.map { bounds(compose.onNodeWithTag(scales.stickerTag(it))) }
            val eFlat = bounds(compose.onNodeWithTag(scales.stickerTag(SeventhChord.DIMINISHED_FROM_E_FLAT)))
            assertEquals("$each: one line of three", 1, dominants.map { it.top }.distinct().size)
            dominants.forEach { assertTrue("$each: $it stands between its label and the next", it.top >= dominant.bottom && it.bottom <= diminished.top) }
            assertTrue("$each: E♭ stands under its label", eFlat.top >= diminished.bottom)
            assertTrue("$each: the labels start where their lines do", abs((dominant.left - dominants.minOf { it.left }).value) <= 1f)
            scales.pressOk()
            scales.pressOk()
        }
    }

    /**
     * The ⬅️ and the phone's Back on its side: from a page to the four pictures, from the four pictures out of Pick, and only then out of
     * the game. A screen reader hears where the ⬅️ goes: "Back to the pictures" on a page, "Back to the game" on the four pictures.
     */
    @Test
    fun scales_the_back_key_and_the_phones_back_go_from_a_page_to_the_pictures_on_its_side() {
        scales.show()
        scales.openPage(ScaleKind.SEVENTH)
        scales.backKey("Back to the pictures").performClick()
        compose.waitForIdle()
        scales.assertOnTheFourPictures("the ⬅️ on a page")
        assertEquals("the key goes to the four pictures, not to the grid", emptyList<String>(), scales.closed)
        scales.backKey(scales.backToGame).performClick()
        compose.waitForIdle()
        scales.word(scales.picturesTitle).assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
        scales.openPage(ScaleKind.ARPEGGIO)
        scales.back.press(compose)
        scales.assertOnTheFourPictures("the phone's Back on a page")
        scales.back.press(compose)
        scales.word(scales.picturesTitle).assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
        assertEquals("the phone's Back closed Pick, not the game", emptyList<String>(), scales.closed)
        scales.back.press(compose)
        assertEquals("and then it is the game's", listOf("back_button"), scales.closed)
    }

    @Test
    fun scales_the_back_key_on_a_page_is_named_back_to_the_pictures_on_its_side_in_croatian() {
        scales.language = Locale.forLanguageTag("hr")
        scales.show()
        compose.onNodeWithContentDescription("Odaberi ljestvice").performClick()
        scales.letPickSettle()
        scales.backKey("Natrag na igru").assertIsDisplayed()
        scales.backKey("Natrag na slike").assertDoesNotExist()
        compose.onNodeWithTag(scales.tileTag(ScaleKind.CHROMATIC)).performClick()
        scales.letPickSettle()
        scales.backKey("Natrag na slike").assertIsDisplayed()
        scales.backKey("Natrag na igru").assertDoesNotExist()
        scales.backKey("Natrag na slike").performClick()
        compose.waitForIdle()
        scales.backKey("Natrag na igru").assertIsDisplayed()
    }

    /**
     * The same walk in every language of the app, the ⬅️'s names read from each language's own strings (the Croatian test above keeps
     * its exact words): back to the game on the four pictures, back to the pictures on a page, and OK closes Pick for the next language.
     */
    @Test
    fun scales_the_back_key_on_a_page_is_named_back_to_the_pictures_on_its_side_in_every_language() {
        scales.show()
        inEveryLanguage(this::speak, recover = { resources -> runCatching { scales.pressOk(resources.getString(R.string.choose_notes_done)) } }) { _, resources ->
            val toGame = resources.getString(R.string.back_to_game)
            val toPictures = resources.getString(R.string.back_to_pictures)
            compose.onNodeWithContentDescription(resources.getString(R.string.choose_scales)).performClick()
            scales.letPickSettle()
            scales.backKey(toGame).assertIsDisplayed()
            scales.backKey(toPictures).assertDoesNotExist()
            compose.onNodeWithTag(scales.tileTag(ScaleKind.CHROMATIC)).performClick()
            scales.letPickSettle()
            scales.backKey(toPictures).assertIsDisplayed()
            scales.backKey(toGame).assertDoesNotExist()
            scales.backKey(toPictures).performClick()
            compose.waitForIdle()
            scales.backKey(toGame).assertIsDisplayed()
            // OK closes Pick for the next language, after the double tap's time the four pictures see no touch for.
            scales.letPickSettle()
            scales.pressOk(resources.getString(R.string.choose_notes_done))
        }
    }

    /** A tap at [point] of the window, with the clock paused: what it changed is composed, about 50 ms of frames, well inside a double tap. */
    private fun tapOnce(point: Offset) {
        compose.onRoot().performTouchInput { click(point) }
        compose.waitForIdle()
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
    }

    private fun centreOf(node: SemanticsNodeInteraction): Offset = node.fetchSemanticsNode().boundsInRoot.center

    /**
     * On its side a level of Pick takes no touch for a double tap's time after it comes up, as upright: a double tap on a tile opens its
     * page with the first tap and switches nothing with the second; a sticker, a chip and OK in the column take no tap that soon either.
     * Once the page has stood the wait, the sticker switches and OK goes back to the four pictures.
     */
    @Test
    fun scales_on_its_side_a_page_takes_no_touch_for_a_double_tap_after_its_tile_opened_it() {
        scales.show(at = Phone(640, 360))
        compose.mainClock.autoAdvance = false
        tapOnce(centreOf(scales.pick()))
        compose.mainClock.advanceTimeBy(scales.doubleTapMillis + 100)
        val tile = centreOf(compose.onNodeWithTag(scales.tileTag(ScaleKind.SCALE)))
        tapOnce(tile) // the page comes up
        compose.onNodeWithTag(scales.stickerTag(KeyScale(ScaleKey.C_MAJOR))).assertIsDisplayed()
        tapOnce(tile) // the second tap of the double
        val c = centreOf(compose.onNodeWithTag(scales.stickerTag(KeyScale(ScaleKey.C_MAJOR))))
        tapOnce(c)
        tapOnce(centreOf(scales.word("harmonic")))
        tapOnce(centreOf(scales.word("OK")))
        assertEquals("nothing switched while the page was new", emptyList<ScaleItem>(), scales.itemsToggled)
        assertEquals(emptyList<Mode>(), scales.formsToggled)
        compose.onNodeWithTag(scales.stickerTag(KeyScale(ScaleKey.C_MAJOR))).assertIsDisplayed()
        compose.mainClock.advanceTimeBy(scales.doubleTapMillis + 100)
        tapOnce(c)
        assertEquals("after the wait the sticker switches its thing", listOf<ScaleItem>(KeyScale(ScaleKey.C_MAJOR)), scales.itemsToggled)
        tapOnce(centreOf(scales.word("OK")))
        scales.word(scales.picturesTitle).assertIsDisplayed()
    }

    /**
     * Tap, tap on a page's OK on its side: OK stands in the column's same place on both levels, so the first tap goes back to the four
     * pictures and the second, on their OK, closes nothing; a tile opens nothing either while the pictures are that new. After a double
     * tap's time the tile opens its page.
     */
    @Test
    fun scales_on_its_side_a_double_tap_on_a_pages_ok_does_not_close_pick() {
        scales.show(at = Phone(800, 360))
        scales.openPage(ScaleKind.ARPEGGIO)
        compose.mainClock.autoAdvance = false
        val ok = centreOf(scales.word("OK"))
        tapOnce(ok) // back to the four pictures
        scales.word(scales.picturesTitle).assertIsDisplayed()
        tapOnce(ok) // the second tap of the double, on the pictures' OK
        scales.word(scales.picturesTitle).assertIsDisplayed()
        compose.onNodeWithContentDescription("Your scale").assertDoesNotExist()
        val chromatic = centreOf(compose.onNodeWithTag(scales.tileTag(ScaleKind.CHROMATIC)))
        tapOnce(chromatic)
        compose.onNodeWithTag(scales.stickerTag(ChromaticScale.FROM_G)).assertDoesNotExist()
        compose.mainClock.advanceTimeBy(scales.doubleTapMillis + 100)
        tapOnce(chromatic)
        compose.onNodeWithTag(scales.stickerTag(ChromaticScale.FROM_G)).assertIsDisplayed()
    }

    /** The ⬅️ and the phone's Back are not held back on its side either: a way back is never a tap the child did not mean. */
    @Test
    fun scales_on_its_side_the_back_key_and_the_phones_back_are_not_held_back_on_a_new_level() {
        scales.show(at = Phone(640, 360))
        scales.openPicker()
        compose.mainClock.autoAdvance = false
        tapOnce(centreOf(compose.onNodeWithTag(scales.tileTag(ScaleKind.SCALE)))) // the page comes up
        tapOnce(centreOf(scales.backKey("Back to the pictures"))) // at once
        scales.word(scales.picturesTitle).assertIsDisplayed()
        scales.back.press(compose) // at once, on the pictures just come back
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        scales.word(scales.picturesTitle).assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
    }

    /** Under the four pictures and under every page on its side the staff stays away, so the microphone stays closed until Pick closes. */
    @Test
    fun scales_the_microphone_stays_closed_under_every_level_of_pick_on_its_side() {
        scales.show()
        compose.waitForIdle()
        assertEquals(listOf(true), scales.onScreen)
        scales.openPicker()
        assertEquals("Pick takes the staff away", listOf(true, false), scales.onScreen)
        for (kind in ScaleKind.entries) {
            compose.onNodeWithTag(scales.tileTag(kind)).performClick()
            scales.letPickSettle()
            compose.onNodeWithTag(scales.stickerTag(ScaleItems.of(kind).last())).performClick()
            scales.pressOk()
        }
        scales.back.press(compose)
        compose.onNodeWithTag(scales.tileTag(ScaleKind.SCALE)).assertDoesNotExist()
        assertEquals("nothing opened it until Pick closed", listOf(true, false, true), scales.onScreen)
    }

    /**
     * A tile on its side holds as many beads as its width gives ([ScalesPickerGeometry.tileBeads] with the sideways tile's air), the plain
     * "…" bead counted: six on the 915 dp phone, five at 800, three at 640 and two at the cutout's 595 (one thing and "…").
     */
    @Test
    fun scales_on_its_side_a_tile_holds_as_many_beads_as_its_width_gives() {
        scales.show(scales.everything)
        scales.openPicker()
        val englishLabels = listOf("C", "G", "D", "A", "E", "F", "B♭", "E♭", "A♭")
        listOf(Phone(915, 411) to 6, Phone(800, 360) to 5, Phone(640, 360) to 3, Phone(595, 360) to 2).forEach { (each, holds) ->
            scales.on(each)
            val shown = compose.onNodeWithTag(scales.tileTag(ScaleKind.SCALE)).fetchSemanticsNode().config[ScaleTileBeadsKey]
            assertEquals("$each: the first ${holds - 1} things and the plain bead", englishLabels.take(holds - 1) + "…", shown)
        }
    }

    /**
     * A tile's staff stands on screen at [ScalesSidewaysGeometry.tilePictureScale] times its upright size ([ScalesPickerGeometry.TILE_PICTURE],
     * 104 x 50 dp), the scale worked out from the tile's width on screen: about 141 x 68 dp on the 915 dp phone, 118.5 x 57 at 800, 78.5 x
     * 38 at 640 and 67 x 32 at 595. The staff is drawn under a density of its own, so its box is read from its pixels.
     */
    @Test
    fun scales_on_its_side_a_tiles_staff_is_drawn_at_the_tiles_picture_scale() {
        scales.show(scales.everything)
        scales.openPicker()
        for (each in scales.phones) {
            scales.on(each)
            ScaleKind.entries.forEach { kind ->
                val tile = bounds(compose.onNodeWithTag(scales.tileTag(kind)))
                val scale = ScalesSidewaysGeometry.tilePictureScale((tile.right - tile.left).value)
                val staff = scales.boundsInHostDp("scale_tile_picture_${kind.name}")
                val drawn = ScalesPickerGeometry.TILE_PICTURE
                assertNear("$each: $kind's staff's width at $scale", drawn.width * scale, staff.right - staff.left, tolerance = 1f)
                assertNear("$each: $kind's staff's height at $scale", drawn.height * scale, staff.bottom - staff.top, tolerance = 1f)
            }
        }
    }

    /**
     * On its side a tile is a button named by its word and what is chosen in it, as upright; its word, its emoji and its beads say nothing
     * of their own to a screen reader.
     */
    @Test
    fun scales_on_its_side_a_tile_is_named_and_its_words_are_hidden() {
        val choice = ScaleChoice(setOf(KeyArpeggio(ScaleKey.G_MAJOR), KeyArpeggio(ScaleKey.E_MINOR), KeyScale(ScaleKey.G_MAJOR)), setOf(Mode.NATURAL_MINOR))
        scales.show(scalesUiState(choice = choice))
        scales.openPicker()
        fun named(kind: ScaleKind) = compose.onNodeWithTag(scales.tileTag(kind)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
        assertEquals(listOf("Arpeggios: G major arpeggio, E minor arpeggio"), named(ScaleKind.ARPEGGIO))
        assertEquals(listOf("Sevenths"), named(ScaleKind.SEVENTH))
        ScaleKind.entries.forEach { kind ->
            val texts = compose.onAllNodes(hasAnyAncestor(hasTestTag(scales.tileTag(kind))) and hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
            assertTrue("$kind: the word and the beads: ${texts.size}", texts.isNotEmpty())
            texts.forEach { assertTrue("$kind: ${it.config.getOrNull(SemanticsProperties.Text)} is hidden", SemanticsProperties.HideFromAccessibility in it.config) }
        }
    }

    /** Every word of [levels] whole, and every part of Pick inside the card with nothing scrolling, on every phone at [scale] times the text, in the language [levels] is in. */
    private fun assertEveryLevelFitsIn(levels: LevelWords, scale: Float) {
        for (each in scales.phones) {
            scales.on(each)
            for (kind in listOf<ScaleKind?>(null) + ScaleKind.entries) {
                if (kind == null) {
                    compose.onNodeWithContentDescription(levels.pick).performClick()
                    scales.letPickSettle()
                } else {
                    compose.onNodeWithTag(scales.tileTag(kind)).performClick()
                    scales.letPickSettle()
                }
                val case = "$each, ${levels.locale.language}, text $scale, ${kind ?: "the four pictures"}"
                assertEquals("$case: something scrolls", 0, compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
                val card = bounds(scales.card("scales_picker_card").assertIsDisplayed())
                val inner = DpRect(card.left + OutlineWidth, card.top + OutlineWidth, card.right - OutlineWidth, card.bottom - OutlineWidth)
                fun assertWithin(what: String, box: DpRect, room: DpRect = inner, hang: Dp = 0.dp) = assertTrue(
                    "$case: $what $box (and $hang under it) is not inside $room",
                    box.left >= room.left - 0.5.dp && box.right <= room.right + 0.5.dp && box.top >= room.top - 0.5.dp && box.bottom + hang <= room.bottom + 0.5.dp,
                )
                val words = if (kind == null) listOf(levels.pictures) else levels.pages.getValue(kind)
                words.forEach { text ->
                    val node = compose.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
                    assertWhole("$case: \"$text\"", node, textScale = scale)
                    assertWithin("\"$text\"", bounds(node))
                }
                if (kind == null) {
                    ScaleKind.entries.forEachIndexed { index, tileKind ->
                        val tile = bounds(compose.onNodeWithTag(scales.tileTag(tileKind)))
                        assertWithin("the tile $tileKind", tile, hang = ScalesPickerGeometry.TILE_DEPTH)
                        val tileInner = DpRect(tile.left + OutlineWidth, tile.top + OutlineWidth, tile.right - OutlineWidth, tile.bottom - OutlineWidth)
                        val inTile = hasAnyAncestor(hasTestTag(scales.tileTag(tileKind)))
                        val tileWord = compose.onNode(inTile and hasText(levels.tiles[index]), useUnmergedTree = true)
                        assertWhole("$case: \"${levels.tiles[index]}\"", tileWord, textScale = scale)
                        assertWithin("\"${levels.tiles[index]}\"", bounds(tileWord), tileInner)
                        assertWithin("$tileKind's staff", scales.boundsInHostDp("scale_tile_picture_${tileKind.name}"), tileInner)
                        assertWithin("$tileKind's beads", bounds(compose.onNode(inTile and hasTestTag("pick_dots"), useUnmergedTree = true)), tileInner)
                    }
                } else {
                    val stickers = compose.onAllNodes(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey), useUnmergedTree = true)
                    assertEquals("$case: a sticker for each of its things", ScaleItems.of(kind).size, stickers.fetchSemanticsNodes().size)
                    (0 until ScaleItems.of(kind).size).forEach { assertWithin("a sticker", stickers[it].getUnclippedBoundsInRoot(), hang = NoteKeyDepth) }
                    val stars = compose.onAllNodes(hasTestTag("key_star"), useUnmergedTree = true)
                    (0 until stars.fetchSemanticsNodes().size).forEach { assertWithin("a star", stars[it].getUnclippedBoundsInRoot()) }
                }
                val ok = scales.word(levels.ok).assertIsDisplayed()
                assertWhole("$case: OK", compose.onNodeWithText(levels.ok, useUnmergedTree = true), textScale = scale)
                assertInside(each, "$case: OK", ok, shadow = 8.dp)
                if (kind == null) {
                    // Back on the four pictures for the next page: OK there would close Pick.
                    continue
                }
                scales.word(levels.ok).performClick()
                scales.letPickSettle()
            }
            scales.word(levels.ok).performClick()
            scales.letPickSettle()
        }
    }

    /** What a test reads on Pick's levels in one language: the Pick button's name, the four pictures' title, the tiles' words on its side, each page's words, OK. */
    private class LevelWords(
        val locale: Locale,
        val pick: String,
        val pictures: String,
        val tiles: List<String>,
        val pages: Map<ScaleKind, List<String>>,
        val ok: String,
    )

    /** The words of Pick's levels in [locale], read from the language's own strings: a tile's word on its side is its kind's title less its emoji. */
    private fun levelWordsOf(locale: Locale): LevelWords {
        val resources = resourcesIn(locale)
        fun text(id: Int) = resources.getString(id)
        fun kindWord(kind: ScaleKind) = emojiAndWords(text(scaleKindRes(kind))).second
        return LevelWords(
            locale, text(R.string.choose_scales), emojiAndWords(text(R.string.scales_pick_title)).second,
            ScaleKind.entries.map { kindWord(it) },
            mapOf(
                ScaleKind.SCALE to listOf(
                    kindWord(ScaleKind.SCALE), text(R.string.scale_row_major), text(R.string.scale_row_minor), text(R.string.scale_row_forms),
                    text(R.string.scale_form_natural), text(R.string.scale_form_harmonic), text(R.string.scale_form_melodic),
                ),
                ScaleKind.ARPEGGIO to listOf(kindWord(ScaleKind.ARPEGGIO), text(R.string.scale_row_major), text(R.string.scale_row_minor)),
                ScaleKind.CHROMATIC to listOf(kindWord(ScaleKind.CHROMATIC), text(R.string.scale_row_start_on)),
                ScaleKind.SEVENTH to listOf(kindWord(ScaleKind.SEVENTH), text(R.string.scale_row_dominant_in), text(R.string.scale_row_diminished_on)),
            ),
            text(R.string.choose_notes_done),
        )
    }

    /** Pick is open once, and the language changes under it: each language starts on the closed tab and ends there (OK closes Pick). */
    private fun assertEveryLevelFits(scale: Float) {
        scales.textScale = scale
        scales.show(scales.everything)
        inEveryLanguage(this::speak) { locale, _ -> assertEveryLevelFitsIn(levelWordsOf(locale), scale) }
    }

    @Test
    fun scales_every_level_of_pick_fits_on_its_side_in_every_language() = assertEveryLevelFits(1f)

    @Test
    fun scales_every_level_of_pick_fits_on_its_side_in_every_language_at_twice_the_text() = assertEveryLevelFits(2f)

    /**
     * Pick opens on its four pictures every time (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick"), whichever way the
     * last Pick was left: OK, the ⬅️ or the phone's Back, each of which goes from a page to the four pictures first and only from there
     * out of Pick, on its side and upright, and with a turn of the phone between a page and its way out. No way out of Pick leaves a page
     * open, so Pick has nothing to set back when it opens.
     */
    @Test
    fun scales_pick_always_opens_on_the_four_pictures() {
        scales.show(scales.everything)
        // Upright the host is a 412 x 915 dp window (the host takes a rail's 92 dp off the width it is given), so the upright Pick needs no scroll.
        fun turn(upright: Boolean) {
            compose.runOnIdle {
                scales.sideways = !upright
                scales.phone = if (upright) Phone(412 + 92, 915) else Phone(915, 411)
            }
            compose.waitForIdle()
        }
        val ways = listOf<Pair<String, () -> Unit>>(
            "OK" to { scales.pressOk() },
            "the back key" to {
                compose.onNode(hasContentDescription("Back to the", substring = true)).performClick()
                compose.waitForIdle()
                scales.letPickSettle()
            },
            "the phone's Back" to {
                scales.back.press(compose)
                scales.letPickSettle()
            },
        )
        for (upright in listOf(false, true)) {
            for ((way, out) in ways) {
                for (kind in ScaleKind.entries) {
                    val case = "${if (upright) "upright" else "on its side"}, $kind, by $way"
                    turn(upright)
                    scales.openPage(kind)
                    out()
                    scales.assertOnTheFourPictures("$case: back from the page")
                    out()
                    scales.word(scales.picturesTitle).assertDoesNotExist()
                    compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
                    scales.openPicker()
                    scales.assertOnTheFourPictures("$case: Pick again")
                    scales.pressOk()
                }
            }
        }
        // A page opened upright, the phone turned, and OK on its side: the four pictures, and Pick still open.
        turn(upright = true)
        scales.openPage(ScaleKind.SEVENTH)
        turn(upright = false)
        scales.letPickSettle()
        compose.onNodeWithTag(scales.stickerTag(SeventhChord.DIMINISHED_FROM_E_FLAT)).assertIsDisplayed()
        scales.pressOk()
        scales.assertOnTheFourPictures("a page left by OK on its side after a turn")
        scales.pressOk()
        turn(upright = true)
        scales.openPicker()
        scales.assertOnTheFourPictures("upright again")
        assertEquals("no way out of Pick closed the game", emptyList<String>(), scales.closed)
    }
}
