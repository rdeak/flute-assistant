// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.listen.MicAccess
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertTapAreasApart
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.change
import hr.bertlab.fluteassistant.ui.common.layoutOf
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.tapArea
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The scales game's steps before a round (2026-12-22, spec `2026-12-22-scales-tap-to-play-design.md`): its four pictures, a kind's stickers,
 * and a tap on a sticker that plays that thing; upright and on a phone's side.
 */
@RunWith(AndroidJUnit4::class)
class ScaleStepsTest {

    @get:Rule
    val compose = createComposeRule()

    private val scales = ScalesOnItsSide(compose)

    private val gScale = KeyScale(ScaleKey.G_MAJOR)
    private val eMinor = KeyScale(ScaleKey.E_MINOR)
    private val chips = listOf("natural", "harmonic", "melodic")

    /** Runs [check] upright at the tab's least height on a 360 dp phone, or on the least phone's side: one composition a test. */
    private fun shown(sideways: Boolean, initial: ScaleUiState = scalesStep()) {
        if (!sideways) scales.stand(360, 602)
        scales.show(initial, at = if (sideways) Phone(640, 360) else scales.phone)
    }

    private fun assertNoOldPick(case: String) {
        listOf("Choose scales", "Choose notes").forEach { compose.onAllNodes(hasContentDescription(it)).assertCountEquals(0) }
        assertEquals("$case: OK", 0, compose.onAllNodes(hasText("OK")).fetchSemanticsNodes().size)
    }

    private fun theSteps(sideways: Boolean) {
        shown(sideways)
        scales.assertOnThePictures("the tile")
        assertNoOldPick("the pictures")
        scales.tap(scales.tileTag(ScaleKind.SEVENTH))
        scales.assertOnTheStickers(ScaleKind.SEVENTH, "the tile's tap")
        scales.word("Sevenths").assertIsDisplayed()
        assertNoOldPick("the stickers")
        scales.tap(scales.stickerTag(SeventhChord.DOMINANT_IN_G))
        assertEquals(listOf<ScaleItem>(SeventhChord.DOMINANT_IN_G), scales.itemsPlayed)
        scales.word("Seventh in G").assertIsDisplayed()
        assertNoOldPick("the round")

        // The ⬅️, named for where it goes, a step at a time.
        scales.backKey("Back to the stickers").performClick()
        scales.assertOnTheStickers(ScaleKind.SEVENTH, "the ⬅️ from the round")
        scales.backKey("Back to the pictures").performClick()
        scales.assertOnThePictures("the ⬅️ from the stickers")
        scales.backKey("Back to the games").performClick()
        assertEquals(listOf("back_key"), scales.closed)

        // The phone's Back the same, from the summary too.
        compose.change { scales.ui.value = scales.summary() }
        assertNoOldPick("the summary")
        scales.backKey("Back to the stickers").assertIsDisplayed()
        scales.back.press(compose)
        scales.assertOnTheStickers(ScaleKind.SCALE, "Back from the summary")
        scales.back.press(compose)
        scales.assertOnThePictures("Back from the stickers")
        scales.back.press(compose)
        assertEquals(listOf("back_key", "back_button"), scales.closed)
    }

    @Test
    fun the_steps_and_the_way_back_upright() = theSteps(sideways = false)

    @Test
    fun the_steps_and_the_way_back_on_its_side() = theSteps(sideways = true)

    /** The microphone is asked for as a round comes, never before; Not now goes back to the stickers, which show again. */
    private fun theMicrophoneCard(sideways: Boolean) {
        scales.microphone = MicAccess()
        shown(sideways)
        scales.assertOnThePictures("without the microphone")
        scales.tap(scales.tileTag(ScaleKind.SCALE))
        scales.assertOnTheStickers(ScaleKind.SCALE, "without the microphone")
        assertEquals("no staff yet", false, scales.onScreen.last())
        scales.tap(scales.stickerTag(gScale))
        scales.word("Can I listen?").assertIsDisplayed()
        assertEquals("no staff under the card", false, scales.onScreen.last())
        scales.letSettle()
        scales.word("Not now").performClick()
        compose.waitForIdle()
        scales.assertOnTheStickers(ScaleKind.SCALE, "Not now")
        assertTrue(scales.closed.isEmpty())
    }

    @Test
    fun the_microphone_card_comes_with_the_round_upright() = theMicrophoneCard(sideways = false)

    @Test
    fun the_microphone_card_comes_with_the_round_on_its_side() = theMicrophoneCard(sideways = true)

    private fun centerOf(node: SemanticsNodeInteraction): Offset = node.fetchSemanticsNode().boundsInRoot.center

    /** A tap at [point], the clock held, and three frames for what it did to be composed: well inside a double tap. */
    private fun tapAt(point: Offset) {
        compose.onRoot().performTouchInput { click(point) }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
    }

    /**
     * Every sticker of a page double tapped, on every phone: one play and no step further, whatever of the round now stands under the finger
     * (the scale's name, which would save another range). After the wait the name takes a tap.
     */
    @Test
    fun a_double_tap_on_a_sticker_plays_once_and_goes_no_further() {
        scales.show()
        compose.mainClock.autoAdvance = false
        var played = 0
        for (each in listOf(Phone(640, 360), Phone(915, 411), null)) {
            compose.change { if (each == null) scales.stand(360, 602) else scales.phone = each }
            for (item in ScaleItems.ALL) {
                compose.change { scales.ui.value = scalesStep(item.kind) }
                repeat(2) { compose.mainClock.advanceTimeByFrame() }
                scales.letSettle()
                val point = centerOf(compose.onNodeWithTag(scales.stickerTag(item)))
                tapAt(point)
                tapAt(point)
                played++
                assertEquals("$each, $item: played once", played, scales.itemsPlayed.size)
                assertEquals("$each, $item: no further", 0, scales.furthers)
            }
        }
        scales.letSettle()
        tapAt(centerOf(compose.onNodeWithTag("scale_hero_pill")))
        assertEquals("after the wait the name goes further", 1, scales.furthers)
    }

    /** A turn starts no wait: what stood there takes a tap at once on the other layout, a picture and a sticker. */
    @Test
    fun a_turn_does_not_start_the_wait_again() {
        shown(sideways = true)
        compose.mainClock.autoAdvance = false
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        scales.letSettle()
        fun turn(upright: Boolean) {
            compose.change { if (upright) scales.stand(360, 602) else { scales.sideways = true; scales.phone = Phone(640, 360) } }
            repeat(2) { compose.mainClock.advanceTimeByFrame() }
        }
        turn(upright = true)
        tapAt(centerOf(compose.onNodeWithTag(scales.tileTag(ScaleKind.SCALE))))
        assertEquals("the picture at once after the turn", ScaleKind.SCALE, scales.ui.value.page)
        scales.letSettle()
        turn(upright = false)
        tapAt(centerOf(compose.onNodeWithTag(scales.stickerTag(gScale))))
        assertEquals("the sticker at once after the turn", listOf<ScaleItem>(gScale), scales.itemsPlayed)
    }

    /** The microphone card comes where the stickers stood: a sticker's second tap answers neither of its buttons, and a tap after the wait does. */
    @Test
    fun a_double_tap_on_a_sticker_answers_nothing_on_the_microphone_card() {
        scales.microphone = MicAccess()
        shown(sideways = false, scalesStep(ScaleKind.SCALE))
        compose.mainClock.autoAdvance = false
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        scales.letSettle()
        tapAt(centerOf(compose.onNodeWithTag(scales.stickerTag(gScale))))
        val yes = centerOf(scales.word("Yes"))
        val notNow = centerOf(scales.word("Not now"))
        tapAt(yes)
        tapAt(notNow)
        assertEquals("Yes inside the wait", 0, scales.microphoneAsked)
        assertTrue("Not now inside the wait", scales.ui.value.playing)
        scales.letSettle()
        tapAt(yes)
        assertEquals("Yes after it", 1, scales.microphoneAsked)
        tapAt(notNow)
        assertEquals("Not now after it", false, scales.ui.value.playing)
    }

    /** A double tap on a picture opens its stickers and plays none; the ⬅️ and the phone's Back are never held back. */
    private fun aDoubleTapOnAPicture(sideways: Boolean) {
        shown(sideways)
        compose.mainClock.autoAdvance = false
        for (kind in ScaleKind.entries) {
            compose.change { scales.ui.value = scalesStep() }
            repeat(2) { compose.mainClock.advanceTimeByFrame() }
            val point = centerOf(compose.onNodeWithTag(scales.tileTag(kind)))
            tapAt(point)
            assertEquals("the pictures take no touch as they come", null, scales.ui.value.page)
            scales.letSettle()
            tapAt(point)
            tapAt(point)
            scales.assertOnTheStickers(kind, "a double tap on its picture")
        }
        assertTrue("nothing played", scales.itemsPlayed.isEmpty())
        tapAt(centerOf(scales.backKey("Back to the pictures")))
        scales.assertOnThePictures("the ⬅️ at once")
        scales.back.press(compose)
        assertEquals(listOf("back_button"), scales.closed)
    }

    @Test
    fun a_double_tap_on_a_picture_plays_nothing_upright() = aDoubleTapOnAPicture(sideways = false)

    @Test
    fun a_double_tap_on_a_picture_plays_nothing_on_its_side() = aDoubleTapOnAPicture(sideways = true)

    /** A turn and another language keep the step: the pictures, the stickers with their chip, and the round. */
    @Test
    fun a_turn_and_another_language_keep_the_step() {
        scales.show(scalesStep())
        fun turnAndSpeak(assertThere: (String) -> Unit) {
            for (upright in listOf(true, false)) {
                compose.change { if (upright) scales.stand(360, 602) else { scales.sideways = true; scales.phone = Phone(640, 360) } }
                assertThere(if (upright) "upright" else "on its side")
            }
            compose.change { scales.language = Locale.forLanguageTag("hr") }
            assertThere("in Croatian")
            compose.change { scales.language = Locale.ENGLISH }
        }
        turnAndSpeak { ScaleKind.entries.forEach { kind -> compose.onNodeWithTag(scales.tileTag(kind)).assertIsDisplayed() } }
        scales.tap(scales.tileTag(ScaleKind.SCALE))
        scales.letSettle()
        scales.word("melodic").performClick()
        turnAndSpeak { case ->
            scales.assertOnTheStickers(ScaleKind.SCALE, case)
            assertEquals(case, Mode.MELODIC_MINOR, scales.ui.value.choice.form)
        }
        scales.word("melodic").assertIsSelected()
        assertEquals("the staff stays away over the turns", listOf(false), scales.onScreen)
        scales.tap(scales.stickerTag(eMinor))
        turnAndSpeak { case ->
            compose.onNodeWithTag("scale_hero_pill").assertIsDisplayed()
            assertEquals("$case: one microphone", listOf(false, true), scales.onScreen)
        }
        assertEquals(listOf<ScaleItem>(eMinor), scales.itemsPlayed)
    }

    /** The chips are one choice of three; a tap on one plays nothing. Only the scales have them. */
    private fun theChips(sideways: Boolean) {
        shown(sideways, scalesStep(ScaleKind.SCALE))
        fun assertChosen(word: String) = chips.forEach { chip ->
            val node = scales.word(chip).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            if (chip == word) node.assertIsSelected() else node.assertIsNotSelected()
        }
        assertChosen("natural")
        scales.letSettle()
        for (chip in listOf("harmonic", "melodic", "melodic", "natural")) {
            scales.word(chip).performClick()
            compose.waitForIdle()
            assertChosen(chip)
        }
        assertTrue("a chip plays nothing", scales.itemsPlayed.isEmpty())
        listOf(ScaleKind.ARPEGGIO, ScaleKind.CHROMATIC, ScaleKind.SEVENTH).forEach { kind ->
            compose.change { scales.ui.value = scalesStep(kind) }
            chips.forEach { scales.word(it).assertDoesNotExist() }
        }
    }

    @Test
    fun the_chips_are_one_choice_of_three_upright() = theChips(sideways = false)

    @Test
    fun the_chips_are_one_choice_of_three_on_its_side() = theChips(sideways = true)

    /** Each sticker is filled by its fifths, a learned one with its star, and is a plain button named by its thing. */
    @Test
    fun a_sticker_fills_as_its_thing_is_learned_and_is_a_button_named_by_it() {
        val progress = ScaleProgress(mapOf(gScale to 3, KeyScale(ScaleKey.D_MAJOR) to 5, KeyArpeggio(ScaleKey.G_MAJOR) to 4))
        scales.show(scalesStep(ScaleKind.SCALE, progress = progress))
        val looks = compose.onAllNodes(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey), useUnmergedTree = true).fetchSemanticsNodes().map { it.config[ScaleStickerDrawnKey] }
        assertEquals("every scale has its sticker", ScaleItems.of(ScaleKind.SCALE).size, looks.size)
        fun drawn(item: ScaleItem) = looks[ScaleItems.of(ScaleKind.SCALE).indexOf(item)]
        assertEquals(0.6f, drawn(gScale).share, 0.001f)
        assertEquals(noteColor(Pitch(Letter.G, 0, 4)), drawn(gScale).letter)
        assertEquals(1f, drawn(KeyScale(ScaleKey.D_MAJOR)).share, 0.001f)
        assertEquals("nothing yet, in its color too", 0f, drawn(eMinor).share, 0.001f)
        compose.onAllNodesWithTag("key_star", useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithContentDescription("D major, learned").assertExists()
        compose.onNodeWithContentDescription("G major").assertExists()
        assertEquals("none is a switch", 0, compose.onAllNodes(isToggleable()).fetchSemanticsNodes().size)
        compose.onNodeWithTag(scales.stickerTag(gScale)).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        compose.change { scales.ui.value = scalesStep(ScaleKind.ARPEGGIO, progress = progress) }
        compose.onNodeWithContentDescription("G major arpeggio").assertExists()
    }

    /** A picture is a button named by its word alone; its texts say nothing of their own. */
    private fun thePicturesNames(sideways: Boolean) {
        shown(sideways)
        val names = ScaleKind.entries.map { compose.onNodeWithTag(scales.tileTag(it)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription) }
        assertEquals(listOf("Scales", "Arpeggios", "Chromatic", "Sevenths").map(::listOf), names)
        ScaleKind.entries.forEach { kind ->
            val texts = compose.onAllNodes(hasAnyAncestor(hasTestTag(scales.tileTag(kind))) and hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
            assertTrue("$kind has a word", texts.isNotEmpty())
            texts.forEach { assertTrue("$kind: ${it.config.getOrNull(SemanticsProperties.Text)} is hidden", SemanticsProperties.HideFromAccessibility in it.config) }
        }
    }

    @Test
    fun a_picture_is_named_by_its_word_upright() = thePicturesNames(sideways = false)

    @Test
    fun a_picture_is_named_by_its_word_on_its_side() = thePicturesNames(sideways = true)

    /** Every sticker and chip takes a tap in 48 x 48 dp at least, and no chip's area meets a sticker's. */
    @Test
    fun every_tap_area_is_48_dp_and_no_chips_meets_a_stickers() {
        scales.show(scalesStep(ScaleKind.SCALE))
        fun check(case: String) {
            val stickers = ScaleItems.of(ScaleKind.SCALE).associate { it.storedName to tapArea(compose.onNodeWithTag(scales.stickerTag(it))) }
            val forms = chips.associateWith { tapArea(scales.word(it)) }
            // A phone's least tap target is 48 dp; the narrowest phones on their side have nine stickers in a line, whose areas meet halfway.
            (stickers + forms).forEach { (name, area) ->
                val wide = area.width / scales.density
                val tall = area.height / scales.density
                assertTrue("$case: $name takes taps in $wide x $tall dp", wide >= 47.5f && tall >= 47.5f)
            }
            assertTapAreasApart(case, forms, stickers)
        }
        for (each in scales.phones) {
            scales.on(each)
            check("$each")
        }
        listOf(411, 360).forEach { width ->
            compose.change { scales.stand(width, 602) }
            check("$width x 602")
        }
    }

    /** A tap 6 dp over or under a chip's word, where nothing is drawn, takes that chip; one between two stickers plays exactly one. */
    private fun tapsBesideTheDrawing(sideways: Boolean) {
        shown(sideways, scalesStep(ScaleKind.SCALE))
        scales.letSettle()
        fun tapAtDp(x: Dp, y: Dp) {
            compose.onRoot().performTouchInput { click(Offset(x.value * scales.density, y.value * scales.density)) }
            compose.waitForIdle()
        }
        val melodic = bounds(scales.word("melodic"))
        tapAtDp((melodic.left + melodic.right) / 2, melodic.bottom + 6.dp)
        assertEquals("6 dp under the last chip", Mode.MELODIC_MINOR, scales.ui.value.choice.form)
        val natural = bounds(scales.word("natural"))
        tapAtDp((natural.left + natural.right) / 2, natural.top - 6.dp)
        assertEquals("6 dp over the first", Mode.NATURAL_MINOR, scales.ui.value.choice.form)
        assertTrue("a chip's tap plays nothing", scales.itemsPlayed.isEmpty())
        val c = bounds(compose.onNodeWithTag(scales.stickerTag(KeyScale(ScaleKey.C_MAJOR))))
        val g = bounds(compose.onNodeWithTag(scales.stickerTag(gScale)))
        tapAtDp((c.right + g.left) / 2, (c.top + c.bottom) / 2)
        assertEquals("between C and G", 1, scales.itemsPlayed.size)
    }

    @Test
    fun a_tap_just_outside_a_chip_takes_it_and_one_between_two_stickers_plays_one_upright() = tapsBesideTheDrawing(sideways = false)

    @Test
    fun a_tap_just_outside_a_chip_takes_it_and_one_between_two_stickers_plays_one_on_its_side() = tapsBesideTheDrawing(sideways = true)

    /**
     * Where a page's parts stand, on every phone in every language: each label, plain words and no button, over its own line and starting with
     * it, the next label under it; the line in the middle of the card, inside its outline as [ScaleStickersGeometry.keys] counts it; the chips
     * ending where the stickers do.
     */
    @Test
    fun the_labels_stand_over_their_lines_and_the_chips_end_with_the_stickers() {
        scales.show(scalesStep(ScaleKind.SCALE))
        val phones: List<Pair<String, () -> Unit>> =
            scales.phones.map { each -> "$each" to { scales.sideways = true; scales.phone = each } } +
                listOf(360, 411).map { width -> "$width x 602" to { scales.stand(width, 602) } }
        inEveryLanguage({ locale -> compose.change { scales.language = locale } }) { locale, resources ->
            for ((phone, put) in phones) for (kind in ScaleKind.entries) {
                compose.change {
                    put()
                    scales.ui.value = scalesStep(kind)
                }
                val case = "$phone, ${locale.language}, $kind"
                // Up to 19 children of a line come to whole pixels, half a pixel each.
                val rounding = 10f / scales.density
                val card = bounds(scales.card(if (scales.sideways) "scales_stickers_card" else "notes_stage"))
                fun sticker(item: ScaleItem) = bounds(compose.onNodeWithTag(scales.stickerTag(item)))
                val groups = stickerGroups(kind).map { group ->
                    val label = scales.word(resources.getString(group.label))
                        .assert(SemanticsMatcher("a label, not a button") { SemanticsProperties.Role !in it.config && SemanticsActions.OnClick !in it.config })
                    bounds(label) to group.items.map(::sticker)
                }
                groups.forEach { (label, line) ->
                    assertTrue("$case: $label stands over its line", line.all { it.top >= label.bottom - 0.5.dp })
                    assertNear("$case: the label starts with its line", line.first().left, label.left, 1f)
                }
                groups.zipWithNext().forEach { (upper, lower) -> assertTrue("$case: the next label is under the line", upper.second.all { it.bottom <= lower.first.top }) }

                val columns = if (scales.sideways) 9 else 5
                val room = DpSize(card.right - card.left - OutlineWidth * 2, 424.dp)
                val keys = ScaleStickersGeometry.keys(kind, room, scales.sideways)
                val first = groups.first().second.first()
                assertNear("$case: a sticker's width", keys.width, first.right - first.left, 1f)
                val left = first.left
                assertNear("$case: the block's middle", (card.left + card.right) / 2, left + keys.line / 2, 1f)
                if (kind.hasForms) {
                    val right = groups.first().second.take(columns).last().right
                    // The chip's own box, not its word: each chip is a node with its word merged.
                    assertNear("$case: the chips end where the stickers do", right, bounds(scales.word(resources.getString(R.string.scale_form_melodic))).right, rounding)
                }
            }
        }
    }

    /** One size for every label of a page, in every language, at the text's size and at twice it, and never smaller at twice. */
    @Test
    fun a_pages_labels_are_one_size_at_any_text_size_in_every_language() {
        scales.show(scalesStep(ScaleKind.SCALE))
        fun height(word: String): Float = compose.layoutOf(word).let { with(it.layoutInput.density) { it.multiParagraph.height.toDp().value } }
        inEveryLanguage({ locale -> compose.change { scales.language = locale } }) { locale, resources ->
            for (upright in listOf(true, false)) for (kind in ScaleKind.entries) {
                val words = (stickerGroups(kind).map { it.label } + if (kind.hasForms) listOf(R.string.scale_row_forms) else emptyList()).map { resources.getString(it) }
                val sizes = listOf(1f, 2f).map { scale ->
                    compose.change {
                        if (upright) scales.stand(360, 602) else { scales.sideways = true; scales.phone = Phone(640, 360) }
                        scales.textScale = scale
                        scales.ui.value = scalesStep(kind)
                    }
                    words.map(::height).also { heights ->
                        assertTrue("$kind, ${locale.language}, upright $upright, text $scale: $words are $heights dp a line", heights.max() - heights.min() <= 0.2f)
                    }.first()
                }
                assertTrue("$kind, ${locale.language}: ${sizes[0]} then ${sizes[1]} at twice the text", sizes[1] >= sizes[0] - 0.2f)
            }
        }
    }

    /** On its side the pictures stand straight on the page in one row under their title, all of one size, the ⬅️ alone in the column. */
    @Test
    fun the_pictures_stand_in_one_row_on_its_side() {
        scales.show(scalesStep())
        for (each in scales.phones) {
            scales.on(each)
            val title = bounds(scales.word(scales.picturesTitle).assertIsDisplayed())
            val tiles = ScaleKind.entries.map { bounds(compose.onNodeWithTag(scales.tileTag(it)).assertIsDisplayed()) }
            tiles.forEach { tile ->
                assertNear("$each: a tile's top", tiles.first().top, tile.top)
                assertNear("$each: a tile's width", ScalesSidewaysGeometry.tileWidth(each.cardWidth).dp, tile.right - tile.left, 1f)
                assertTrue("$each: $tile stands under the title $title", tile.top >= title.bottom)
            }
            tiles.zipWithNext().forEach { (left, right) -> assertNear("$each: the gap", ScalesSidewaysGeometry.PICTURES_GAP.dp, right.left - left.right, 1f) }
            assertTrue("$each: the ⬅️ is right of the tiles", bounds(scales.backKey("Back to the games")).left >= tiles.last().right)
        }
    }

    /** Every word whole and every part inside its room, nothing scrolling, on every phone at [scale] times the text in every language. */
    private fun assertEveryStepFits(scale: Float) {
        scales.textScale = scale
        scales.show(scalesStep())
        val phones: List<Pair<String, () -> Unit>> =
            scales.phones.map { each -> "$each" to { scales.sideways = true; scales.phone = each } } +
                listOf(360, 411).map { width -> "$width x 602" to { scales.stand(width, 602) } }
        inEveryLanguage({ locale -> compose.change { scales.language = locale } }) { locale, resources ->
            fun text(id: Int) = resources.getString(id)
            fun kindWord(kind: ScaleKind) = emojiAndWords(text(scaleKindRes(kind))).second
            for ((phone, put) in phones) for (kind in listOf<ScaleKind?>(null) + ScaleKind.entries) {
                compose.change {
                    put()
                    scales.ui.value = scalesStep(kind, progress = scales.allLearned)
                }
                val case = "$phone, ${locale.language}, text $scale, ${kind ?: "the pictures"}"
                compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().forEach { node ->
                    val room = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.maxValue?.invoke() ?: 0f
                    assertEquals("$case: something scrolls", 0f, room, 0f)
                }
                fun assertWithin(what: String, box: DpRect, room: DpRect, hang: Dp = 0.dp) = assertTrue(
                    "$case: $what $box (and $hang under it) is not inside $room",
                    box.left >= room.left - 0.5.dp && box.right <= room.right + 0.5.dp && box.top >= room.top - 0.5.dp && box.bottom + hang <= room.bottom + 0.5.dp,
                )
                fun inside(box: DpRect) = DpRect(box.left + OutlineWidth, box.top + OutlineWidth, box.right - OutlineWidth, box.bottom - OutlineWidth)
                val window = DpRect(0.dp, 0.dp, scales.phone.contentWidth.dp, scales.phone.height.dp)
                if (kind == null) {
                    val title = emojiAndWords(text(R.string.scales_pick_title)).second
                    assertWhole("$case: \"$title\"", compose.onNodeWithText(title, useUnmergedTree = true).assertIsDisplayed(), textScale = scale)
                    ScaleKind.entries.forEach { tileKind ->
                        val tile = bounds(compose.onNodeWithTag(scales.tileTag(tileKind)))
                        assertWithin("the tile $tileKind", tile, window, hang = 5.dp)
                        val word = compose.onNode(hasAnyAncestor(hasTestTag(scales.tileTag(tileKind))) and hasText(kindWord(tileKind), substring = true), useUnmergedTree = true)
                        assertWhole("$case: \"${kindWord(tileKind)}\"", word, textScale = scale)
                        assertWithin("\"${kindWord(tileKind)}\"", bounds(word), inside(tile))
                        assertWithin("$tileKind's staff", scales.boundsInHostDp("scale_tile_picture_${tileKind.name}"), inside(tile))
                    }
                } else {
                    val card = inside(bounds(scales.card(if (scales.sideways) "scales_stickers_card" else "notes_stage")))
                    assertWhole("$case: the title", compose.onNodeWithText(kindWord(kind), useUnmergedTree = true).assertIsDisplayed(), textScale = scale)
                    val words = stickerGroups(kind).map { it.label } +
                        if (kind.hasForms) listOf(R.string.scale_row_forms, R.string.scale_form_natural, R.string.scale_form_harmonic, R.string.scale_form_melodic) else emptyList()
                    words.map(::text).forEach { word ->
                        val node = compose.onNodeWithText(word, useUnmergedTree = true).assertIsDisplayed()
                        assertWhole("$case: \"$word\"", node, textScale = scale)
                        assertWithin("\"$word\"", bounds(node), card)
                    }
                    ScaleItems.of(kind).forEach { assertWithin("$it", bounds(compose.onNodeWithTag(scales.stickerTag(it))), card, hang = NoteKeyDepth) }
                    val stars = compose.onAllNodesWithTag("key_star", useUnmergedTree = true)
                    assertEquals("$case: a star each", ScaleItems.of(kind).size, stars.fetchSemanticsNodes().size)
                    stars.fetchSemanticsNodes().indices.forEach { assertWithin("a star", stars[it].getUnclippedBoundsInRoot(), card) }
                }
            }
        }
    }

    @Test
    fun every_step_fits_in_every_language() = assertEveryStepFits(1f)

    @Test
    fun every_step_fits_in_every_language_at_twice_the_text() = assertEveryStepFits(2f)
}
