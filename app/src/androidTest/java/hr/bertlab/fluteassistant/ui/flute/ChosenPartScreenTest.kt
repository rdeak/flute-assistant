// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.then
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.engrave.PianoPage
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.LocalTabZoom
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.StageCorner
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabletSize
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertSameBounds
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.isInside
import hr.bertlab.fluteassistant.ui.common.isNear
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.DarkFluteColors
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The chosen part on the first screen (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`): its band under the
 * steps it holds, the page standing at its first step, its ✕, and the words that say how to choose one. A tune of eight
 * quarter notes, each its own name, with the part E4 to G4 (steps 2 to 4, over the bar line), alone and with a piano of a whole
 * note a bar; upright (FluteFirstScreenTest's A55 tab), on its side (915 x 411) and on a ten-inch tablet, by day and at night.
 */
@RunWith(AndroidJUnit4::class)
class ChosenPartScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<FluteUiState>
    private var layout by mutableStateOf(Layout.UPRIGHT)
    private var night by mutableStateOf(false)
    private var locale by mutableStateOf(Locale.ENGLISH)
    private var textScale by mutableFloatStateOf(1f)
    private var clears = 0
    private var writes = 0

    /** What the page asked for, in order: each part writing opened with, each move of a part, each settling, each reader's choice. */
    private val opened = mutableListOf<Part>()
    private val moves = mutableListOf<Pair<Int, Int>>()
    private val settles = mutableListOf<PartHow>()
    private val froms = mutableListOf<Int>()
    private val tos = mutableListOf<Int>()

    /** Where the tab is laid out: its size in dp, whether the phone is on its side, and a tablet's zoom ([TabletSize]). */
    private enum class Layout(val size: DpSize, val sideways: Boolean, val zoom: Float) {
        UPRIGHT(DpSize(412.dp, 651.dp), sideways = false, zoom = 1f),
        SIDEWAYS(DpSize((915 - SidewaysGeometry.railWidth(411f)).dp, 411.dp), sideways = true, zoom = 1f),
        TABLET(
            DpSize(TabletSize.TEN_UPRIGHT.logicalWidth.dp, TabletSize.TEN_UPRIGHT.logicalHeight.dp),
            sideways = false,
            zoom = TabletSize.TEN_UPRIGHT.zoom,
        ),

        /** The narrow phones FluteSidewaysTest holds, on their side, and a 360 dp phone upright (a 360 x 800 phone's tab). */
        SIDEWAYS_800(DpSize((800 - SidewaysGeometry.railWidth(360f)).dp, 360.dp), sideways = true, zoom = 1f),
        SIDEWAYS_640(DpSize((640 - SidewaysGeometry.railWidth(360f)).dp, 360.dp), sideways = true, zoom = 1f),
        UPRIGHT_360(DpSize(360.dp, 560.dp), sideways = false, zoom = 1f),
    }

    /** One host for every layout, so a turn moves the screen and never makes it anew, as `MainScreen` does. */
    private fun show(initial: FluteUiState) {
        state = mutableStateOf(initial)
        compose.setContent {
            LocaleProvider(locale) {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(layout.size) then DeviceConfigurationOverride.FontScale(textScale)) {
                    CompositionLocalProvider(LocalSideways provides layout.sideways, LocalTabZoom provides layout.zoom) {
                        // Inside LocaleProvider, whose own theme is the day's.
                        FluteAssistantTheme(darkTheme = night) {
                            FluteContent(
                                state = state.value.ticked().pianoOpened(),
                                metronome = MetronomeUiState(config = MetronomeConfig(bpm = 100)),
                                actions = FluteActions(
                                    onWriteOpen = {
                                        writes++
                                        opened += it
                                    },
                                    onPartClear = {
                                        clears++
                                        state.value = state.value.copy(chosenPart = null)
                                    },
                                    // The part goes into the state as the view model puts it there (`putPart`), so the band,
                                    // the handles and the page's place follow.
                                    onPartMove = { from, to ->
                                        moves += from to to
                                        choose(from, to)
                                    },
                                    onPartSettled = { settles += it },
                                    onPartFrom = {
                                        froms += it
                                        choose(it, state.value.chosenPart?.last ?: it)
                                    },
                                    onPartTo = {
                                        tos += it
                                        choose(state.value.chosenPart?.first ?: it, it)
                                    },
                                ),
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    /** The part the steps [from] and [to] choose, put in the state; none put for a line with no note, as the view model does. */
    private fun choose(from: Int, to: Int) {
        ChosenPart.of(state.value.score.line.items, from, to)?.let { state.value = state.value.copy(chosenPart = it) }
    }

    private fun set(change: FluteUiState.() -> FluteUiState) {
        compose.runOnIdle { state.value = state.value.change() }
        compose.waitForIdle()
    }

    private fun on(each: Layout) {
        compose.runOnIdle { layout = each }
        compose.waitForIdle()
    }

    private fun inLanguage(each: Locale) {
        compose.runOnIdle { locale = each }
        compose.waitForIdle()
    }

    /** The words of [each]'s own resources: what the screen shows when the phone speaks it. */
    private fun resources(each: Locale): Resources {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        return base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocales(LocaleList(each)) }).resources
    }

    /** The first screen's words in [each]: English's and Croatian's as the user okayed them, the other four's from their own resources. */
    private fun hintIn(each: Locale): String = when (each.language) {
        "en" -> HINT
        "hr" -> HINT_HR
        else -> resources(each).getString(R.string.flute_part_hint)
    }

    private fun atNight(dark: Boolean) {
        compose.runOnIdle { night = dark }
        compose.waitForIdle()
    }

    private fun node(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)

    /** The step box of the quarter note [name] on the flute's row (a step in the part says so after its name and length). */
    private fun step(name: String): DpRect = bounds(compose.onNodeWithContentDescription("$name, 1 beat", substring = true))

    private fun band(): DpRect = bounds(node(PART_BAND_TAG))

    private fun flute(): DpRect = bounds(node(FIRST_FLUTE_TAG))

    /** The page's inside: its node less its own padding. */
    private fun pageInside(): DpRect = bounds(node(FLUTE_PAGE_TAG)).let {
        DpRect(it.left + StagePadding, it.top + StagePadding, it.right - StagePadding, it.bottom - StagePadding)
    }

    /** The scale the flute's part is drawn at, read off its height. */
    private fun scale(namesRow: Boolean, marksRow: Boolean): Float {
        val tune = state.value.tune
        val drawn = flute().let { it.bottom - it.top }
        return drawn.value / tuneStaffHeight(1f, StaffGeometry.roomOver(tune), MarkGeometry.under(tune), namesRow, marksRow).value
    }

    /** The flute's names row on the first screen: the part's whole width, the pills' height under the staff. */
    private fun namesBox(marksRow: Boolean): DpRect {
        val tune = state.value.tune
        val s = scale(namesRow = true, marksRow = marksRow)
        val part = flute()
        val top = part.top + ((StaffGeometry.NAMES_TOP + StaffGeometry.roomOver(tune) + MarkGeometry.under(tune)) * s).dp
        return DpRect(part.left, top, part.right, top + (StaffGeometry.PILL_HEIGHT * s).dp)
    }

    /**
     * On its side with a piano, the knob's row between the knob (and its badge) and the tune's tab: found from the knob's and the
     * tab's nodes in English, and in another language from the row's own sizes (their words are the English ones here).
     */
    private fun knobRow(): DpRect {
        val screen = bounds(node(FIRST_SCREEN_TAG))
        if (locale != Locale.ENGLISH) {
            val left = screen.left + (StaffGeometry.CORNER_BUTTON + StaffGeometry.KNOB_BADGE_OVERHANG).dp
            return DpRect(left, screen.top, screen.right - StageCorner - TuneTabWidth * 2, screen.top + PageGeometry.ROW.dp)
        }
        val knob = bounds(compose.onNodeWithContentDescription("Speed:", substring = true))
        val tab = bounds(compose.onNodeWithContentDescription(", tap to choose another", substring = true))
        return DpRect(knob.right + StaffGeometry.KNOB_BADGE_OVERHANG.dp, screen.top, tab.left, screen.top + PageGeometry.ROW.dp)
    }

    private fun middle(a: Dp, b: Dp): Dp = (a + b) / 2

    /** The band stands on E4 to G4, from the flute's top. */
    private fun assertBandOnPart(case: String) {
        val band = band()
        assertNear("$case: the band starts at E4's left", step("E4").left, band.left, 1f)
        assertNear("$case: the band ends at G4's right", step("G4").right, band.right, 1f)
        assertNear("$case: the band starts at the flute's top", flute().top, band.top, 1f)
    }

    /** The ✕ has its middle on the band's top right corner, 48 dp to the touch. */
    private fun assertClearAtTopRight(case: String) {
        val band = band()
        val close = bounds(node(PART_CLEAR_TAG))
        assertNear("$case: the ✕'s middle is the band's right end", band.right, middle(close.left, close.right), 1f)
        assertNear("$case: the ✕'s middle is on the band's top", band.top, middle(close.top, close.bottom), 1f)
        assertNear("$case: the ✕ is a finger wide", PartGeometry.TOUCH.dp, close.right - close.left, 1f)
    }

    /** The page's top row upright with the flute alone (since 2026-12-17, [PageGeometry.WORDS_ROW]): the page's inside, the row tall. */
    private fun topRow(): DpRect = pageInside().let { DpRect(it.left, it.top, it.right, it.top + PageGeometry.WORDS_ROW.dp) }

    /** Where the words stand in [layoutNow]: the knob's row on its side, else the page's top row. */
    private fun wordsBox(layoutNow: Layout): DpRect = if (layoutNow.sideways) knobRow() else topRow()

    /**
     * The words stand whole, centred, where [layoutNow] puts them for [tune] (since 2026-12-17): the knob's row on its side, the
     * page's top row upright with the flute alone, and none beside this class's open piano upright (the user's pick B).
     */
    private fun assertWordsWhere(case: String, tune: Score, layoutNow: Layout) {
        if (!layoutNow.sideways && tune.piano.notes.isNotEmpty()) return assertNoWords("$case: beside the open piano upright")
        val words = node(PART_WORDS_TAG)
        words.assert(SemanticsMatcher.expectValue(SemanticsProperties.Text, listOf(AnnotatedString(hintIn(locale)))))
        assertWhole(case, words)
        val box = wordsBox(layoutNow)
        val seen = bounds(words)
        assertTrue("$case: the words $seen stand in $box", seen.isInside(box))
        assertNear("$case: the words are centred across", middle(box.left, box.right), middle(seen.left, seen.right), 1f)
        assertNear("$case: the words are centred down", middle(box.top, box.bottom), middle(seen.top, seen.bottom), 1f)
    }

    /** Play of [tune] at step [at], the part chosen, as the view model runs it. */
    private fun playing(tune: Score, at: Int, pianoStep: Int? = null) = FluteUiState(
        score = tune,
        playing = Playing(at),
        playScore = Performance.scoreToPlay(tune).takeIf { it != tune },
        pianoStep = pianoStep,
        chosenPart = part,
    )

    @Test
    fun the_band_stands_from_the_parts_first_steps_left_to_its_last_steps_right() {
        show(FluteUiState(score = eight, chosenPart = part))
        for (tune in listOf(eight, duet)) {
            set { copy(score = tune) }
            for (each in Layout.entries) {
                on(each)
                val seen = mutableListOf<DpRect>()
                for (dark in listOf(false, true)) {
                    atNight(dark)
                    val case = "$each, ${if (tune === duet) "with a piano" else "flute alone"}, ${if (dark) "night" else "day"}"
                    assertBandOnPart(case)
                    val band = band()
                    if (tune === eight) {
                        // The flute alone: down to its names, which it includes, but never lower than a handle over the strip
                        // (the review of 2026-12-16), and no further than its part.
                        val strip = bounds(node(PIANO_STRIP_TAG))
                        val foot = minOf(namesBox(marksRow = true).bottom, strip.top - PartGeometry.HANDLE.dp)
                        assertTrue("$case: the band reaches under the names, or a handle over the strip", band.bottom >= foot - 1.dp)
                        assertTrue("$case: the band stays in the flute's part", band.bottom <= flute().bottom + 1.dp)
                    }
                    seen += band
                }
                assertSameBounds("$each: a colour change moves nothing", seen[0], seen[1])
            }
        }
    }

    @Test
    fun with_a_piano_the_band_runs_from_the_flutes_top_to_a_handles_height_over_the_cards_outline() {
        // To a handle's height over the card's outline (the user's second ruling of 2026-12-16; the half's foot before), and
        // PartGeometry.SLACK more since the stage 1 gate: the page's inside ends StagePadding over the card's edge, whose outline
        // covers the last OutlineWidth of it, so the handles hanging under the band stand whole wherever a device's pixels put
        // them. The page alone sets it: in Play the band stands where it stood.
        show(FluteUiState(score = duet, chosenPart = part))
        for (each in listOf(Layout.UPRIGHT, Layout.SIDEWAYS, Layout.TABLET)) {
            set { FluteUiState(score = duet, chosenPart = part) }
            on(each)
            val band = band()
            val foot = pageInside().bottom - (PartGeometry.HANDLE.dp + PartGeometry.SLACK.dp - (StagePadding - OutlineWidth))
            val divider = bounds(node(PAGE_DIVIDER_TAG))
            assertNear("$each: from the flute's top", flute().top, band.top, 1f)
            assertNear("$each: to a handle's height over the card's outline", foot, band.bottom, 0.5f)
            assertTrue("$each: through the divider", band.top < divider.top && band.bottom > divider.bottom)
            assertTrue("$each: the divider runs under the band", divider.left < band.left && divider.right > band.right)
            set { playing(duet, at = 3) }
            assertNear("$each: in Play the band's foot stands where it stood", band.bottom, band().bottom, 0.5f)
            assertNear("$each: and its top", band.top, band().top, 0.5f)
        }
    }

    @Test
    fun with_a_piano_the_bands_foot_stands_under_the_lower_staffs_bottom_line() {
        // The band's foot comes from the card and the handle, not the piano (the user's second ruling of 2026-12-16), so on
        // every page with the piano it is held under the piano's lines: the lower staff's bottom line, worked out here from the
        // lines as the spacing puts them (which reads the piano's pitches; each moment at its own ticks, so rule 1 leaves no
        // chord out), at rest and in Play. The piano of [duet], one far over the staves (its lines at their closest), one far
        // under them and one both. Each margin, in the host's dp, is printed for the report.
        val margins = mutableListOf<String>()
        show(FluteUiState(score = duet, chosenPart = part))
        val pianos = listOf("in the bass staff" to duet, "high" to highDuet, "low" to lowDuet, "high and low" to wideDuet)
        for (each in listOf(Layout.UPRIGHT, Layout.UPRIGHT_360, Layout.SIDEWAYS, Layout.SIDEWAYS_800, Layout.SIDEWAYS_640, Layout.TABLET)) {
            on(each)
            for ((name, tune) in pianos) {
                for (inPlay in listOf(false, true)) {
                    set { if (inPlay) playing(tune, at = 3) else FluteUiState(score = tune, chosenPart = part) }
                    val case = "$each, $name, ${if (inPlay) "in Play" else "at rest"}"
                    val piano = bounds(node(PIANO_STAFF_TAG))
                    val lines = PianoGeometry.fit(PianoPage.of(tune, { it.ticks.toFloat() }), (piano.bottom - piano.top).value)
                    val lowerLine = piano.top + (lines.lower + 4 * lines.gap).dp
                    val margin = band().bottom - lowerLine
                    margins += "$case: ${"%.2f".format(margin.value)} dp (gap ${"%.2f".format(lines.gap)})"
                    assertTrue("$case: the band's foot under the lower staff's bottom line by $margin", margin > 0.dp)
                }
            }
        }
        println("BAND_FOOT_MARGINS ${margins.joinToString("; ")}")
    }

    @Test
    fun the_notes_and_the_lit_rectangle_are_drawn_over_the_band() {
        needsDevice()
        show(FluteUiState(score = eight, chosenPart = part))
        // At rest: the band's own fill shows (an empty capture fails here), and the staff's lines and heads stand on it in ink.
        for (dark in listOf(false, true)) {
            atNight(dark)
            val colors = if (dark) DarkFluteColors else LightFluteColors
            val inside = band().inset(PartGeometry.EDGE.dp + 1.dp)
            val fill = count(inside) { it.isNear(colors.partBand) }
            val ink = count(inside) { it.isNear(colors.text, 0.06f) }
            assertTrue("${if (dark) "night" else "day"}: the band's fill shows ($fill px)", fill > 1_000)
            assertTrue("${if (dark) "night" else "day"}: the staff's ink stands on the band ($ink px)", ink > 1_000)
            // The ✕'s fill is the card's, white by day and the navy card at night: looked at under its middle, between the
            // arms' ends and the ring, where the band would show through.
            val close = bounds(node(PART_CLEAR_TAG))
            val across = middle(close.left, close.right)
            val down = middle(close.top, close.bottom)
            val inner = DpRect(across - 3.dp, down + 7.dp, across + 3.dp, down + 10.dp)
            val card = count(inner) { it.isNear(colors.card) }
            val through = count(inner) { it.isNear(colors.partBand) }
            assertTrue("${if (dark) "night" else "day"}: the ✕ is filled with the card's colour ($card px)", card > 60)
            assertEquals("${if (dark) "night" else "day"}: no band shows inside the ✕", 0, through)
        }
        atNight(false)
        // Play lights F4, inside the part: its lit rectangle stands over the band.
        set { playing(eight, at = 3) }
        val f4 = step("F4").let { DpRect(it.left + 2.dp, band().top, it.right - 2.dp, band().bottom) }
        val lit = count(f4) { it.isNear(LightFluteColors.litBand) }
        assertTrue("Play: the lit rectangle stands over the band ($lit px)", lit > 500)
        // Play with a piano at the part's first step: the piano's step began on the bar's first beat, before the part, and is
        // still sounding, so it is lit whole, over the band and left of it, where the steps before the part stand.
        set { playing(duet, at = 2, pianoStep = 0) }
        val band = band()
        val piano = bounds(node(PIANO_STAFF_TAG))
        val over = count(DpRect(band.left + 4.dp, piano.top, band.right - 4.dp, piano.bottom)) { it.isNear(LightFluteColors.litBand) }
        val before = count(DpRect(band.left - 12.dp, piano.top, band.left - 1.dp, piano.bottom)) { it.isNear(LightFluteColors.litBand) }
        assertTrue("Play: the piano's lit step stands over the band ($over px)", over > 200)
        assertTrue("Play: the piano's lit step reaches left of the band ($before px)", before > 50)
        // A band cut at the row's left draws no edge where the row cuts it; its own right end keeps its edge.
        set { FluteUiState(score = longer, chosenPart = part) }
        val clip = rowClip()
        dragLeftUntil("a cut band") { step("G4").right - clip - 20.dp }
        val cut = band()
        val image = node(PART_BAND_TAG).captureToImage().toPixelMap()
        val perDp = image.width / (cut.right - cut.left).value
        val edge = (PartGeometry.EDGE * perDp).toInt()
        // Only the rows under the ✕, whose ring stands on the band's top right: what is counted is the band's own.
        val underClose = ((PartGeometry.CLOSE / 2 + PartGeometry.CLOSE_RING) * perDp).toInt()
        fun caretIn(xs: IntRange) = xs.sumOf { x -> (underClose until image.height).count { y -> image[x, y].isNear(LightFluteColors.caret) } }
        val leftEdge = caretIn(0 until edge)
        val rightEdge = caretIn(image.width - edge until image.width)
        assertTrue("a cut band: its own right end has its edge ($rightEdge px)", rightEdge > 1_000)
        assertEquals("a cut band: no edge where the row cuts it", 0, leftEdge)
    }

    /**
     * A step that widened for its name (Spanish "Sol♯³" on the narrowest phone on its side, 2026-12-17) carries the band and the
     * running animal as any step does: the band from its left to its right, and in Play the animal over its head, as far into the
     * step as in English and the name's room further (the final review, 2026-12-18: both read the widened row, untested until then).
     */
    @Test
    fun on_a_widened_step_the_band_and_the_animal_stand_on_it() {
        val tune = score(listOf(60, 62, 64, 65, 68, 69, 71, 72).map { note(it, HoldLength.QUARTER) })
        val spanish = Locale.forLanguageTag("es")
        fun sol(each: Locale) = bounds(compose.onNodeWithContentDescription(noteLabel(resources(each), 68) + ", ", substring = true))
        show(FluteUiState(score = tune, chosenPart = ChosenPart(4, 4)))
        on(Layout.SIDEWAYS_640)
        val g = sol(Locale.ENGLISH)
        inLanguage(spanish)
        val widened = sol(spanish)
        assertTrue("Sol's step (${widened.right - widened.left}) is wider than G's (${g.right - g.left})", widened.right - widened.left > g.right - g.left + 1.dp)
        assertNear("the band starts at Sol's left", widened.left, band().left, 1f)
        assertNear("the band ends at Sol's right", widened.right, band().right, 1f)
        val into = mutableMapOf<Locale, Dp>()
        val room = mutableMapOf<Locale, Dp>()
        for (each in listOf(Locale.ENGLISH, spanish)) {
            inLanguage(each)
            set { copy(playing = Playing(4)) }
            compose.mainClock.advanceTimeBy(1_000)
            compose.waitForIdle()
            val step = sol(each)
            into[each] = animalMiddle() - step.left
            room[each] = step.right - step.left
            set { copy(playing = null) }
        }
        assertNear(
            "the animal stands the name's room further into Sol's step than into G's",
            into.getValue(Locale.ENGLISH) + (room.getValue(spanish) - room.getValue(Locale.ENGLISH)),
            into.getValue(spanish),
            1f,
        )
    }

    @Test
    fun the_band_moves_with_the_row_while_play_slides_it() {
        show(playing(long, at = 3).copy(chosenPart = ChosenPart(2, 6)))
        compose.mainClock.autoAdvance = false
        val before = step("B4").right
        // The next click: the staff slides a beat on with the animal's hop (about 50 to 250 ms after the click on the JVM's
        // clock); looked at in the middle of it.
        compose.runOnIdle { state.value = state.value.copy(playing = Playing(4)) }
        // In steps, each settled, so the hop's coroutine runs as the frames go (one long step starts it only at its end).
        repeat(3) {
            compose.mainClock.advanceTimeBy(50)
            compose.waitForIdle()
        }
        val mid = step("B4").right
        assertNear("mid-slide: the band ends at B4's right", mid, band().right, 1f)
        compose.mainClock.advanceTimeBy(1_000)
        val after = step("B4").right
        assertNear("after the slide: the band ends at B4's right", after, band().right, 1f)
        // It was looked at in the slide: B4 had moved, and moved on after.
        assertTrue("B4 moved by the middle ($before, $mid)", before - mid > 2.dp)
        assertTrue("B4 moved on after it ($mid, $after)", mid - after > 2.dp)
    }

    @Test
    fun the_clear_key_stands_at_the_bands_top_right_and_says_what_it_does() {
        show(FluteUiState(score = eight, chosenPart = part))
        assertClearAtTopRight("at rest")
        node(PART_CLEAR_TAG)
            .assert(hasContentDescription("Clear the chosen part"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        // A band that runs past the page: the ✕ stays in view, a half ✕ in from the row's right edge.
        set { copy(score = long, chosenPart = ChosenPart(2, 13)) }
        val close = bounds(node(PART_CLEAR_TAG))
        assertNear("past the page: the ✕ stands at the row's edge", flute().right - (PartGeometry.CLOSE / 2).dp, middle(close.left, close.right), 1f)
        // While the tune plays there is no ✕, and the band stays.
        set { playing(eight, at = 3) }
        node(PART_CLEAR_TAG).assertDoesNotExist()
        node(PART_BAND_TAG).assertExists()
        // At rest again, a tap on it clears the part and opens no writing.
        set { FluteUiState(score = eight, chosenPart = part) }
        node(PART_CLEAR_TAG).performClick()
        compose.waitForIdle()
        assertEquals("cleared", 1, clears)
        assertEquals("no writing opened", 0, writes)
        node(PART_BAND_TAG).assertDoesNotExist()
        node(PART_CLEAR_TAG).assertDoesNotExist()
    }

    @Test
    fun the_page_stands_at_the_parts_first_step() {
        show(FluteUiState(score = long, chosenPart = part))
        // At the row's clip, whole, the step before it wholly behind it (the stage 1 gate, 2026-12-16; at the notes' start until then).
        val clip = flute().left + (StaffGeometry.notesClip(long.key) * scale(namesRow = true, marksRow = true)).dp
        assertNear("the part's first step at the row's clip", clip, step("E4").left, 1f)
    }

    /**
     * The words stand whole at the page's top upright with the flute alone, in the knob's row on its side, and not beside an open
     * piano upright (since 2026-12-17; in the names room from 2026-12-15).
     */
    @Test
    fun the_words_stand_whole_at_the_pages_top_or_in_the_knobs_row_when_the_tune_has_notes_and_no_part() {
        show(FluteUiState(score = eight))
        assertWordsWhere("upright, flute alone", eight, Layout.UPRIGHT)
        set { copy(score = duet) }
        assertWordsWhere("upright, with a piano", duet, Layout.UPRIGHT)
        on(Layout.SIDEWAYS)
        set { copy(score = eight) }
        assertWordsWhere("on its side, flute alone", eight, Layout.SIDEWAYS)
        on(Layout.TABLET)
        assertWordsWhere("a tablet, flute alone", eight, Layout.TABLET)
        // A 360 dp phone upright, the narrow phones on their side, and every language, whose words are other words.
        for (language in APP_LOCALES) {
            inLanguage(language)
            for (each in listOf(Layout.UPRIGHT, Layout.UPRIGHT_360, Layout.SIDEWAYS, Layout.SIDEWAYS_800, Layout.SIDEWAYS_640)) {
                on(each)
                for (tune in listOf(eight, duet)) {
                    set { copy(score = tune) }
                    val case = "$each, ${language.language}, ${if (tune === duet) "with a piano" else "flute alone"}"
                    // A 640 x 360 phone's knob's row is too narrow for the words in any language: they are not shown.
                    if (each == Layout.SIDEWAYS_640) assertNoWords(case) else assertWordsWhere(case, tune, each)
                }
            }
        }
    }

    @Test
    fun the_words_are_whole_where_their_row_is_tightest() {
        // The gate's review (M3), when the words stood in the names room, a name pill tall at the staff's scale (about 22 dp on
        // the narrow phones on their side with a tune reaching c⁴). Since 2026-12-17 they stand in a row whatever the tune: the
        // page's top row upright (28 dp), the knob's row on its side (67 dp). Wherever they stand they are whole, across and
        // down, inside their row, at twice the text too; the height rule ([PartGeometry.wordsFit]) must not leave out words that
        // fit. A 640 x 360 phone's knob's row is too narrow for them: `on_its_side_the_words_stand_between_the_knob_...`.
        val wrong = mutableListOf<String>()
        val seen = mutableListOf<String>()
        show(FluteUiState(score = toC4))
        val cases = listOf(
            Triple(Layout.SIDEWAYS_800, toC4, 1f),
            Triple(Layout.SIDEWAYS_800, toC4Marked, 2f),
            Triple(Layout.SIDEWAYS_800, toC4, 2f),
            Triple(Layout.UPRIGHT, eight, 2f),
            Triple(Layout.UPRIGHT_360, toC4Marked, 1f),
            Triple(Layout.UPRIGHT_360, toC4Marked, 2f),
        )
        for ((each, tune, text) in cases) {
            textScale = text
            on(each)
            set { copy(score = tune) }
            val case = "$each, ${when (tune) { toC4 -> "to c⁴"; toC4Marked -> "to c⁴ with marks under"; else -> "eight" }}, text x$text"
            val box = wordsBox(each)
            val boxTall = box.bottom - box.top
            val rooms = "room over ${StaffGeometry.roomOver(state.value.tune)}, under ${MarkGeometry.under(state.value.tune)}"
            if (compose.onAllNodesWithTag(PART_WORDS_TAG, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) {
                seen += "$case: absent, box ${"%.1f".format(Locale.ROOT, boxTall.value)} dp tall ($rooms)"
                wrong += seen.last()
                continue
            }
            val node = node(PART_WORDS_TAG).fetchSemanticsNode()
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.single()
            val perDp = node.layoutInfo.density.density
            val lineTall = layout.multiParagraph.height / perDp
            val shownTall = layout.size.height / perDp
            val spare = (boxTall.value - lineTall) * perDp
            val words = bounds(node(PART_WORDS_TAG))
            seen += "$case: present, box ${"%.1f".format(Locale.ROOT, boxTall.value)} dp tall, the line ${"%.1f".format(Locale.ROOT, lineTall)} dp " +
                "in ${"%.1f".format(Locale.ROOT, shownTall)} dp, ${"%.2f".format(Locale.ROOT, spare)} px of the box to spare at ${"%.3f".format(Locale.ROOT, perDp)} px a dp ($rooms)"
            // In pixels, one of rounding, as `assertWhole` allows: a box is whole pixels and its text is not.
            val cut = layout.multiParagraph.height > layout.size.height + 1f || layout.multiParagraph.maxIntrinsicWidth > layout.size.width + 1f ||
                layout.multiParagraph.didExceedMaxLines || !words.isInside(box)
            if (cut) wrong += seen.last()
        }
        textScale = 1f
        println("WORDS_BOXES ${seen.joinToString("; ")}")
        assertEquals("words cut: (all seen: $seen)", emptyList<String>(), wrong)
    }

    @Test
    fun in_a_box_too_short_for_their_line_at_the_floor_the_words_leave_no_node() {
        // No layout builds a box that short (the shortest, 19.2 dp, holds the 19.1 dp line at the floor), so the words stand in
        // one of the test's own: 10 dp leaves no node and nothing of them, 48 dp shows them whole.
        var tall by mutableStateOf(10.dp)
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                FluteAssistantTheme(darkTheme = false) {
                    Box(Modifier.size(600.dp, tall)) { PartWords(R.string.flute_part_hint, Modifier.fillMaxSize()) }
                }
            }
        }
        compose.waitForIdle()
        assertNoWords("a box 10 dp tall")
        tall = 48.dp
        compose.waitForIdle()
        assertWhole("a box 48 dp tall", node(PART_WORDS_TAG))
    }

    @Test
    fun the_words_go_with_a_part_in_play_on_an_empty_slot_and_with_only_a_piano() {
        show(FluteUiState(score = eight, chosenPart = part))
        assertNoWords("a part chosen")
        set { FluteUiState(score = eight, playing = Playing(3)) }
        assertNoWords("Play")
        set { FluteUiState(score = Score()) }
        assertNoWords("an empty slot")
        compose.onNodeWithText("Tap the lines", substring = true).assertExists()
        set { FluteUiState(score = Score(piano = duet.piano)) }
        assertNoWords("only a piano")
        on(Layout.SIDEWAYS)
        assertNoWords("only a piano, on its side")
    }

    /** On its side the words stand in the knob's row, the flute alone and with a piano alike (since 2026-12-17, the plan's Q1). */
    @Test
    fun on_its_side_the_words_stand_between_the_knob_and_the_tab_and_not_under_a_refused_files_words() {
        show(FluteUiState(score = eight, chosenPart = part))
        for (tune in listOf(eight, duet)) {
            val name = if (tune === duet) "with a piano" else "flute alone"
            on(Layout.SIDEWAYS)
            inLanguage(Locale.ENGLISH)
            set { FluteUiState(score = tune, chosenPart = part) }
            val knob = bounds(compose.onNodeWithContentDescription("Speed:", substring = true))
            val tab = bounds(compose.onNodeWithContentDescription(", tap to choose another", substring = true))
            set { copy(chosenPart = null) }
            assertWordsWhere("on its side, $name", tune, Layout.SIDEWAYS)
            // Nothing else in the row moves for them.
            assertSameBounds("$name: the knob", knob, bounds(compose.onNodeWithContentDescription("Speed:", substring = true)))
            assertSameBounds("$name: the tab", tab, bounds(compose.onNodeWithContentDescription(", tap to choose another", substring = true)))
            // A refused file's words cover the row: the part's words are not under them.
            set { copy(refused = Refusal.NOT_A_TUNE) }
            assertNoWords("$name: a refused file")
            set { copy(refused = null) }
            assertWordsWhere("$name: the refusal seen", tune, Layout.SIDEWAYS)
            // The narrow phones on their side, and every language. Words show only where they fit whole: a 640 x 360 phone's row leaves
            // 182 dp between the knob and the tab, room for no language at the floor (about 236 dp English, 246 Croatian, and the
            // other four's words are longer, since 2026-12-17's words; the Croatian fitted there until then).
            for (language in APP_LOCALES) {
                inLanguage(language)
                for (each in listOf(Layout.SIDEWAYS, Layout.SIDEWAYS_800, Layout.SIDEWAYS_640)) {
                    on(each)
                    val case = "$each, ${language.language}, $name"
                    if (each == Layout.SIDEWAYS_640) assertNoWords(case) else assertWordsWhere(case, tune, each)
                }
            }
        }
    }

    @Test
    fun a_part_survives_a_turn_and_stands_on_the_same_steps_on_its_side() {
        show(FluteUiState(score = eight, chosenPart = part))
        for (tune in listOf(eight, duet)) {
            val name = if (tune === duet) "with a piano" else "flute alone"
            set { copy(score = tune, chosenPart = part) }
            on(Layout.UPRIGHT)
            for (each in listOf(Layout.SIDEWAYS, Layout.UPRIGHT, Layout.SIDEWAYS)) {
                on(each)
                assertBandOnPart("$name, turned to $each")
                assertClearAtTopRight("$name, turned to $each")
                assertNoWords("$name, turned to $each")
            }
            // Cleared on its side, the words stand where that layout puts them; turned upright, in the names room.
            node(PART_CLEAR_TAG).performClick()
            compose.waitForIdle()
            node(PART_BAND_TAG).assertDoesNotExist()
            assertWordsWhere("$name, cleared on its side", tune, Layout.SIDEWAYS)
            on(Layout.UPRIGHT)
            assertWordsWhere("$name, cleared and turned upright", tune, Layout.UPRIGHT)
        }
        // A part the page scrolls to: at every turn the page stands at its first step, the band and the ✕ on the same steps.
        for (tune in listOf(longer, longerDuet)) {
            val name = if (tune === longerDuet) "a long tune with a piano" else "a long tune"
            set { copy(score = tune, chosenPart = part) }
            on(Layout.UPRIGHT)
            for (each in listOf(Layout.UPRIGHT, Layout.SIDEWAYS, Layout.UPRIGHT, Layout.SIDEWAYS)) {
                on(each)
                val piano = tune === longerDuet
                val s = scale(namesRow = !(piano && each.sideways), marksRow = !piano)
                val clip = flute().left + (StaffGeometry.notesClip(tune.key) * s).dp
                assertNear("$name, turned to $each: the page stands at the part's first step", clip, step("E4").left, 1f)
                assertBandOnPart("$name, turned to $each")
                assertClearAtTopRight("$name, turned to $each")
            }
        }
    }

    /** Drags the page left, the tune on towards its end, until [left] is about nothing ([dragUntil]). */
    private fun dragLeftUntil(case: String, left: () -> Dp) = dragUntil(case, toRight = false, left)

    /** Drags the page right, the tune back towards its start, until [left] is about nothing ([dragUntil]). */
    private fun dragRightUntil(case: String, left: () -> Dp) = dragUntil(case, toRight = true, left)

    /**
     * Drags the page, in slow drags that do not fling, until [left] (measured anew before each) is about nothing: each drag goes
     * nine tenths of what is left, so the row never goes past.
     */
    private fun dragUntil(case: String, toRight: Boolean, left: () -> Dp) {
        val way = if (toRight) 1f else -1f
        repeat(12) {
            val by = left()
            if (by.value < 0.5f) return
            node(FLUTE_PAGE_TAG).performTouchInput {
                down(center)
                moveBy(Offset(way * (viewConfiguration.touchSlop + 1f), 0f))
                moveBy(Offset(way * by.toPx() * 0.9f, 0f))
                moveBy(Offset.Zero, delayMillis = 300)
                up()
            }
            compose.waitForIdle()
        }
        val by = left()
        assertTrue("$case: the drags left $by", by.value < 0.5f)
    }

    /** No ✕ at all: no node with its tag in either tree, so no screen reader offers it and no finger takes it. */
    private fun assertNoClearKey(case: String) {
        for (unmerged in listOf(true, false)) {
            val tree = if (unmerged) "unmerged" else "merged"
            assertEquals("$case: no ✕ in the $tree tree", 0, compose.onAllNodesWithTag(PART_CLEAR_TAG, useUnmergedTree = unmerged).fetchSemanticsNodes().size)
        }
    }

    /** Where the flute's row starts, after the clef: the clip the band is cut at. */
    private fun rowClip(namesRow: Boolean = true, marksRow: Boolean = true): Dp =
        flute().left + (StaffGeometry.notesClip(state.value.score.key) * scale(namesRow, marksRow)).dp

    @Test
    fun at_rest_nothing_of_the_step_before_the_part_shows_inside_the_rows_clip() {
        // The stage 1 gate (2026-12-16): the part's first step stood at the notes' start, 5 dp at the staff's scale past the
        // row's clip, and the step before it in that room; a quarter's stem stands about as far before its box's end, so the
        // last fraction of a pixel of D4's stem showed just inside the clip, a faint line beside the band. At rest the part's
        // first step stands whole at the clip and the step before it wholly behind it; the band starts at that step's box.
        val seen = mutableListOf<String>()
        // Tunes long enough to scroll the part's first step to the clip on every layout: a short one stands whole from its start.
        show(FluteUiState(score = longer, chosenPart = ChosenPart(2, 4)))
        for (each in listOf(Layout.UPRIGHT, Layout.SIDEWAYS, Layout.SIDEWAYS_640, Layout.TABLET)) {
            on(each)
            for (tune in listOf(longer, longerDuet)) {
                set { copy(score = tune) }
                val alone = tune.piano.notes.isEmpty()
                val case = "$each, ${if (alone) "flute alone" else "with a piano"}"
                // A duet on its side has no names row (since 2026-12-11).
                val clip = rowClip(namesRow = alone || !each.sideways, marksRow = alone)
                // D4, the step before the part: not laid out at all, or ending at or before the clip, within half a dp (the clip
                // here is not rounded to whole pixels as the row's is). It ended 5 dp at the staff's scale past it, and its
                // nearest ink stands about 4.9 dp at that scale inside its box.
                seen += "$case: clip ${clip.value}, D4 nodes ${nodesNamed("D4,")}, E4 left ${step("E4").left.value}, band left ${band().left.value}"
                assertPartAtClip(case, clip, before = "D4,", first = "E4,", last = "G4,")
            }
        }
        // A tune that fits stands whole from its start: the step before the part is laid out once, wholly in view.
        on(Layout.SIDEWAYS)
        set { copy(score = long) }
        assertEquals("a short tune on its side: D4 laid out once", 1, nodesNamed("D4,"))
        assertTrue("a short tune on its side: D4 wholly in view", step("D4").left >= rowClip() - 0.5.dp)
        println("PART_CLIP ${seen.joinToString("; ")}")
    }

    @Test
    fun at_rest_a_part_after_a_bar_line_or_under_a_beam_and_slur_from_the_step_before_stands_at_the_clip() {
        // The re-review of the gate (2026-12-16): G4 starts the second bar, the bar line and F4 before it; F4 is an eighth
        // beamed and slurred to E4 before it. Upright, flute alone and with a piano: the part's first step stands at the clip,
        // the step before it is not laid out, the band starts at the first step, and its first handle and ✕ stand. The beam's
        // and the slur's half in the part is the part's own, drawn from the clip on ([BeamLayer] and [SlurLayer] clip at the
        // row's sides).
        show(FluteUiState(score = longer, chosenPart = ChosenPart(4, 5)))
        for (tune in listOf(longer, longerDuet)) {
            set { copy(score = tune, chosenPart = ChosenPart(4, 5)) }
            val alone = tune.piano.notes.isEmpty()
            assertPartAtClip("after a bar line, ${if (alone) "flute alone" else "with a piano"}", rowClip(marksRow = alone), before = "F4,", first = "G4,", last = "B4,")
        }
        for (tune in listOf(crossing, crossing.copy(piano = longerDuet.piano))) {
            set { copy(score = tune, chosenPart = ChosenPart(3, 4)) }
            val alone = tune.piano.notes.isEmpty()
            assertPartAtClip("under a beam and a slur, ${if (alone) "flute alone" else "with a piano"}", rowClip(marksRow = alone), before = "E4,", first = "F4,", last = "G4,")
        }
    }

    /** How many of the flute's steps are laid out whose description starts with [name] ("D4,"). */
    private fun nodesNamed(name: String) = compose.onAllNodesWithContentDescription(name, substring = true).fetchSemanticsNodes().size

    /**
     * At rest, the part from [first] to [last] (descriptions' starts, "E4,") stands from the row's [clip]: [before], the step
     * before it, not laid out at all; [first] at the clip, within half a dp (this clip is not rounded to whole pixels as the
     * row's is); the band from [first]'s box left to [last]'s right; the first handle and the ✕ standing.
     */
    private fun assertPartAtClip(case: String, clip: Dp, before: String, first: String, last: String) {
        assertEquals("$case: $before, the step before the part, is not laid out", 0, nodesNamed(before))
        val firstBox = bounds(compose.onNodeWithContentDescription(first, substring = true))
        val lastBox = bounds(compose.onNodeWithContentDescription(last, substring = true))
        assertNear("$case: the part's first step stands at the clip", clip, firstBox.left, 0.5f)
        assertNear("$case: the band starts at $first's left", firstBox.left, band().left, 1f)
        assertNear("$case: the band ends at $last's right", lastBox.right, band().right, 1f)
        // The first end is at the row's clip, in its view.
        assertEquals("$case: the first handle stands", 1, compose.onAllNodesWithTag(PART_FIRST_HANDLE_TAG, useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals("$case: the ✕ stands", 1, compose.onAllNodesWithTag(PART_CLEAR_TAG, useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun a_band_cut_at_the_rows_left_starts_at_the_clip_and_its_clear_key_stays_off_the_clef() {
        show(FluteUiState(score = longer, chosenPart = part))
        val clip = rowClip()
        val whole = band().let { it.right - it.left }
        // Dragged until 6 dp of the band are left in view: E4 and F4, the part's first steps, are past the clip.
        dragLeftUntil("a sliver of the band") { step("G4").right - clip - 6.dp }
        val band = band()
        assertTrue("the part's first steps are past the clip", band.right - clip < whole - 2.dp)
        assertNear("the band starts at the clip", clip, band.left, 0.5f)
        assertNear("the band ends at G4's right", step("G4").right, band.right, 1f)
        // Over a sliver the ✕ stays half a ✕ in from the clip, off the clef.
        val close = bounds(node(PART_CLEAR_TAG))
        assertNear("the ✕ stands half a ✕ in from the clip", clip + (PartGeometry.CLOSE / 2).dp, middle(close.left, close.right), 1f)
        assertNear("the ✕'s middle is on the band's top", band.top, middle(close.top, close.bottom), 1f)
    }

    @Test
    fun a_part_wholly_off_the_page_has_no_band_in_view_and_no_clear_key() {
        show(FluteUiState(score = longer, chosenPart = part))
        val clip = rowClip()
        // Dragged until B4, the step after the part, has 5 dp left in view: the part is wholly past the clip.
        dragLeftUntil("the part off the page") { step("B4").right - clip - 5.dp }
        val band = band()
        assertNear("no band in view: it is nothing wide", 0.dp, band.right - band.left, 0.5f)
        assertNear("what is left of it stands at the clip", clip, band.left, 0.5f)
        // No ✕ while none of the band is in view; it comes back with the band.
        assertNoClearKey("the part off the page")
        dragRightUntil("the band back in view") { clip + 40.dp - step("B4").left }
        assertClearAtTopRight("the band back in view")
    }

    @Test
    fun a_part_off_to_the_right_has_no_band_in_view_and_no_clear_key() {
        // A part near the tune's end: the page stands as far on as the row goes, the part in view.
        show(FluteUiState(score = longer, chosenPart = ChosenPart(40, 42)))
        val right = flute().right
        node(PART_CLEAR_TAG).assertExists()
        // Dragged back towards the tune's start until the part's first step stands 5 dp past the row's right edge.
        dragRightUntil("the part off to the right") { right + 5.dp - band().left }
        val band = band()
        assertNear("no band in view: it is nothing wide", 0.dp, band.right - band.left, 0.5f)
        assertTrue("what is left of it, ${band.left}, stands right of the row's end, $right", band.left >= right)
        assertNoClearKey("the part off to the right")
        // Dragged on until the whole band stands in view again, its right end more than half a ✕ from the row's: the ✕
        // comes back with it, at that end.
        dragLeftUntil("the band back in view") { band().left - (right - 160.dp) }
        assertClearAtTopRight("the band back in view")
    }

    @Test
    fun a_part_from_the_first_step_leaves_the_page_where_it_stands_with_no_part() {
        show(FluteUiState(score = long))
        val first = step("C4")
        set { copy(chosenPart = ChosenPart(0, 2)) }
        assertSameBounds("C4 stands where it does with no part", first, step("C4"))
        val band = band()
        assertNear("the band starts at C4's left", step("C4").left, band.left, 1f)
        assertNear("the band ends at E4's right", step("E4").right, band.right, 1f)
        assertNear("the band starts at the flute's top", flute().top, band.top, 1f)
        assertClearAtTopRight("a part from the first step")
        assertNoWords("a part from the first step")
    }

    // ---- Choosing a part (Task 6): the long press, the drag, the handles, the screen reader ----

    private fun px(dp: Dp): Float = dp.value * compose.density.density

    /** [this] rect's middle, in px on the screen. */
    private fun DpRect.middle(): Offset = Offset(px((left + right) / 2), px((top + bottom) / 2))

    /** A long press at [at] (px on the screen), held still past the press's time, then [then] while still held, and the lift. */
    private fun hold(at: Offset, then: TouchInjectionScope.() -> Unit = {}) {
        compose.onRoot().performTouchInput {
            down(at)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            then()
            up()
        }
        compose.waitForIdle()
    }

    private fun tap(at: Offset) {
        compose.onRoot().performTouchInput { click(at) }
        compose.waitForIdle()
    }

    /**
     * A tap at [x], [y] (dp in the root, as [bounds] gives them), in any layout: [bounds] counts in the host's own dp, which a
     * layout larger than the test's window makes smaller than [px]'s (on a phone on its side by far: a tap aimed at E4 there
     * hit the 🎹 ＋ strip; on the upright A55 tab by 0.3%, so a root gesture through [px] lands up to about 2 dp off at the
     * page's bottom right), so this turns them into pixels
     * with the page's own density and taps through the page's node. Aim through it within a few dp of an edge.
     */
    private fun tapOnPage(x: Dp, y: Dp) = onPage { at -> click(at(x, y)) }

    /** A hold at [x], [y] past the long press's time, sent as [tapOnPage] sends its tap. */
    private fun holdOnPage(x: Dp, y: Dp) = onPage { at ->
        down(at(x, y))
        advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
        up()
    }

    /**
     * [input] sent through the page's node, handed a way to turn a place in dp in the root, as [bounds] gives it, into the page's
     * pixels with the page's own density ([tapOnPage]).
     */
    private fun onPage(input: TouchInjectionScope.(at: (Dp, Dp) -> Offset) -> Unit) {
        val pageNode = node(FLUTE_PAGE_TAG)
        val page = bounds(pageNode)
        val density = pageNode.fetchSemanticsNode().layoutInfo.density.density
        pageNode.performTouchInput { input { x, y -> Offset((x - page.left).value * density, (y - page.top).value * density) } }
        compose.waitForIdle()
    }

    /**
     * Where the flute's row stands: its own scroll place (its scroll axis, which counts its items, so a scroll by a whole bar of
     * equal quarters shows), then where every quarter note's step box stands across, left to right. The same list after
     * something means the row did not move.
     */
    private fun rowNow(): List<Float> {
        val row = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)).fetchSemanticsNodes()
            .single { node -> node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith("Your tune") } == true }
        val place = row.config[SemanticsProperties.HorizontalScrollAxisRange].value()
        return listOf(place) +
            compose.onAllNodesWithContentDescription(", 1 beat", substring = true).fetchSemanticsNodes().map { it.boundsInRoot.left }
    }

    private fun assertRowStill(case: String, before: List<Float>) {
        val after = rowNow()
        assertEquals("$case: the row's own place", before.first(), after.first(), 0.5f)
        assertEquals("$case: as many steps in view", before.size, after.size)
        before.zip(after).forEach { (was, now) -> assertEquals("$case: the row did not move", was, now, 0.5f) }
    }

    /** The step box of the first quarter note in view whose left is past [from] (dp on the screen), on the flute's row. */
    private fun stepInView(from: Dp): DpRect {
        val node = compose.onAllNodesWithContentDescription(", 1 beat", substring = true).fetchSemanticsNodes()
            .first { it.boundsInRoot.left / compose.density.density > from.value }
        val b = node.boundsInRoot
        val d = compose.density.density
        return DpRect((b.left / d).dp, (b.top / d).dp, (b.right / d).dp, (b.bottom / d).dp)
    }

    private fun handle(tag: String): DpRect = bounds(node(tag))

    private fun assertNothingChosen(case: String) {
        assertEquals("$case: no part moved", emptyList<Pair<Int, Int>>(), moves)
        assertEquals("$case: nothing settled", emptyList<PartHow>(), settles)
    }

    @Test
    fun a_long_press_on_a_note_chooses_it_and_the_lift_settles_it() {
        show(FluteUiState(score = eight))
        hold(step("G4").middle())
        assertEquals("the held note alone", listOf(4 to 4), moves)
        assertEquals("settled at the lift, as a hold", listOf(PartHow.HOLD), settles)
        assertEquals(ChosenPart(4, 4), state.value.chosenPart)
        assertBandOn("G4", "G4")
        assertEquals("no writing opened", 0, writes)
    }

    @Test
    fun a_long_press_then_a_drag_moves_the_far_end_note_by_note() {
        show(FluteUiState(score = eight))
        val notes = listOf("D4", "E4", "F4", "G4", "A4").associateWith { step(it).middle() }
        hold(notes.getValue("E4")) {
            for (name in listOf("F4", "G4", "A4", "G4", "F4", "E4", "D4")) moveTo(notes.getValue(name))
        }
        assertEquals(
            "the far end follows the finger note by note, either way of the note held",
            listOf(2 to 2, 2 to 3, 2 to 4, 2 to 5, 2 to 4, 2 to 3, 2 to 2, 2 to 1),
            moves,
        )
        assertEquals(listOf(PartHow.HOLD), settles)
        assertEquals(ChosenPart(1, 2), state.value.chosenPart)
        assertEquals("no writing opened", 0, writes)
    }

    @Test
    fun a_hold_let_go_without_moving_opens_no_writing() {
        show(FluteUiState(score = duet))
        // On a step: its own tap (stepTap) does not fire at the lift.
        hold(step("G4").middle())
        assertEquals("on a step: no writing opened", emptyList<Part>(), opened)
        assertEquals(ChosenPart(4, 4), state.value.chosenPart)
        // On the piano's lines: the piano half's tap does not fire either.
        val piano = bounds(node(PIANO_STAFF_TAG))
        hold(Offset(step("D4").middle().x, piano.middle().y))
        assertEquals("on the piano's lines: no writing opened", emptyList<Part>(), opened)
        assertEquals(listOf(4 to 4, 1 to 1), moves)
        assertEquals(listOf(PartHow.HOLD, PartHow.HOLD), settles)
    }

    @Test
    fun a_hold_then_a_drag_on_the_flutes_row_chooses_and_does_not_scroll_the_row() {
        // A tune that scrolls, at its start: a drag of this length on it scrolls the row (the next test).
        show(FluteUiState(score = longer))
        val before = rowNow()
        val g4 = step("G4").middle()
        hold(g4) {
            moveBy(Offset(-px(20.dp), 0f))
            moveBy(Offset(-px(20.dp), 0f))
            moveBy(Offset(-px(20.dp), 0f))
        }
        assertRowStill("a hold, then a drag", before)
        assertEquals("the held note first", 4 to 4, moves.first())
        assertTrue("the far end followed the finger back: $moves", moves.last().second < 4 && moves.all { it.first == 4 })
        assertEquals(listOf(PartHow.HOLD), settles)
        assertEquals("no writing opened", 0, writes)
    }

    @Test
    fun a_swipe_begun_before_the_presss_time_scrolls_and_chooses_nothing() {
        show(FluteUiState(score = longer))
        // A quick swipe, then a slow one (1 s, longer than the press's time, but past the slop at once), each from the tune's
        // start: another tune and back stands the row there again.
        for (duration in listOf(200L, 1_000L)) {
            set { copy(score = long) }
            set { copy(score = longer) }
            val before = step("G4")
            val g4 = before.middle()
            compose.onRoot().performTouchInput { swipe(g4, g4 - Offset(px(60.dp), 0f), durationMillis = duration) }
            compose.waitForIdle()
            assertTrue("a swipe of $duration ms scrolled the row", step("G4").left < before.left - 30.dp)
            assertNothingChosen("a swipe of $duration ms")
            assertEquals("a swipe of $duration ms opens nothing", 0, writes)
        }
    }

    @Test
    fun a_tap_still_opens_writing_and_the_band_stays() {
        show(FluteUiState(score = duet, chosenPart = part))
        tap(step("B4").middle())
        assertEquals("a tap on a step outside the part", listOf(Part.FLUTE), opened)
        tap(step("F4").middle())
        assertEquals("a tap on a step inside it", listOf(Part.FLUTE, Part.FLUTE), opened)
        val piano = bounds(node(PIANO_STAFF_TAG))
        tap(Offset(step("A4").middle().x, piano.middle().y))
        assertEquals("a tap on the piano's lines", listOf(Part.FLUTE, Part.FLUTE, Part.PIANO), opened)
        assertEquals("the part stays", part, state.value.chosenPart)
        node(PART_BAND_TAG).assertExists()
        assertNothingChosen("a tap")
        assertEquals("nothing cleared", 0, clears)
    }

    @Test
    fun a_long_press_on_the_pianos_lines_chooses_the_flute_note_sounding_there() {
        show(FluteUiState(score = duet))
        val piano = bounds(node(PIANO_STAFF_TAG))
        hold(Offset(step("G4").middle().x, piano.middle().y))
        assertEquals("G4 sounds there", listOf(4 to 4), moves)
        // Past the flute's last step (a bar's tune, whose row ends before the page does, and a piano that ends with it, so no
        // rest is drawn there): its last step, in view beside it.
        set { copy(score = barDuet) }
        val lines = bounds(node(PIANO_STAFF_TAG))
        assertTrue("the row ends before the piano's lines do", step("F4").right < lines.right - 30.dp)
        // Aimed 10 dp in from the lines' end: through the page's node, at the page's own density ([onPage]).
        onPage { at ->
            down(at(lines.right - 10.dp, middle(lines.top, lines.bottom)))
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            up()
        }
        assertEquals("past the flute's end, its last step", 3 to 3, moves.last())
        assertEquals("no writing opened", 0, writes)
    }

    @Test
    fun a_long_press_on_the_strip_chooses_nothing_and_keeps_its_own_tap() {
        // The 🎹 ＋ strip has a tap of its own, the one thing on the page at rest besides the ✕ and the handles (the review's
        // third round): the page's gesture leaves it alone, so a hold there is its tap at the lift, as before, writing the piano.
        show(FluteUiState(score = eight))
        hold(bounds(node(PIANO_STRIP_TAG)).middle())
        assertNothingChosen("the strip")
        assertEquals("the strip: its own tap", listOf(Part.PIANO), opened)
    }

    @Test
    fun where_the_strip_stood_a_hold_on_a_duet_is_the_piano_halfs_never_the_strips() {
        // The strip's place is kept from its last layout; once the tune has a piano the strip is gone, and a hold where it
        // stood acts on what is there now, the piano's half, whose hold chooses the flute's step sounding over it: never the
        // strip's tap, which would write the piano.
        show(FluteUiState(score = eight, chosenPart = part))
        val strip = bounds(node(PIANO_STRIP_TAG))
        val x = middle(strip.left, strip.right)
        val y = middle(strip.top, strip.bottom)
        set { copy(score = duet) }
        node(PIANO_STRIP_TAG).assertDoesNotExist()
        assertTrue("under the divider", y > bounds(node(PAGE_DIVIDER_TAG)).bottom)
        for (tag in listOf(PART_FIRST_HANDLE_TAG, PART_LAST_HANDLE_TAG)) {
            val box = handle(tag)
            assertFalse("off the $tag", x in box.left..box.right && y in box.top..box.bottom)
        }
        holdOnPage(x, y)
        assertEquals("no writing opened: not the strip's tap", emptyList<Part>(), opened)
        assertEquals("the piano's half's hold chose a part", listOf(PartHow.HOLD), settles)
    }

    @Test
    fun a_long_press_off_a_step_chooses_nothing_and_opens_no_writing() {
        // "A long press anywhere else on the page does nothing" (the spec): on a tune with a note, once the press's time has
        // passed off a step, here over the clefs and the time figures, the finger is the page's, and its lift opens no writing
        // (the review of 2026-12-16; before, the page's tap or the piano half's opened it at the lift). The air, the page's
        // padding, the corner pictures and the divider do the same, and the strip keeps its own tap (the tests round this one);
        // a tune with no note has no part gesture at all.
        show(FluteUiState(score = duet))
        val s = scale(namesRow = true, marksRow = false)
        hold(Offset(px(flute().left + (StaffGeometry.CLEF_X * s).dp), step("G4").middle().y))
        assertNothingChosen("the flute's clef")
        hold(Offset(px(flute().left + (StaffGeometry.signatureX(duet.key) * s).dp), step("G4").middle().y))
        assertNothingChosen("the flute's time figures")
        val piano = bounds(node(PIANO_STAFF_TAG))
        hold(Offset(px(flute().left + (StaffGeometry.CLEF_X * s).dp), piano.middle().y))
        assertNothingChosen("the piano's clef")
        assertEquals("no writing opened from a clef or the time figures", 0, writes)
        assertEquals("no haptic, no settling", emptyList<PartHow>(), settles)
    }

    @Test
    fun on_a_tune_with_a_note_a_long_press_off_the_parts_opens_no_writing() {
        // The review's second round (2026-12-16), in the spec's words: on a tune with a note a hold anywhere on the page does
        // nothing at its lift, but on what has a tap of its own (the strip, the divider, the corner pictures, the ✕ and the
        // handles). So a hold in the air over a flute-alone page's staff or in the page's padding chooses nothing and opens no
        // writing; since 2026-12-17 a plain tap there opens nothing either (the user: only the lines open writing).
        show(FluteUiState(score = eight))
        val page = bounds(node(FLUTE_PAGE_TAG))
        val inside = pageInside()
        val air = flute().top - inside.top
        assertTrue("air over the flute's staff: $air", air > 8.dp)
        // Straight over a note, so that a hold read along the row alone would choose it.
        val x = step("G4").let { middle(it.left, it.right) }
        val over = inside.top + air / 2
        val padding = page.left + StagePadding / 2
        val down = middle(page.top, page.bottom)
        holdOnPage(x, over)
        assertNothingChosen("the air over the staff")
        holdOnPage(padding, down)
        assertNothingChosen("the page's padding")
        assertEquals("no writing opened from the air or the padding", 0, writes)
        assertEquals("no haptic, no settling", emptyList<PartHow>(), settles)
        tapOnPage(x, over)
        tapOnPage(padding, down)
        assertEquals("a tap in the air or the padding opens nothing", emptyList<Part>(), opened)
    }

    @Test
    fun a_long_press_on_a_corner_picture_or_the_divider_opens_no_writing_and_a_tap_opens_what_lies_under_it() {
        // The corner pictures and the divider take no finger of their own at rest (the review's third round, which corrected
        // its second): a tap there is what lies under it. So on a tune with a note a hold on them does nothing at its lift,
        // as on the clef beside them. Since 2026-12-17 only the lines take a tap (the user: "edit should be trigger just when
        // user taps notes lines notihing else"), and none of these stands on them: the flute's picture stands over the air
        // above the flute's lines (upright) or in the gutter (on its side), the piano's middle and the divider's line on the
        // band between the parts; the piano's picture's foot, its last few dp, writes the piano where it reaches the piano's
        // lines, and nothing where it ends in the air of the piano's half over them.
        show(FluteUiState(score = duet))
        val wrong = mutableListOf<String>()
        for (each in listOf(Layout.UPRIGHT, Layout.SIDEWAYS)) {
            on(each)
            val flute = bounds(node(FLUTE_CORNER_TAG))
            val piano = bounds(node(PIANO_CORNER_TAG))
            val divider = bounds(node(PAGE_DIVIDER_TAG))
            val bandFoot = middle(divider.top, divider.bottom) + (PageGeometry.BAND / 2).dp
            assertTrue("$each: the piano's picture's foot under the divider's band", piano.bottom - 2.dp > bandFoot)
            val lines = bounds(node(PIANO_STAFF_TAG))
            val foot = middle(piano.left, piano.right) to piano.bottom - 2.dp
            val cases = listOf<Triple<String, Pair<Dp, Dp>, Part?>>(
                Triple("the flute's picture, its middle", middle(flute.left, flute.right) to middle(flute.top, flute.bottom), null),
                Triple("the piano's picture, its middle", middle(piano.left, piano.right) to middle(piano.top, piano.bottom), null),
                Triple("the piano's picture, its foot", foot, Part.PIANO.takeIf { foot.second > lines.top && foot.first > lines.left }),
                Triple("the divider's line", middle(divider.left, divider.right) to middle(divider.top, divider.bottom), null),
            )
            for ((what, at, part) in cases) {
                opened.clear()
                moves.clear()
                settles.clear()
                holdOnPage(at.first, at.second)
                if (opened.isNotEmpty() || moves.isNotEmpty() || settles.isNotEmpty()) {
                    wrong += "$each, $what, a hold: opened $opened, moves $moves, settles $settles"
                }
                opened.clear()
                tapOnPage(at.first, at.second)
                if (opened != listOfNotNull(part)) wrong += "$each, $what, a tap: opened $opened, not ${listOfNotNull(part)}"
            }
        }
        assertEquals("holds and taps on the corner pictures and the divider", emptyList<String>(), wrong)
    }

    @Test
    fun on_a_tune_of_only_rests_a_long_press_opens_writing_at_its_lift() {
        // Choosing exists only where a part can be chosen (the review of 2026-12-16, continued): a tune of only rests has no part
        // gesture, so a hold there is the page's tap, as before Task 6, and its lift opens writing.
        show(FluteUiState(score = restsOnly))
        hold(bounds(compose.onNodeWithContentDescription("Rest", substring = true)).middle())
        assertNothingChosen("a tune of only rests")
        assertEquals("a hold on a tune of only rests writes the flute", listOf(Part.FLUTE), opened)
    }

    @Test
    fun on_the_empty_slot_a_long_press_on_its_hint_opens_writing_at_its_lift() {
        // The empty slot has no note either, so no part gesture: a hold on its hint opens writing at the lift, as its tap does.
        show(FluteUiState(score = score()))
        val hint = bounds(compose.onNodeWithText("✏️ Tap the lines to write a tune")).middle()
        hold(hint)
        assertNothingChosen("an empty slot")
        assertEquals("a hold on the empty slot's hint writes the flute", listOf(Part.FLUTE), opened)
        tap(hint)
        assertEquals("a tap on the hint writes the flute too", listOf(Part.FLUTE, Part.FLUTE), opened)
    }

    @Test
    fun on_a_tune_of_only_rests_no_step_offers_the_screen_reader_a_part() {
        // As the long press: with no note there is no part to choose, so a rest offers neither words nor a long click
        // (the review of 2026-12-16; putPart did nothing for them).
        show(FluteUiState(score = restsOnly))
        val rest = compose.onNodeWithContentDescription("Rest", substring = true).fetchSemanticsNode().config
        assertFalse("no long click on a rest", SemanticsActions.OnLongClick in rest)
        assertFalse("no actions on a rest", SemanticsActions.CustomActions in rest)
        // With a note, the same rest offers them.
        set { copy(score = score(rest(HoldLength.HALF), note(67, HoldLength.HALF))) }
        val withNote = compose.onNodeWithContentDescription("Rest", substring = true).fetchSemanticsNode().config
        assertTrue("a rest beside a note offers from here", SemanticsActions.OnLongClick in withNote)
    }

    @Test
    fun a_tap_on_the_clear_key_clears_and_opens_no_writing() {
        show(FluteUiState(score = eight, chosenPart = part))
        tap(bounds(node(PART_CLEAR_TAG)).middle())
        assertEquals("cleared", 1, clears)
        assertEquals("no writing opened", 0, writes)
        node(PART_BAND_TAG).assertDoesNotExist()
        // A hold on it is no long press of the page's: it chooses nothing, and the lift is the ✕'s own tap.
        set { copy(chosenPart = part) }
        hold(bounds(node(PART_CLEAR_TAG)).middle())
        assertEquals("cleared again", 2, clears)
        assertEquals("no writing opened", 0, writes)
        assertNothingChosen("a hold on the ✕")
    }

    @Test
    fun a_drag_on_a_handle_moves_its_end_and_settles_as_a_handle() {
        show(FluteUiState(score = eight, chosenPart = part))
        val step = step("A4").let { it.right - it.left }
        // The last handle, right by a step, then another: its end goes to A4, then B4; the first end stays.
        compose.onRoot().performTouchInput {
            down(handle(PART_LAST_HANDLE_TAG).middle())
            moveBy(Offset(px(step), 0f))
            moveBy(Offset(px(step), 0f))
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf(2 to 5, 2 to 6), moves)
        assertEquals(listOf(PartHow.HANDLE), settles)
        assertEquals(ChosenPart(2, 6), state.value.chosenPart)
        // The first handle, left by a step: its end goes to D4, the last end stays. The page stands at the part's first step,
        // its handle over the clef, where a drag to the left scrolls the row (the device's test): from the tune's start it
        // stands on the row (measured by E4: C4 and D4 are out of view, so not on the screen to measure by).
        dragRightUntil("the tune's start") { rowClip() - step("E4").let { it.left - (it.right - it.left) * 2 } }
        compose.onRoot().performTouchInput {
            down(handle(PART_FIRST_HANDLE_TAG).middle())
            moveBy(Offset(-px(step), 0f))
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf(2 to 5, 2 to 6, 6 to 1), moves)
        assertEquals(listOf(PartHow.HANDLE, PartHow.HANDLE), settles)
        assertEquals(ChosenPart(1, 6), state.value.chosenPart)
        // (B4 stands past the page's right edge here, where the band is cut.)
        assertNear("the band starts at D4's left", step("D4").left, band().left, 1f)
        assertEquals("no writing opened", 0, writes)
    }

    @Test
    fun the_rest_after_the_flutes_end_takes_no_hold_and_keeps_a_dragged_end_on_the_lines_last_step() {
        // A piano that goes on a bar past the flute: the page's row ends with that bar's rest at rest too (since 2026-12-16,
        // `FluteUiState.pageScore`), no step of the child's line. The last handle dragged onto it stays on the line's last
        // step, so nothing moves and nothing settles or is logged (the review of 2026-12-16, its finding 2). A hold on it, on
        // the flute's row or the piano's lines under it, does nothing, as off a step (the user's yes of 2026-12-17: it chose
        // the line's last step, which on a long outro stands out of view, the band and the ✕ with it). A hold on a note
        // dragged onto it keeps its far end on the line's last step.
        show(FluteUiState(score = barOutro, chosenPart = ChosenPart(1, 3)))
        val step = step("D4").let { it.right - it.left }
        compose.onRoot().performTouchInput {
            down(handle(PART_LAST_HANDLE_TAG).middle())
            moveBy(Offset(px(step), 0f))
            moveBy(Offset(px(step), 0f))
            up()
        }
        compose.waitForIdle()
        assertEquals("no end moved", emptyList<Pair<Int, Int>>(), moves)
        assertEquals("nothing settled", emptyList<PartHow>(), settles)
        assertEquals(ChosenPart(1, 3), state.value.chosenPart)
        val rest = bounds(compose.onNodeWithContentDescription("Rest, 4 beats", substring = true))
        hold(rest.middle())
        assertNothingChosen("a hold on the page's rest")
        val piano = bounds(node(PIANO_STAFF_TAG))
        hold(Offset(rest.middle().x, piano.middle().y))
        assertNothingChosen("a hold on the piano's lines under the page's rest")
        assertEquals("the part stays", ChosenPart(1, 3), state.value.chosenPart)
        assertEquals("no writing opened", 0, writes)
        hold(step("E4").middle()) { moveTo(rest.middle()) }
        assertEquals("the far end stays on the line's last step", listOf(2 to 2, 2 to 3), moves)
        assertEquals(listOf(PartHow.HOLD), settles)
        assertEquals(ChosenPart(2, 3), state.value.chosenPart)
        assertEquals("no writing opened", 0, writes)
    }

    @Test
    fun held_at_the_rows_right_edge_on_a_long_outro_the_row_stops_at_the_lines_end() {
        // A hold dragged to the row's right edge scrolls the row on, but only until the child's line ends at that edge (the
        // user's yes of 2026-12-17): past it is the page's rest to the piano's end, no end can go there, and scrolling on
        // through six bars of it took the band and its ✕ out of view. The last note stands whole in view, the part ends on it,
        // and its band and ✕ show.
        show(FluteUiState(score = eightOutro))
        val g4 = step("G4")
        val at = Offset(px(middle(g4.left, g4.right)), px(middle(g4.top, g4.bottom)))
        compose.mainClock.autoAdvance = false
        var pressTime = 0L
        compose.onRoot().performTouchInput { pressTime = viewConfiguration.longPressTimeoutMillis; down(at) }
        compose.mainClock.advanceTimeBy(pressTime + 100)
        var x = middle(g4.left, g4.right)
        while (x < flute().right - 8.dp) {
            x += 4.dp
            val to = Offset(px(x), at.y)
            compose.onRoot().performTouchInput { moveTo(to) }
            compose.mainClock.advanceTimeByFrame()
        }
        // Held still at the edge for three seconds, long enough to scroll through the whole rest.
        compose.mainClock.advanceTimeBy(3_000)
        val stopped = rowNow().first()
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals("the row stopped", stopped, rowNow().first(), 0.5f)
        val c5 = step("C5")
        assertTrue("the last note whole in view: $c5 in ${flute()}", c5.left >= rowClip() && c5.right <= flute().right + 0.5.dp)
        assertTrue("the last note at the row's right edge: $c5 in ${flute()}", c5.right > flute().right - 24.dp)
        compose.onRoot().performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals("the far end on the last note", 4 to 7, moves.last())
        assertEquals(listOf(PartHow.HOLD), settles)
        assertEquals(ChosenPart(4, 7), state.value.chosenPart)
        val band = bounds(node(PART_BAND_TAG))
        assertTrue("the band in view to the last note: $band, $c5", band.right - band.left > 10.dp && band.right >= c5.right - 0.5.dp)
        node(PART_CLEAR_TAG).assertExists()
        assertEquals("no writing opened", 0, writes)
    }

    @Test
    fun the_childs_own_rest_at_the_lines_end_drawn_to_the_pianos_end_is_chosen_as_any_rest() {
        // A line that ends in the child's own rest gets no rest of the page's after it: that rest is drawn to the piano's end
        // (`Performance.scoreToPlay` lengthens it) and stays the line's last step, so a hold on it chooses it, and a screen
        // reader is offered a part there.
        val resting = score(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), note(64, HoldLength.QUARTER), rest(HoldLength.QUARTER))
        show(FluteUiState(score = resting.copy(piano = barOutro.piano)))
        val rest = compose.onNodeWithContentDescription("Rest", substring = true)
        assertEquals("the child's rest offers a part", listOf(FROM), rest.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label })
        hold(bounds(rest).middle())
        assertEquals(listOf(3 to 3), moves)
        assertEquals(listOf(PartHow.HOLD), settles)
        assertEquals(ChosenPart(3, 3), state.value.chosenPart)
    }

    @Test
    fun the_rest_after_the_flutes_end_offers_the_screen_reader_no_part() {
        // The page's rest is no step of the child's line: it offers neither words nor a long click (the user's yes of
        // 2026-12-17), with or without a part, while the child's notes on the same page offer them.
        show(FluteUiState(score = barOutro))
        fun assertNoPartOnTheRest(case: String) {
            val rest = compose.onNodeWithContentDescription("Rest, 4 beats", substring = true).fetchSemanticsNode().config
            assertFalse("$case: no long click on the page's rest", SemanticsActions.OnLongClick in rest)
            assertFalse("$case: no actions on the page's rest", SemanticsActions.CustomActions in rest)
        }
        assertNoPartOnTheRest("no part")
        assertEquals("a note offers from here", listOf(FROM), actionsOn("D4"))
        set { copy(chosenPart = ChosenPart(1, 3)) }
        assertNoPartOnTheRest("a part")
        assertEquals("a note offers both", listOf(FROM, TO), actionsOn("D4"))
    }

    @Test
    fun a_small_wiggle_on_a_handle_over_the_clef_moves_nothing() {
        // The page stands at the part's first step, its first handle over the clef: a finger down on the handle's outer part
        // that wiggles by less than the slop moves no end, wherever on the handle it went down.
        show(FluteUiState(score = eight, chosenPart = part))
        val box = handle(PART_FIRST_HANDLE_TAG)
        assertTrue("the first handle's outer part hangs over the clef", box.left + 6.dp < rowClip())
        // Aimed 6 dp into the handle: through the page's node, at the page's own density ([onPage]), so the finger is surely on it.
        onPage { at ->
            down(at(box.left + 6.dp, middle(box.top, box.bottom)))
            moveBy(Offset(1f, 0f))
            moveBy(Offset(-1f, 0f))
            up()
        }
        assertNothingChosen("a wiggle on the handle")
        assertEquals(part, state.value.chosenPart)
    }

    @Test
    fun a_long_press_on_a_breath_chooses_the_step_after_it() {
        // A breath alone is no part's end: the view model's part is the step after it, so the lift settles a part that stands.
        show(FluteUiState(score = breathing))
        hold(bounds(compose.onNodeWithContentDescription("Breathe here")).middle())
        assertEquals("the breath's own step", listOf(2 to 2), moves)
        assertEquals("the step after it chosen", ChosenPart(3, 3), state.value.chosenPart)
        assertEquals("settled: a part stands", listOf(PartHow.HOLD), settles)
    }

    @Test
    fun a_tap_on_a_handle_does_nothing() {
        show(FluteUiState(score = eight, chosenPart = part))
        for (tag in listOf(PART_FIRST_HANDLE_TAG, PART_LAST_HANDLE_TAG)) {
            tap(handle(tag).middle())
            // And a hold, still: no long press of the page's.
            hold(handle(tag).middle())
        }
        assertNothingChosen("a tap or a hold on a handle")
        assertEquals("no writing opened", 0, writes)
        assertEquals("nothing cleared", 0, clears)
        assertEquals(part, state.value.chosenPart)
    }

    @Test
    fun the_handles_hang_under_the_bands_foot_at_its_ends() {
        show(FluteUiState(score = eight, chosenPart = part))
        for (tune in listOf(eight, duet)) {
            set { copy(score = tune) }
            val band = band()
            val first = handle(PART_FIRST_HANDLE_TAG)
            val last = handle(PART_LAST_HANDLE_TAG)
            val case = if (tune === duet) "with a piano" else "flute alone"
            assertNear("$case: a handle is a finger wide", PartGeometry.TOUCH.dp, first.right - first.left, 1f)
            assertNear("$case: the first handle's middle, half a handle left of the band", band.left - (PartGeometry.HANDLE / 2).dp, middle(first.left, first.right), 1f)
            assertNear("$case: the last handle's middle, half a handle right of it", band.right + (PartGeometry.HANDLE / 2).dp, middle(last.left, last.right), 1f)
            // The drawn handle stands at the top of its touch box's middle 24 dp; the box ends at the strip's top or the card's
            // outline where those come first (the review of 2026-12-16), so its middle is read from its top.
            assertNear("$case: half a handle under the band's foot", band.bottom + (PartGeometry.HANDLE / 2).dp, first.top + (PartGeometry.TOUCH / 2).dp, 1f)
            assertNear("$case: both at one height", first.top, last.top, 0.5f)
        }
        // While the tune plays there are none.
        set { playing(eight, at = 3) }
        node(PART_FIRST_HANDLE_TAG).assertDoesNotExist()
        node(PART_LAST_HANDLE_TAG).assertDoesNotExist()
    }

    @Test
    fun a_handle_is_drawn_whole_inside_the_card() {
        // The card shows what stands inside it: the page fills the card, which clips at its edge and draws its outline over the
        // last OutlineWidth inside. Each handle's drawn 24 dp (in its touch box's middle across, (TOUCH - HANDLE) / 2 under its
        // top: a box cut at the strip or the outline keeps its top) ends above that, flute alone and
        // with a piano, upright and on its side (the user's second ruling of 2026-12-16: in a duet the band ends a handle's
        // height over the outline; the card cut the handles at the half's foot, and at the piano's lit rectangle's foot, the
        // first ruling, by 5 to 7 dp). Measured in each host's own dp.
        // Across too (the review of 2026-12-16): a part ending on the tune's last step, the row at its end. [longer]'s last bar is
        // full, so its row ends with a bar line and its last end stands 10 to 24 dp in from the page's right, where flute alone a
        // handle hanging right still stands whole beside the card's side (upright it does not turn); [longerOpen]'s has no bar line
        // after it and stands 2 to 8 dp in, where hanging right it would reach past the side, so it turns. And the card's round
        // corner (the review of 2026-12-16, continued): with a piano the handle's foot is on the outline, within the corner's
        // height, so a last end a little further in still has its round outside the corner's arc hanging right, and turns.
        // Upright `longerDuet`'s end stands there; at 915 x 411 [longerBreathDuet]'s, a breath after its last note. Each
        // handle's round, a circle HANDLE across round the drawn handle's middle, is measured against the arc of the
        // outline's inner edge (StageCorner less OutlineWidth); its square corner points inward and never leaves first.
        show(FluteUiState(score = eight, chosenPart = part))
        val cut = mutableListOf<String>()
        val closed = ChosenPart(46, 47)
        val open = ChosenPart(45, 46)
        val breath = ChosenPart(45, 46)
        val cases = listOf(
            eight to part,
            duet to part,
            longer to closed,
            longerDuet to closed,
            longerOpen to open,
            longerOpenDuet to open,
            longerBreathDuet to breath,
        )
        // How far in from the page's inner right a last end stands where, with a piano, hanging right takes the handle's round
        // past the corner's arc but not past the side: from a handle and the slack less what the card shows past the page, to
        // the corner's radius and half a handle less the same.
        val shows = StagePadding - OutlineWidth
        val arc = StageCorner - OutlineWidth
        val corner = (PartGeometry.HANDLE.dp + PartGeometry.SLACK.dp - shows)..(arc + (PartGeometry.HANDLE / 2).dp - shows)
        for (each in listOf(Layout.UPRIGHT, Layout.SIDEWAYS, Layout.SIDEWAYS_800, Layout.SIDEWAYS_640)) {
            on(each)
            for ((tune, chosen) in cases) {
                set { FluteUiState(score = tune, chosenPart = chosen) }
                val page = bounds(node(FLUTE_PAGE_TAG))
                val shows = page.bottom - OutlineWidth
                val ends = when {
                    tune === longerBreathDuet -> "at the end, a breath after it"
                    chosen === closed -> "at the end, a bar line after it"
                    chosen === open -> "at the end, no bar line after it"
                    else -> "E4 to G4"
                }
                val what = "${if (tune.piano.notes.isEmpty()) "flute alone" else "with a piano"}, $ends"
                // The row is at its end: the last end within a handle's reach of the card's side.
                val fromRight = pageInside().right - band().right
                if (chosen === closed) assertTrue("$each, $what: the part's end $fromRight from the page's right", fromRight < PartGeometry.HANDLE.dp)
                if (chosen === open && tune !== longerBreathDuet) {
                    assertTrue("$each, $what: the part's end $fromRight from the page's right", fromRight < 11.dp)
                }
                // The corner's window, upright and at 915 x 411, with a piano: the end the corner cuts by today's side rule.
                if ((each == Layout.UPRIGHT && tune === longerDuet) || (each == Layout.SIDEWAYS && tune === longerBreathDuet)) {
                    assertTrue("$each, $what: the part's end $fromRight in the corner's window $corner", fromRight in corner)
                }
                for (tag in listOf(PART_FIRST_HANDLE_TAG, PART_LAST_HANDLE_TAG)) {
                    val case = "$each, $what, $tag"
                    val box = bounds(node(tag))
                    val drawnTop = box.top + ((PartGeometry.TOUCH - PartGeometry.HANDLE) / 2).dp
                    val drawn = minOf(drawnTop + PartGeometry.HANDLE.dp, shows) - drawnTop
                    if (drawn < PartGeometry.HANDLE.dp - 0.5.dp) cut += "$case: drawn $drawn tall"
                    val drawnLeft = box.left + ((PartGeometry.TOUCH - PartGeometry.HANDLE) / 2).dp
                    val wide = minOf(drawnLeft + PartGeometry.HANDLE.dp, page.right - OutlineWidth) - maxOf(drawnLeft, page.left + OutlineWidth)
                    if (wide < PartGeometry.HANDLE.dp - 0.5.dp) cut += "$case: drawn $wide wide"
                    // The round past the bottom right corner's arc, whose middle stands the arc's radius in from both edges.
                    val dx = middle(box.left, box.right) - (page.right - OutlineWidth - arc)
                    val dy = box.top + (PartGeometry.TOUCH / 2).dp - (page.bottom - OutlineWidth - arc)
                    if (dx > 0.dp && dy > 0.dp) {
                        val out = sqrt(dx.value * dx.value + dy.value * dy.value) + PartGeometry.HANDLE / 2 - arc.value
                        if (out > 0.5f) cut += "$case: ${"%.2f".format(Locale.ROOT, out)} dp past the corner"
                    }
                }
            }
        }
        assertEquals("handles the card cuts", emptyList<String>(), cut)
    }

    @Test
    fun the_last_handle_hangs_left_of_its_end_where_the_cards_side_would_cut_it() {
        // As a phone's text handle turns at the screen's edge (the review of 2026-12-16): a one-step part on the tune's last
        // step, the row at its end, upright and on its side, flute alone and with a piano. Both handles hang left of their ends
        // in the first one's shape, the last one's point on the band's right corner.
        val last = ChosenPart(46, 46)
        show(FluteUiState(score = longerOpen, chosenPart = last))
        for (each in listOf(Layout.UPRIGHT, Layout.SIDEWAYS)) {
            on(each)
            for (tune in listOf(longerOpen, longerOpenDuet)) {
                set { FluteUiState(score = tune, chosenPart = last) }
                val case = "$each, ${if (tune === longerOpenDuet) "with a piano" else "flute alone"}"
                val band = band()
                val first = handle(PART_FIRST_HANDLE_TAG)
                val last = handle(PART_LAST_HANDLE_TAG)
                assertNear("$case: the first handle's middle, half a handle left of the band", band.left - (PartGeometry.HANDLE / 2).dp, middle(first.left, first.right), 1f)
                assertNear("$case: the last handle's middle, half a handle left of the band's end", band.right - (PartGeometry.HANDLE / 2).dp, middle(last.left, last.right), 1f)
            }
        }
        // A finger where both touch targets reach goes to the handle whose middle is the nearer ([PartGeometry.nearerIsFirst]):
        // on the 360 dp phone on its side, whose steps are 16 dp, a part of the last two steps, the last handle turned, has
        // its handles' targets 16 dp over each other. Just left of the middle between them the first handle takes the finger
        // and a step left moves the part's first end; just right of it the last handle, and its last end.
        on(Layout.SIDEWAYS_800)
        val two = ChosenPart(45, 46)
        set { FluteUiState(score = longerOpen, chosenPart = two) }
        val firstBox = handle(PART_FIRST_HANDLE_TAG)
        val lastBox = handle(PART_LAST_HANDLE_TAG)
        val band = band()
        assertNear("the last handle turned", band.right - (PartGeometry.HANDLE / 2).dp, middle(lastBox.left, lastBox.right), 1f)
        assertTrue("the touch targets overlap (${firstBox.right} over ${lastBox.left})", firstBox.right > lastBox.left)
        val between = middle(middle(firstBox.left, firstBox.right), middle(lastBox.left, lastBox.right))
        val step = (band.right - band.left) / 2
        val y = firstBox.top + (PartGeometry.TOUCH / 2).dp
        for ((x, moved) in listOf((between - 3.dp) to (46 to 44), (between + 3.dp) to (45 to 45))) {
            set { FluteUiState(score = longerOpen, chosenPart = two) }
            moves.clear()
            settles.clear()
            onPage { at ->
                down(at(x, y))
                moveTo(at(x - step, y))
                up()
            }
            assertEquals("a finger at $x (the middle between at $between): its handle's drag", listOf(moved), moves)
            assertEquals("a finger at $x: settled as a handle", listOf(PartHow.HANDLE), settles)
        }
        assertEquals("no writing opened", 0, writes)
    }

    @Test
    fun with_the_flute_alone_a_handle_stands_whole_above_the_strip() {
        // The band's foot is never lower than a handle over the 🎹 ＋ strip's top (the review of 2026-12-16: the duet's rule made
        // general): on the short pages it ends a little higher than under the names, at rest and in Play alike. On the 360 dp
        // tall phones on their side, and upright on the 360 x 560 tab, where the strip stands right under the flute's part.
        show(FluteUiState(score = eight, chosenPart = part))
        for (each in listOf(Layout.SIDEWAYS_800, Layout.SIDEWAYS_640, Layout.UPRIGHT_360)) {
            on(each)
            set { FluteUiState(score = eight, chosenPart = part) }
            val strip = bounds(node(PIANO_STRIP_TAG))
            if (each == Layout.UPRIGHT_360) assertNear("$each: the strip right under the flute's part", flute().bottom, strip.top, 1f)
            val foot = band().bottom
            assertTrue("$each: the band's foot ($foot) a handle over the strip's top (${strip.top})", foot <= strip.top - PartGeometry.HANDLE.dp + 0.5.dp)
            for (tag in listOf(PART_FIRST_HANDLE_TAG, PART_LAST_HANDLE_TAG)) {
                val box = handle(tag)
                val drawnBottom = box.top + ((PartGeometry.TOUCH - PartGeometry.HANDLE) / 2 + PartGeometry.HANDLE).dp
                assertTrue("$each, $tag: drawn down to $drawnBottom, the strip from ${strip.top}", drawnBottom <= strip.top + 0.5.dp)
                assertTrue("$each, $tag: its touch target ends at the strip's top (${box.bottom}, ${strip.top})", box.bottom <= strip.top + 0.5.dp)
            }
            set { playing(eight, at = 3) }
            assertNear("$each: in Play the band's foot stands where it stood", foot, band().bottom, 0.5f)
        }
    }

    @Test
    fun a_tap_on_the_strips_top_under_a_handle_adds_the_piano() {
        // The strip keeps every tap (the review of 2026-12-16): a handle's touch target ends at its top, on every flute-alone
        // page whose handles stand near it.
        show(FluteUiState(score = eight, chosenPart = part))
        for (each in listOf(Layout.UPRIGHT, Layout.SIDEWAYS, Layout.SIDEWAYS_800, Layout.SIDEWAYS_640, Layout.UPRIGHT_360)) {
            on(each)
            set { FluteUiState(score = eight, chosenPart = part) }
            opened.clear()
            val strip = bounds(node(PIANO_STRIP_TAG))
            for (tag in listOf(PART_FIRST_HANDLE_TAG, PART_LAST_HANDLE_TAG)) {
                val box = handle(tag)
                tapOnPage(middle(box.left, box.right), strip.top + 0.5.dp)
            }
            assertEquals("$each: each tap on the strip's top writes the piano", listOf(Part.PIANO, Part.PIANO), opened)
            assertEquals("$each: the part stays", part, state.value.chosenPart)
        }
        assertEquals("no part moved", emptyList<Pair<Int, Int>>(), moves)
    }

    @Test
    fun a_handle_out_of_view_is_out_of_view() {
        show(FluteUiState(score = longer, chosenPart = part))
        val clip = rowClip()
        // Dragged until E4, the part's first step, starts 10 dp left of the clip (F4 is in view to measure by): its handle
        // goes; G4's stays.
        dragLeftUntil("the first end past the clip") { step("F4").let { it.left - (it.right - it.left) } + 10.dp - clip }
        node(PART_FIRST_HANDLE_TAG).assertDoesNotExist()
        node(PART_LAST_HANDLE_TAG).assertExists()
    }

    @Test
    fun nothing_chooses_while_the_tune_runs() {
        show(playing(eight, at = 3))
        hold(step("G4").middle())
        assertNothingChosen("Play")
        node(PART_FIRST_HANDLE_TAG).assertDoesNotExist()
        node(PART_LAST_HANDLE_TAG).assertDoesNotExist()
        compose.onNodeWithContentDescription("G4, 1 beat", substring = true)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.CustomActions))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
    }

    /** The custom actions' labels a screen reader is offered on the quarter note [name]. */
    private fun actionsOn(name: String): List<String> =
        compose.onNodeWithContentDescription("$name, 1 beat", substring = true).fetchSemanticsNode().config
            .getOrElse(SemanticsActions.CustomActions) { emptyList() }.map { it.label }

    /** The screen reader's custom action [label] on the quarter note [name], through the test API, as a reader runs it. */
    @OptIn(ExperimentalTestApi::class)
    private fun act(name: String, label: String) {
        compose.onNodeWithContentDescription("$name, 1 beat", substring = true).performCustomAccessibilityActionWithLabel(label)
        compose.waitForIdle()
    }

    @Test
    fun a_step_offers_the_screen_reader_from_here_and_to_here() {
        show(FluteUiState(score = eight))
        assertEquals("no part: from here alone", listOf(FROM), actionsOn("G4"))
        compose.onNodeWithContentDescription("G4, 1 beat", substring = true)
            .assert(SemanticsMatcher("double tap and hold says from here") { it.config[SemanticsActions.OnLongClick].label == FROM })
        act("G4", FROM)
        assertEquals(listOf(4), froms)
        assertEquals(ChosenPart(4, 4), state.value.chosenPart)
        assertEquals("with a part: both", listOf(FROM, TO), actionsOn("D4"))
        act("B4", TO)
        assertEquals(listOf(6), tos)
        assertEquals(ChosenPart(4, 6), state.value.chosenPart)
        // TalkBack's double tap and hold is the long click: from here.
        compose.onNodeWithContentDescription("D4, 1 beat", substring = true).performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitForIdle()
        assertEquals(listOf(4, 1), froms)
        assertEquals(ChosenPart(1, 6), state.value.chosenPart)
        assertEquals("the reader's choices are no gesture's", emptyList<PartHow>(), settles)
        assertEquals("no writing opened", 0, writes)
        // In Croatian.
        inLanguage(CROATIAN)
        assertEquals(listOf("Odaberi dio odavde", "Završi dio ovdje"), compose.onAllNodesWithContentDescription("u odabranom dijelu", substring = true)
            .fetchSemanticsNodes().first().config[SemanticsActions.CustomActions].map { it.label })
        // And in the other four, from their own resources.
        for (language in APP_LOCALES.filter { it.language !in listOf("en", "hr") }) {
            inLanguage(language)
            val words = resources(language)
            assertEquals(
                "in ${language.language}",
                listOf(words.getString(R.string.flute_part_from), words.getString(R.string.flute_part_to)),
                compose.onAllNodesWithContentDescription(words.getString(R.string.flute_part_in), substring = true)
                    .fetchSemanticsNodes().first().config[SemanticsActions.CustomActions].map { it.label },
            )
        }
    }

    @Test
    fun a_steps_reader_actions_stand_through_a_recomposition_that_changes_none_of_them() {
        // A screen reader is told when a step's actions change: the page hands each step the same ones until the part or a
        // run changes them, whatever else recomposes it (here the host's new actions and a field the page does not show).
        show(FluteUiState(score = eight, chosenPart = part))
        fun held(): List<Any?> = compose.onNodeWithContentDescription("G4, 1 beat", substring = true).fetchSemanticsNode().config.let {
            it[SemanticsActions.CustomActions].map { action -> action.action } + it[SemanticsActions.OnLongClick].action
        }
        val before = held()
        compose.runOnIdle { state.value = state.value.copy(soundBusy = true) }
        compose.waitForIdle()
        val after = held()
        assertEquals("from here, to here and the long click", 3, after.size)
        before.zip(after).forEach { (was, now) -> assertSame("the same action", was, now) }
    }

    @Test
    fun a_step_in_the_part_says_it_is_in_the_chosen_part() {
        show(FluteUiState(score = eight, chosenPart = part))
        compose.onNodeWithContentDescription("E4, 1 beat", substring = true).assert(hasContentDescription("E4, 1 beat, in the chosen part"))
        compose.onNodeWithContentDescription("G4, 1 beat", substring = true).assert(hasContentDescription("G4, 1 beat, in the chosen part"))
        compose.onNodeWithContentDescription("A4, 1 beat", substring = true).assert(hasContentDescription("A4, 1 beat"))
        assertEquals("E4, F4 and G4", 3, compose.onAllNodesWithContentDescription(IN_PART, substring = true).fetchSemanticsNodes().size)
        // Upright the steps before the part stand behind the row's clip at rest; on its side the tune stands whole from its start.
        on(Layout.SIDEWAYS)
        compose.onNodeWithContentDescription("D4, 1 beat", substring = true).assert(hasContentDescription("D4, 1 beat"))
        on(Layout.UPRIGHT)
        inLanguage(CROATIAN)
        assertEquals("in Croatian", 3, compose.onAllNodesWithContentDescription("u odabranom dijelu", substring = true).fetchSemanticsNodes().size)
        for (language in APP_LOCALES.filter { it.language !in listOf("en", "hr") }) {
            inLanguage(language)
            assertEquals("in ${language.language}", 3, compose.onAllNodesWithContentDescription(resources(language).getString(R.string.flute_part_in), substring = true).fetchSemanticsNodes().size)
        }
        inLanguage(Locale.ENGLISH)
        // In Play the band's steps still say so; with no part none does.
        set { playing(eight, at = 3) }
        assertEquals("in Play", 3, compose.onAllNodesWithContentDescription(IN_PART, substring = true).fetchSemanticsNodes().size)
        set { FluteUiState(score = eight) }
        assertEquals("no part", 0, compose.onAllNodesWithContentDescription(IN_PART, substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun choosing_by_a_long_press_leaves_the_row_where_it_stands() {
        // At the tune's start, no place of the child's: the part's first step would be the page's place.
        show(FluteUiState(score = longer))
        val start = rowNow()
        hold(step("G4").middle())
        assertEquals(ChosenPart(4, 4), state.value.chosenPart)
        assertRowStill("a long press at the tune's start", start)
    }

    /**
     * A finger down at [at] (px on the screen), after the press's time when [press], then moved right [by] in 4 dp moves with a
     * frame between each, as a real finger's moves come, and lifted; the clock the test's own meanwhile.
     */
    private fun dragRightByFrames(at: Offset, by: Dp, press: Boolean) {
        var pressTime = 0L
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput {
            pressTime = viewConfiguration.longPressTimeoutMillis
            down(at)
        }
        compose.mainClock.advanceTimeBy(if (press) pressTime + 100 else 16)
        var x = 0.dp
        while (x < by) {
            x += 4.dp
            val to = at + Offset(px(x), 0f)
            compose.onRoot().performTouchInput { moveTo(to) }
            compose.mainClock.advanceTimeByFrame()
        }
        compose.onRoot().performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    @Test
    fun a_drag_inwards_from_the_rows_left_edge_on_the_first_handle_does_not_scroll_the_row() {
        // The page stands at the part's first step, its first handle over the clef, in the left edge's zone: a drag to the right
        // takes the part's first step off and never scrolls the row back (an edge counts for a finger moving towards it).
        show(FluteUiState(score = longer, chosenPart = ChosenPart(20, 22)))
        val before = rowNow()
        val box = handle(PART_FIRST_HANDLE_TAG)
        assertTrue("the handle's middle is in the left edge's zone", middle(box.left, box.right) < rowClip() + PartGeometry.EDGE_ZONE.dp)
        val step = stepInView(rowClip() - 2.dp).let { it.right - it.left }
        dragRightByFrames(Offset(px(middle(box.left, box.right)), px(middle(box.top, box.bottom))), step * 1.2f, press = false)
        assertTrue("the first end only ever moved in: $moves", moves.isNotEmpty() && moves.all { (other, to) -> other == 22 && to in 20..22 })
        assertEquals(ChosenPart(21, 22), state.value.chosenPart)
        assertEquals(listOf(PartHow.HANDLE), settles)
        assertRowStill("a drag in from the left edge", before)
    }

    @Test
    fun the_first_handle_held_at_the_rows_left_edge_scrolls_the_row_back_and_its_end_goes_earlier() {
        // ChosenPartGestureTest's device test of the same name, its finger moved 4 dp at a time with a frame between each: the
        // first handle over the clef, dragged left over it and held there, scrolls the row back and its end goes earlier.
        show(FluteUiState(score = longer, chosenPart = ChosenPart(20, 22)))
        val start = rowNow().first()
        val box = handle(PART_FIRST_HANDLE_TAG)
        val at = Offset(px(middle(box.left, box.right)), px(middle(box.top, box.bottom)))
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput { down(at) }
        compose.mainClock.advanceTimeByFrame()
        // Past the touch slop (16 dp on the JVM, 8 on most phones) towards the edge.
        var x = 0.dp
        while (x < 24.dp) {
            x += 4.dp
            val to = at - Offset(px(x), 0f)
            compose.onRoot().performTouchInput { moveTo(to) }
            compose.mainClock.advanceTimeByFrame()
        }
        val before = rowNow().first()
        // Held still over the clef for a second.
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue("the row scrolled back: ${rowNow().first()} from $before (at the start $start)", rowNow().first() < before - 100f)
        assertTrue("the first end went to earlier steps: $moves", moves.isNotEmpty() && moves.all { (other, to) -> other == 22 && to < 20 })
        compose.onRoot().performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals("the last end stays", 22, state.value.chosenPart?.last)
        assertTrue("the part starts earlier: ${state.value.chosenPart}", state.value.chosenPart!!.first < 20)
        assertEquals(listOf(PartHow.HANDLE), settles)
        assertEquals("no writing opened", 0, writes)
    }

    @Test
    fun a_long_press_in_the_rows_left_edge_then_a_drag_inwards_does_not_scroll_the_row() {
        // The same from a long press just right of the row's clip, deep in the edge's zone: the part grows to the right.
        show(FluteUiState(score = longer, chosenPart = ChosenPart(20, 22)))
        val before = rowNow()
        val step = stepInView(rowClip() - 2.dp)
        val at = rowClip() + 1.dp
        dragRightByFrames(Offset(px(at), px(middle(step.top, step.bottom))), (step.right - step.left) * 1.2f, press = true)
        val held = moves.first().first
        assertEquals("chosen alone first", held to held, moves.first())
        assertTrue("the far end only ever moved right: $moves", moves.all { (from, to) -> from == held && to >= held })
        assertTrue("the part grew to the right: ${state.value.chosenPart}", state.value.chosenPart!!.let { it.first == held && it.last > held })
        assertEquals(listOf(PartHow.HOLD), settles)
        assertRowStill("a long press in the left edge, then a drag in", before)
    }

    @Test
    fun choosing_by_a_long_press_in_the_middle_leaves_the_row_where_it_stands() {
        // The page standing in the middle, at a part's first step (no drag): a long press on a step further on.
        show(FluteUiState(score = longer, chosenPart = ChosenPart(20, 22)))
        val middle = rowNow()
        val further = stepInView(bounds(node(PART_BAND_TAG)).right + 40.dp)
        hold(further.middle())
        val chosen = state.value.chosenPart!!
        assertTrue("a step after the old part chosen alone: $chosen", chosen.first == chosen.last && chosen.first > 22)
        assertRowStill("a long press in the middle", middle)
    }

    @Test
    fun a_tap_on_the_clear_key_leaves_the_row_where_it_stands() {
        // The page standing at a part's first step in the middle of the tune: the ✕ takes the part and the row stays.
        show(FluteUiState(score = longer, chosenPart = ChosenPart(20, 22)))
        val middle = rowNow()
        tap(bounds(node(PART_CLEAR_TAG)).middle())
        assertEquals(1, clears)
        assertRowStill("the ✕", middle)
    }

    @Test
    fun a_screen_readers_choosing_leaves_the_row_where_it_stands() {
        show(FluteUiState(score = longer))
        val start = rowNow()
        act("G4", FROM)
        assertEquals(ChosenPart(4, 4), state.value.chosenPart)
        assertRowStill("from here on a step in view", start)
        act("B4", TO)
        assertEquals(ChosenPart(4, 5), state.value.chosenPart)
        assertRowStill("to here", start)
    }

    @Test
    fun a_long_press_under_an_open_drawer_or_the_microphone_card_chooses_nothing() {
        show(FluteUiState(score = eight))
        val g4 = step("G4").middle()
        for (drawer in FluteDrawer.entries) {
            set { copy(drawer = drawer) }
            hold(g4)
            assertNothingChosen("under the $drawer drawer")
        }
        set { copy(drawer = null, micDenied = true) }
        hold(g4)
        assertNothingChosen("under the microphone card")
        // With nothing over the page the same press chooses.
        set { copy(micDenied = false) }
        hold(g4)
        assertEquals(listOf(4 to 4), moves)
    }

    // ---- Play's count-in with a part (Task 7, the spec's call 5): the stones before its first step, the steps before it veiled ----

    /** Play of [tune] counting in to [counted] on its [stone] (null: beat one, the part begun), with the part's lead-in, as the view model runs it. */
    private fun countingIn(tune: Score, counted: ChosenPart, stone: Int?): FluteUiState {
        val played = Performance.scoreToPlay(tune)
        val leadIn = Timetable.ofPart(played.line.items, counted.steps, Pulse(100, tune.time), played.startAt).leadIn
        return FluteUiState(
            score = tune,
            playing = Playing(counted.first, stone = stone),
            playScore = played.takeIf { it != tune },
            chosenPart = counted,
            beatLead = leadIn,
        )
    }

    /** Play of [tune] counting in with no part, on its [stone], as the view model runs it. */
    private fun countingInWhole(tune: Score, stone: Int?): FluteUiState {
        val played = Performance.scoreToPlay(tune)
        val leadIn = Timetable.of(played.line.items, Pulse(100, tune.time), played.startAt).leadIn
        return FluteUiState(score = tune, playing = Playing(0, stone = stone), playScore = played.takeIf { it != tune }, beatLead = leadIn)
    }

    /** The stones shown, from the left. */
    private fun stones(): List<DpRect> {
        val nodes = compose.onAllNodesWithTag(LEAD_STONE_TAG, useUnmergedTree = true)
        return (0 until nodes.fetchSemanticsNodes().size).map { bounds(nodes[it]) }.sortedBy { it.left.value }
    }

    /** The veils over the steps before the part, from the top: the flute's, and with a piano the piano's. */
    private fun veils(): List<DpRect> {
        val nodes = compose.onAllNodesWithTag(PART_VEIL_TAG, useUnmergedTree = true)
        return (0 until nodes.fetchSemanticsNodes().size).map { bounds(nodes[it]) }.sortedBy { it.top.value }
    }

    private fun animal(): DpRect = bounds(compose.onNodeWithTag(WALKING_ANIMAL_TAG))

    private fun animalMiddle(): Dp = animal().let { middle(it.left, it.right) }

    /** One px of the screen, in dp. */
    private fun onePx(): Dp = (1f / compose.density.density).dp

    /** E5 F5 G5 of [long]: beat two of its third bar, so a bar and a click of stones, all over the steps before it. */
    private val lateInBar = ChosenPart(9, 11)

    @Test
    fun in_a_parts_count_in_the_stones_stand_before_its_first_step_over_the_veiled_steps() {
        show(countingIn(long, lateInBar, stone = 0))
        val leadIn = state.value.beatLead
        assertEquals("a bar and a click", 5, leadIn)
        for (dark in listOf(false, true)) {
            atNight(dark)
            for (stone in 0 until leadIn) {
                set { countingIn(long, lateInBar, stone) }
                val case = "${if (dark) "night" else "day"}, stone $stone"
                val s = scale(namesRow = true, marksRow = true)
                val first = step("E5").left
                val shown = stones()
                assertEquals("$case: the stones still ahead", leadIn - stone, shown.size)
                val middles = shown.map { middle(it.left, it.right) }
                // The last stone a beat's room before the part's first step, where a quarter's head would stand; a beat apart.
                assertNear("$case: the last stone", first - ((StaffGeometry.BEAT_WIDTH - StaffGeometry.HEAD_X) * s).dp, middles.last(), 1f)
                for (k in 1 until middles.size) assertNear("$case: a beat apart", (StaffGeometry.BEAT_WIDTH * s).dp, middles[k] - middles[k - 1], 1f)
                for (each in shown) assertTrue("$case: a stone $each in the row, off the clef", each.left >= rowClip() - 1.dp && each.right <= flute().right + 1.dp)
                // The animal on its stone; from the second stone on at the row's second place, the staff coming to it.
                assertNear("$case: the animal on its stone", middles.first(), animalMiddle(), 1f)
                if (stone > 0) {
                    val second = rowClip() + ((StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.RUN_PLACE) * s).dp
                    assertNear("$case: the animal at the second place", second, animalMiddle(), 1f)
                }
                // The veil: over the flute's row from its clip to the part's first step's left, the staff's whole height, and
                // never over the band, which starts at that step.
                val veil = veils().single()
                assertNear("$case: the veil from the row's clip", rowClip(), veil.left, 1f)
                assertNear("$case: to the part's first step", first, veil.right, 1f)
                assertNear("$case: from the flute's top", flute().top, veil.top, 0.5f)
                assertNear("$case: to its foot", flute().bottom, veil.bottom, 0.5f)
                // To the pixel: the veil ends where the band begins, never over it.
                assertEquals("$case: the veil stops at the band", band().left.value, veil.right.value, 0.01f)
            }
        }
    }

    @Test
    fun with_a_piano_the_veil_covers_the_pianos_lines_over_the_same_x() {
        // G4 to B4 of the duet, right after its bar line: a bar of stones over the first bar.
        val counted = ChosenPart(4, 6)
        show(countingIn(duet, counted, stone = 1))
        for (each in listOf(Layout.UPRIGHT, Layout.SIDEWAYS)) {
            on(each)
            for (dark in listOf(false, true)) {
                atNight(dark)
                val case = "$each, ${if (dark) "night" else "day"}"
                val namesRow = !each.sideways
                val clip = rowClip(namesRow = namesRow, marksRow = false)
                val first = step("G4").left
                val (flute, piano) = veils().also { assertEquals("$case: the flute's veil and the piano's", 2, it.size) }
                val lines = bounds(node(PIANO_STAFF_TAG))
                for ((what, veil) in listOf("the flute's" to flute, "the piano's" to piano)) {
                    assertNear("$case: $what veil from the row's clip", clip, veil.left, 1f)
                    assertNear("$case: $what veil to the part's first step", first, veil.right, 1f)
                    assertEquals("$case: $what veil stops at the band, to the pixel", band().left.value, veil.right.value, 0.01f)
                }
                assertEquals("$case: the two veils end on one pixel", flute.right.value, piano.right.value, 0.01f)
                assertNear("$case: the flute's veil is the flute's height", flute().top, flute.top, 0.5f)
                assertNear("$case: the piano's veil over the piano's lines", lines.top, piano.top, 0.5f)
                assertNear("$case: down to their foot", lines.bottom, piano.bottom, 0.5f)
            }
        }
    }

    @Test
    fun at_beat_one_the_veil_goes_and_the_animal_stands_on_the_parts_first_step() {
        show(countingIn(long, lateInBar, stone = 4))
        assertEquals("the last stone: one stone and its veil", 1, stones().size)
        assertEquals(1, veils().size)
        set { countingIn(long, lateInBar, stone = null) }
        assertEquals("beat one: no stone", 0, stones().size)
        assertEquals("beat one: no veil", 0, veils().size)
        val s = scale(namesRow = true, marksRow = true)
        assertNear("the animal on the part's first head", step("E5").left + (StaffGeometry.HEAD_X * s).dp, animalMiddle(), 1f)
        // The same with a piano: both veils go.
        set { countingIn(duet, ChosenPart(4, 6), stone = 3) }
        assertEquals(2, veils().size)
        set { countingIn(duet, ChosenPart(4, 6), stone = null) }
        assertEquals("beat one with a piano: no veil", 0, veils().size)
    }

    @Test
    fun a_part_early_in_the_tune_gets_the_room_its_stones_need() {
        // D4 to F4: a bar and a click of stones, and only C4 before the part to stand them over.
        val early = ChosenPart(1, 3)
        show(countingIn(eight, early, stone = 0))
        for (each in listOf(Layout.UPRIGHT, Layout.SIDEWAYS)) {
            on(each)
            set { countingIn(eight, early, stone = 0) }
            val s = scale(namesRow = true, marksRow = true)
            val shown = stones()
            assertEquals("$each: every stone shown", 5, shown.size)
            for (stone in shown) assertTrue("$each: the stone $stone in the row, off the clef", stone.left >= rowClip() - 1.dp && stone.right <= flute().right + 1.dp)
            // The first stone where the whole tune's first stone stands: the row's first place.
            val firstPlace = rowClip() + ((StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X) * s).dp
            assertNear("$each: the first stone at the row's first place", firstPlace, middle(shown.first().left, shown.first().right), 1f)
            assertNear("$each: the last a beat before D4", step("D4").left - ((StaffGeometry.BEAT_WIDTH - StaffGeometry.HEAD_X) * s).dp, middle(shown.last().left, shown.last().right), 1f)
            val veil = veils().single()
            assertNear("$each: the veil from the row's clip", rowClip(), veil.left, 1f)
            assertNear("$each: over C4, to D4's left", step("D4").left, veil.right, 1f)
        }
    }

    @Test
    fun a_part_at_the_tunes_start_counts_in_as_the_whole_tune_does() {
        val atStart = ChosenPart(0, 2)
        show(countingInWhole(eight, stone = 0))
        for (tune in listOf(eight, duet)) {
            for (stone in listOf(0, 1, 2, 3, null)) {
                set { countingInWhole(tune, stone) }
                val wholeStones = stones()
                val wholeAnimal = animal()
                set { countingIn(tune, atStart, stone) }
                val case = "${if (tune === duet) "with a piano" else "flute alone"}, stone $stone"
                assertEquals("$case: as many stones", wholeStones.size, stones().size)
                wholeStones.zip(stones()).forEach { (whole, part) -> assertSameBounds("$case: a stone", whole, part) }
                assertSameBounds("$case: the animal", wholeAnimal, animal())
                assertEquals("$case: nothing to veil", 0, veils().size)
            }
        }
    }

    /**
     * At beat one a part's row never slides back, after a bar line, a breath or on a step with its own sign: it slides on by the
     * one rule, as on any bar's first beat mid-tune, and the animal stands on the step's head, past what stands before it. On
     * tunes long enough to scroll on ([longer] and its kin): a row that cannot scroll there has the animal walk, as at a tune's end.
     */
    @Test
    fun at_beat_one_a_parts_row_never_slides_back_after_a_bar_line_a_breath_or_on_a_signed_step() {
        val q = HoldLength.QUARTER
        val rest = List(42) { note(69, q) }
        val breathed = score(listOf(note(60, q), note(62, q), Breath) + listOf(64, 65, 67, 71).map { note(it, q) } + rest)
        val signed = score(listOf(60, 62, 61, 65, 67, 71).map { note(it, q) } + rest)
        // (the tune, the part, its first step's sign room, what stands before it, the slide at beat one), dp at rest: the last
        // stone kept the step's start less 58 (two beats less a head), beat one keeps its head less 43.5 and what stands before
        // it past 5 dp.
        val cases = listOf(
            Triple("after a bar line", longer, ChosenPart(4, 6)) to (0f to StaffGeometry.BAR_SLOT),
            Triple("after a breath", breathed, ChosenPart(3, 4)) to (0f to StaffGeometry.BREATH_SLOT),
            Triple("on a signed step", signed, ChosenPart(2, 4)) to (StaffGeometry.ACCIDENTAL_ROOM to StaffGeometry.ACCIDENTAL_ROOM),
        )
        show(FluteUiState(score = longer))
        for ((what, room) in cases) {
            val (case, tune, counted) = what
            val (sign, between) = room
            val leadIn = countingIn(tune, counted, null).beatLead
            set { countingIn(tune, counted, stone = leadIn - 1) }
            val s = scale(namesRow = true, marksRow = true)
            val before = band().left
            set { countingIn(tune, counted, stone = null) }
            val after = band().left
            val slide = StaffGeometry.BEAT_WIDTH + sign - maxOf(0f, between - (StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP))
            assertTrue("$case: the row never slides back ($before to $after)", after <= before + onePx())
            assertNear("$case: it slides on as a bar's first beat does", (slide * s).dp, before - after, 1f)
            assertNear("$case: the animal on the step's head", after + ((sign + StaffGeometry.HEAD_X) * s).dp, animalMiddle(), 1f)
        }
    }

    /**
     * Listen to me over [counted] of [tune] on its [stone] (null: beat one, the part begun), as the view model runs it (stage 2,
     * plan Task 9): the run's timetable is the part's own, so its lead-in is Play's, and the animal stands on the first stone
     * from the start, then at the part's first step.
     */
    private fun listeningTo(tune: Score, counted: ChosenPart, stone: Int?): FluteUiState {
        val timetable = Timetable.ofPart(tune.line.items, counted.steps, Pulse(100, tune.time), tune.startAt)
        return FluteUiState(
            score = tune,
            chosenPart = counted,
            listening = Listening(index = counted.first, countIn = stone != null),
            beatPlace = Place(counted.first, Duration.ZERO, stone = stone),
            beatLead = timetable.leadIn,
        )
    }

    /**
     * Listen to me with a part (the spec's stage 2) shows what Play of the part shows while it runs: the band, the part's own
     * stones before its first step, the steps before it veiled until beat one, and the page at the part's first step. Its
     * page has no piano, so a duet's band is the flute's alone and one veil stands. Nothing chooses while it runs: no ✕, no
     * handles, no words.
     */
    @Test
    fun listen_to_mes_page_draws_the_band_and_counts_in_before_the_part() {
        show(listeningTo(long, lateInBar, stone = 0))
        assertEquals("a bar and a click, as Play's", countingIn(long, lateInBar, 0).beatLead, state.value.beatLead)
        for (stone in listOf(0, 1, 2, 3, 4, null)) {
            set { countingIn(long, lateInBar, stone) }
            val playStones = stones()
            val playAnimal = animal()
            val playVeils = veils()
            val playBand = band()
            val playFirst = step("E5")
            set { listeningTo(long, lateInBar, stone) }
            val case = "stone $stone"
            assertEquals("$case: as many stones as Play's", playStones.size, stones().size)
            playStones.zip(stones()).forEach { (play, listen) -> assertSameBounds("$case: a stone", play, listen) }
            assertSameBounds("$case: the animal", playAnimal, animal())
            assertEquals("$case: the veil until beat one", if (stone == null) 0 else 1, veils().size)
            assertEquals("$case: as Play's", playVeils.size, veils().size)
            playVeils.zip(veils()).forEach { (play, listen) -> assertSameBounds("$case: the veil", play, listen) }
            assertSameBounds("$case: the band", playBand, band())
            assertSameBounds("$case: the page at the part's first step", playFirst, step("E5"))
            node(PART_CLEAR_TAG).assertDoesNotExist()
            node(PART_FIRST_HANDLE_TAG).assertDoesNotExist()
            node(PART_LAST_HANDLE_TAG).assertDoesNotExist()
            node(PART_WORDS_TAG).assertDoesNotExist()
        }
        // The steps say they are in the part, as at rest and in Play.
        compose.onNodeWithContentDescription("E5, 1 beat, in the chosen part", substring = true).assertExists()
        // A run that ends by itself keeps its screen as it ran: the band and the part's place stand still, still no ✕ or handles.
        set { listeningTo(long, lateInBar, stone = null) }
        val runningBand = band()
        val runningFirst = step("E5")
        set { copy(listening = listening?.copy(index = null, ended = true)) }
        assertSameBounds("ended: the band", runningBand, band())
        assertSameBounds("ended: the part's place", runningFirst, step("E5"))
        node(PART_CLEAR_TAG).assertDoesNotExist()
        node(PART_FIRST_HANDLE_TAG).assertDoesNotExist()
        node(PART_LAST_HANDLE_TAG).assertDoesNotExist()

        // A duet: Listen to me's page is the flute's alone, so its band, stones and veil are those of the same flute line with no
        // piano, and its band's foot the flute alone's (no piano lines to reach through).
        val duetPart = ChosenPart(4, 6)
        for (stone in listOf(0, 3, null)) {
            set { listeningTo(eight, duetPart, stone) }
            val soloBand = band()
            val soloVeils = veils()
            val soloStones = stones()
            set { listeningTo(duet, duetPart, stone) }
            val case = "a duet, stone $stone"
            node(PIANO_STAFF_TAG).assertDoesNotExist()
            assertSameBounds("$case: the flute's band alone", soloBand, band())
            assertEquals("$case: one veil, the flute's", soloVeils.size, veils().size)
            assertTrue("$case: never a piano's veil", veils().size <= 1)
            soloVeils.zip(veils()).forEach { (solo, listen) -> assertSameBounds("$case: the veil", solo, listen) }
            soloStones.zip(stones()).forEach { (solo, listen) -> assertSameBounds("$case: a stone", solo, listen) }
        }

        // With no part chosen it counts in to the tune's start as before, with no band or veil.
        set { listeningTo(long, ChosenPart(0, long.line.items.lastIndex), stone = 0).copy(chosenPart = null) }
        node(PART_BAND_TAG).assertDoesNotExist()
        assertEquals(0, veils().size)
        assertEquals("the whole tune's bar of stones", 4, stones().size)
    }

    @Test
    fun the_veil_fades_the_steps_before_the_part_in_the_cards_colour_under_the_stones() {
        needsDevice()
        show(countingIn(duet, ChosenPart(4, 6), stone = 1))
        for (dark in listOf(false, true)) {
            atNight(dark)
            val colors = if (dark) DarkFluteColors else LightFluteColors
            val light = if (dark) "night" else "day"
            // The card's colour at the veil's share over the staff's ink: what the ink under the veil shows as.
            val faded = Color(
                red = colors.card.red * PartGeometry.VEIL + colors.text.red * (1 - PartGeometry.VEIL),
                green = colors.card.green * PartGeometry.VEIL + colors.text.green * (1 - PartGeometry.VEIL),
                blue = colors.card.blue * PartGeometry.VEIL + colors.text.blue * (1 - PartGeometry.VEIL),
            )
            val (flute, piano) = veils()
            val s = scale(namesRow = true, marksRow = false)
            // Under the stones and the animal, which stand in the room over the staff: the staff's lines, the notes and their
            // names before the part.
            val under = flute.top + (StaffGeometry.stoneTop(s) + (StaffGeometry.STONE_HEIGHT + 2f) * s).dp
            for ((what, area) in listOf("the flute's" to DpRect(flute.left + 1.dp, under, flute.right - 1.dp, flute.bottom), "the piano's" to piano.inset(1.dp))) {
                val ink = count(area) { it.isNear(colors.text, 0.06f) }
                val veiled = count(area) { it.isNear(faded, 0.04f) }
                assertEquals("$light: no ink shows under $what veil", 0, ink)
                assertTrue("$light: the ink under $what veil shows faded ($veiled px)", veiled > 100)
            }
            // Past it, on the part, the ink is the staff's own.
            val band = band()
            val onPart = count(DpRect(band.left + 4.dp, under, band.right - 4.dp, flute.bottom)) { it.isNear(colors.text, 0.06f) }
            assertTrue("$light: the part's ink is whole ($onPart px)", onPart > 500)
            // The stones stand over the veil in their own colour.
            val stoneColour = stones().sumOf { stone -> count(stone.inset(1.dp)) { it.isNear(colors.border, 0.04f) } }
            assertTrue("$light: the stones stand over the veil ($stoneColour px)", stoneColour > 100)
        }
    }

    @Test
    fun a_stop_on_a_stone_shows_the_page_at_the_parts_first_step() {
        show(FluteUiState(score = long, chosenPart = lateInBar))
        val atRest = step("E5").left
        set { countingIn(long, lateInBar, stone = 2) }
        assertTrue("the count-in moved the row (${step("E5").left}, at rest $atRest)", (step("E5").left - atRest).value > 4f)
        set { FluteUiState(score = long, chosenPart = lateInBar) }
        assertNear("after Stop E5 stands where it stood at rest", atRest, step("E5").left, 1f)
        // With no part a Stop on a stone still shows the tune's start: another tune, as the Stop above holds [long] at E5.
        set { FluteUiState(score = longer) }
        val start = step("C4").left
        set { countingInWhole(longer, stone = 2) }
        assertTrue("the count-in moved the row", (step("C4").left - start).value > 4f)
        set { FluteUiState(score = longer) }
        assertNear("no part: the tune's start", start, step("C4").left, 1f)
        // With a piano, and on its side, flute alone and with a piano: tunes long enough to scroll the part's first step to the
        // clip, read by the band's left, which starts at it, at rest and in the count-in alike.
        for ((each, tune) in listOf(Layout.UPRIGHT to longerDuet, Layout.SIDEWAYS to longer, Layout.SIDEWAYS to longerDuet)) {
            val case = "$each, ${if (tune === longerDuet) "with a piano" else "flute alone"}"
            on(each)
            // Another tune first: the place a Stop left stays until the tune changes, and [longerDuet]'s flute is [longer]'s.
            set { FluteUiState(score = eight) }
            set { FluteUiState(score = tune, chosenPart = lateInBar) }
            val bandAtRest = band().left
            assertNear("$case: at rest the part's first step at the clip", rowClip(namesRow = !(each.sideways && tune === longerDuet), marksRow = tune === longer), bandAtRest, 1f)
            set { countingIn(tune, lateInBar, stone = 2) }
            assertTrue("$case: the count-in moved the row (${band().left}, at rest $bandAtRest)", (band().left - bandAtRest).value > 4f)
            set { FluteUiState(score = tune, chosenPart = lateInBar) }
            assertNear("$case: after Stop the band stands where it stood at rest", bandAtRest, band().left, 1f)
        }
    }

    /**
     * Listen to me's twin of [a_stop_on_a_stone_shows_the_page_at_the_parts_first_step] (the stage 2 gate, M1; ruled
     * 2026-12-16): a Stop on a stone of its count-in shows the page at the part's first step, as Play's does, from rest and
     * back. With a piano Listen to me's page is the flute's alone at its own size, and the Stop brings the duet's page back:
     * the part's first step stands at the clip there all the same.
     */
    @Test
    fun a_stop_on_a_stone_in_listen_to_me_shows_the_page_at_the_parts_first_step() {
        show(FluteUiState(score = long, chosenPart = lateInBar))
        val atRest = step("E5").left
        set { listeningTo(long, lateInBar, stone = 2) }
        assertTrue("the count-in moved the row (${step("E5").left}, at rest $atRest)", (step("E5").left - atRest).value > 4f)
        set { FluteUiState(score = long, chosenPart = lateInBar) }
        assertNear("after Stop E5 stands where it stood at rest", atRest, step("E5").left, 1f)
        // With no part a Stop on a stone still shows the tune's start: another tune, as the Stop above holds [long] at E5.
        set { FluteUiState(score = longer) }
        val start = step("C4").left
        set { listeningTo(longer, ChosenPart(0, longer.line.items.lastIndex), stone = 2).copy(chosenPart = null) }
        assertTrue("the count-in moved the row", (step("C4").left - start).value > 4f)
        set { FluteUiState(score = longer) }
        assertNear("no part: the tune's start", start, step("C4").left, 1f)
        // With a piano, and on its side, flute alone and with a piano, as Play's test does: the band's left, which starts at
        // the part's first step, at rest, in the count-in (the flute's own page with a piano) and after Stop.
        for ((each, tune) in listOf(Layout.UPRIGHT to longerDuet, Layout.SIDEWAYS to longer, Layout.SIDEWAYS to longerDuet)) {
            val case = "$each, ${if (tune === longerDuet) "with a piano" else "flute alone"}"
            on(each)
            // Another tune first: the place a Stop left stays until the tune changes, and [longerDuet]'s flute is [longer]'s.
            set { FluteUiState(score = eight) }
            set { FluteUiState(score = tune, chosenPart = lateInBar) }
            val bandAtRest = band().left
            assertNear("$case: at rest the part's first step at the clip", rowClip(namesRow = !(each.sideways && tune === longerDuet), marksRow = tune === longer), bandAtRest, 1f)
            set { listeningTo(tune, lateInBar, stone = 2) }
            node(PIANO_STAFF_TAG).assertDoesNotExist()
            assertTrue("$case: the count-in moved the row (${band().left}, at rest $bandAtRest)", (band().left - bandAtRest).value > 4f)
            set { FluteUiState(score = tune, chosenPart = lateInBar) }
            if (tune === longerDuet) node(PIANO_STAFF_TAG).assertExists()
            assertNear("$case: after Stop the band stands where it stood at rest", bandAtRest, band().left, 1f)
        }
    }

    /** The rightmost step box of the flute's row in view: at a tune's end, its last step. */
    private fun lastStep(): DpRect {
        val nodes = compose.onAllNodesWithContentDescription(", 1 beat", substring = true)
        return (0 until nodes.fetchSemanticsNodes().size).map { bounds(nodes[it]) }.maxBy { it.right.value }
    }

    /**
     * A part of a tune's last notes, played to its end or stopped on its beat one, alone and with a piano: the row scrolls past the
     * part's end only as far as it does at a tune's end (the spec), and the animal walks where it cannot scroll on. In Play and
     * after it the steps stand as they do in the whole tune's Play at that step and after it; after Play they stand where Play
     * left them, within the running end room's difference from the rest one. On its first stone every stone of the part is in the
     * row's view.
     */
    @Test
    fun a_part_of_the_tunes_last_notes_stands_where_play_left_it_as_the_whole_tunes_does() {
        show(FluteUiState(score = longerOpen))
        for (each in listOf(Layout.UPRIGHT, Layout.SIDEWAYS)) {
            on(each)
            val tunes = listOf("longerOpen" to longerOpen, "long" to long, "longerOpenDuet" to longerOpenDuet)
            for ((name, tune) in tunes) {
                val counted = ChosenPart(tune.line.items.size - 3, tune.line.items.size - 1)
                // The flute alone keeps its names and marks rows; with a piano no marks row, and on its side no names row.
                val duet = tune.piano.notes.isNotEmpty()
                val namesRow = !(duet && each.sideways)
                val marksRow = !duet
                for (stopAt in listOf(counted.last, counted.first)) {
                    val case = "$each, $name ${counted.first}..${counted.last}, " + if (stopAt == counted.last) "to its end" else "stopped on beat one"
                    // The whole tune's Play at that step, then its end.
                    set { FluteUiState(score = tune) }
                    set { countingInWhole(tune, stone = 0) }
                    set { countingInWhole(tune, stone = null).copy(playing = Playing(stopAt)) }
                    val wholePlaying = lastStep()
                    set { FluteUiState(score = tune) }
                    val wholeAfter = lastStep()
                    // The part's Play over its stones to that step, then its end.
                    set { FluteUiState(score = tune, chosenPart = counted) }
                    val leadIn = countingIn(tune, counted, null).beatLead
                    for (stone in 0 until leadIn) {
                        set { countingIn(tune, counted, stone) }
                        if (stone == 0) {
                            val shown = stones()
                            assertEquals("$case: every stone shown on the first", leadIn, shown.size)
                            val clip = rowClip(namesRow, marksRow)
                            val at = scale(namesRow, marksRow)
                            // Where the row can scroll there the first stands at its first place, else further on (the animal
                            // walks, as over a tune's last notes, its row ending at the tune's end): none cut at the row's left,
                            // and all of them in its view where they fit it from its first place. Seven stones (long's G5, a bar
                            // and the three clicks to beat four) do not fit a phone's upright row: from the first place the last
                            // stands past its right edge, as a whole tune's pickup of seven does (`rowPx`).
                            val firstPlace = clip + ((StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X) * at).dp
                            val reach = firstPlace + (((leadIn - 1) * StaffGeometry.BEAT_WIDTH + StaffGeometry.STONE_WIDTH / 2) * at).dp
                            val fits = reach <= flute().right
                            if (!fits) assertNear("$case: the first stone at the row's first place", firstPlace, middle(shown.first().left, shown.first().right), 1f)
                            for (box in shown) {
                                assertTrue("$case: the stone $box not cut at the row's left ($clip)", box.left >= clip - 1.dp)
                                if (fits) assertTrue("$case: the stone $box in the row's view (to ${flute().right})", box.right <= flute().right + 1.dp)
                            }
                        }
                    }
                    for (at in counted.first..stopAt) set { countingIn(tune, counted, null).copy(playing = Playing(at)) }
                    val partPlaying = lastStep()
                    set { FluteUiState(score = tune, chosenPart = counted) }
                    val partAfter = lastStep()
                    val s = scale(namesRow, marksRow)
                    assertNear("$case: in Play the steps stand as the whole tune's", wholePlaying.right, partPlaying.right, 1f)
                    assertNear("$case: after it as the whole tune's", wholeAfter.right, partAfter.right, 1f)
                    // The running end room less the rest one, and two px for their rounding and the row's (the whole tune's
                    // steps move as much, held above to the dp: 22 px of 20.5 sideways with a piano at 2.625 px a dp).
                    val pads = ((StaffGeometry.endPadding(running = true) - StaffGeometry.endPadding(running = false)) * s).dp
                    assertTrue(
                        "$case: where Play left them (${partPlaying.right} to ${partAfter.right})",
                        abs((partAfter.right - partPlaying.right).value) <= (pads + onePx() * 2).value,
                    )
                }
            }
        }
    }

    /**
     * A part's count-in stands on its first stone at once, as the whole tune's stones come at once: the row does not slide there
     * from the part's first step, where it stood at rest, and no animation runs.
     */
    @Test
    fun a_parts_count_in_stands_on_its_first_stone_at_once() {
        show(FluteUiState(score = long, chosenPart = lateInBar))
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle { state.value = countingIn(long, lateInBar, stone = 0) }
            // Frame by frame until the stones are drawn (the second frame on the JVM: the first recomposes).
            var frames = 0
            while (stones().isEmpty() && frames < 3) {
                compose.mainClock.advanceTimeByFrame()
                frames++
            }
            val s = scale(namesRow = true, marksRow = true)
            val firstPlace = rowClip() + ((StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X) * s).dp
            val first = stones().first()
            val stone = middle(first.left, first.right)
            assertNear("the first stone at the row's first place in the frame the stones come ($frames)", firstPlace, stone, 1f)
            assertNear("the animal on it", firstPlace, animalMiddle(), 1f)
            val e5 = step("E5").left
            compose.mainClock.advanceTimeBy(1_000)
            assertNear("no slide runs after it: the stone stays", stone, stones().first().let { middle(it.left, it.right) }, 0.5f)
            assertNear("and the steps", e5, step("E5").left, 0.5f)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    /** The band stands from [first]'s step box left to [last]'s right. */
    private fun assertBandOn(first: String, last: String) {
        val band = band()
        assertNear("the band starts at $first's left", step(first).left, band.left, 1f)
        assertNear("the band ends at $last's right", step(last).right, band.right, 1f)
    }

    /** No words, and nothing of them left behind: no node with their tag or their text, in any language. */
    private fun assertNoWords(case: String) {
        assertEquals("$case: no words' node", 0, compose.onAllNodesWithTag(PART_WORDS_TAG, useUnmergedTree = true).fetchSemanticsNodes().size)
        for (words in APP_LOCALES.map(::hintIn)) {
            assertEquals("$case: no \"$words\"", 0, compose.onAllNodesWithText(words, useUnmergedTree = true).fetchSemanticsNodes().size)
        }
    }

    /** How many of the screen's pixels in [area] pass [test]. */
    private fun count(area: DpRect, test: (Color) -> Boolean): Int {
        val screen = compose.onRoot().captureToImage().toPixelMap()
        val density = compose.density.density
        var n = 0
        for (x in (area.left.value * density).toInt() until (area.right.value * density).toInt()) {
            for (y in (area.top.value * density).toInt() until (area.bottom.value * density).toInt()) {
                if (x in 0 until screen.width && y in 0 until screen.height && test(screen[x, y])) n++
            }
        }
        return n
    }

    private fun DpRect.inset(by: Dp) = DpRect(left + by, top + by, right - by, bottom - by)

    /** Internal, so the first screen's other tests read the words from here ([FirstScreenFocusTest]). */
    internal companion object {
        const val HINT = "👆 Tap to change, hold to pick a part"
        const val HINT_HR = "👆 Dodirneš i mijenjaš, držiš i biraš dio"
        const val FROM = "Choose a part from here"
        const val TO = "End the part here"
        const val IN_PART = ", in the chosen part"
        val CROATIAN: Locale = Locale.forLanguageTag("hr")

        /** Eight quarter notes from c¹, each its own name: two bars of 4/4. */
        val eight: Score = score(listOf(60, 62, 64, 65, 67, 69, 71, 72).map { note(it, HoldLength.QUARTER) })

        /** C4 D4, a breath, E4 F4: a breath's room on the row (steps 0, 1, the breath 2, then 3 and 4). */
        val breathing: Score = score(
            note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), Breath, note(64, HoldLength.QUARTER), note(65, HoldLength.QUARTER),
        )

        /** A bar of four quarter notes from c¹ over a whole note in the piano's lower hand: a row shorter than any page. */
        val barDuet: Score = score(listOf(60, 62, 64, 65).map { note(it, HoldLength.QUARTER) }).copy(
            piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime(0), PianoTime(4 * PianoTime.PER_QUARTER), Hand.LOWER))),
        )

        /** [barDuet]'s bar over a whole note a bar in the piano's lower hand for two bars: the piano goes on a bar past the flute. */
        val barOutro: Score = barDuet.copy(
            piano = PianoPart.of(
                (0 until 2).map { bar ->
                    PianoNote(Pitch.of(48), PianoTime(bar * 4 * PianoTime.PER_QUARTER), PianoTime(4 * PianoTime.PER_QUARTER), Hand.LOWER)
                },
            ),
        )

        /** [eight] over a whole note a bar in the piano's lower hand for eight bars: the piano goes on six bars past the flute. */
        val eightOutro: Score = eight.copy(
            piano = PianoPart.of(
                (0 until 8).map { bar ->
                    PianoNote(Pitch.of(48), PianoTime(bar * 4 * PianoTime.PER_QUARTER), PianoTime(4 * PianoTime.PER_QUARTER), Hand.LOWER)
                },
            ),
        )

        /** A whole note a bar in the piano's lower hand under [eight]. */
        val eightPiano: PianoPart = PianoPart.of(
            listOf(48, 50).mapIndexed { bar, midi ->
                PianoNote(Pitch.of(midi), PianoTime(bar * 4 * PianoTime.PER_QUARTER), PianoTime(4 * PianoTime.PER_QUARTER), Hand.LOWER)
            },
        )

        val duet: Score = eight.copy(piano = eightPiano)

        /**
         * [eight] over a whole note a bar of F6 in the piano's upper hand, the highest it draws (`PianoPage.HIGHEST_PLACE`, over
         * three ledger lines): the lines at their closest.
         */
        val highDuet: Score = eight.copy(piano = wholeNotes(89 to Hand.UPPER))

        /** [eight] over a whole note a bar of G1 in the piano's lower hand, the lowest it draws (`PianoPage.LOWEST_PLACE`). */
        val lowDuet: Score = eight.copy(piano = wholeNotes(31 to Hand.LOWER))

        /** Both: F6 over G1, a bar each. */
        val wideDuet: Score = eight.copy(piano = wholeNotes(89 to Hand.UPPER, 31 to Hand.LOWER))

        /** A whole note a bar in each hand given, for the two bars of [eight]. */
        fun wholeNotes(vararg notes: Pair<Int, Hand>): PianoPart = PianoPart.of(
            (0 until 2).flatMap { bar ->
                notes.map { (midi, hand) ->
                    PianoNote(Pitch.of(midi), PianoTime(bar * 4 * PianoTime.PER_QUARTER), PianoTime(4 * PianoTime.PER_QUARTER), hand)
                }
            },
        )

        /** FluteFirstScreenTest's `long`: fourteen quarter notes from c¹, each its own name, long enough to scroll on any phone. */
        val long: Score = score((0 until 14).map { note(listOf(60, 62, 64, 65, 67, 69, 71)[it % 7] + 12 * (it / 7), HoldLength.QUARTER) })

        /**
         * Forty-eight quarter notes, twelve bars, long enough to scroll on every phone, on its side too ([long] stands whole
         * there): c¹ d¹ e¹ f¹ g¹ h¹, each its own name, then a¹ to the end.
         */
        val longer: Score = score((listOf(60, 62, 64, 65, 67, 71) + List(42) { 69 }).map { note(it, HoldLength.QUARTER) })

        /** [longer] with a whole note a bar in the piano's lower hand. */
        val longerDuet: Score = longer.copy(
            piano = PianoPart.of(
                (0 until 12).map { bar ->
                    PianoNote(Pitch.of(48), PianoTime(bar * 4 * PianoTime.PER_QUARTER), PianoTime(4 * PianoTime.PER_QUARTER), Hand.LOWER)
                },
            ),
        )

        /** A bar of rests and nothing else: one silence, a whole bar. */
        val restsOnly: Score = score(rest(HoldLength.WHOLE))

        /**
         * [longer] less its last note: its last bar holds three beats, so no bar line ends the row, and at the row's end its last
         * step stands at the row's end room, a few dp from the page's right.
         */
        val longerOpen: Score = score((listOf(60, 62, 64, 65, 67, 71) + List(41) { 69 }).map { note(it, HoldLength.QUARTER) })

        /** [longerOpen] over a whole note a bar for its eleven full bars: the piano ends before the flute, so it adds no rest. */
        val longerOpenDuet: Score = longerOpen.copy(
            piano = PianoPart.of(
                (0 until 11).map { bar ->
                    PianoNote(Pitch.of(48), PianoTime(bar * 4 * PianoTime.PER_QUARTER), PianoTime(4 * PianoTime.PER_QUARTER), Hand.LOWER)
                },
            ),
        )

        /**
         * [longerOpenDuet] with a breath after its last note: the part ending on that note has the breath's room after it, so at
         * 915 x 411 its end stands within the card's round corner's reach (the review of 2026-12-16, continued).
         */
        val longerBreathDuet: Score = score(longerOpen.line.items + Breath).copy(piano = longerOpenDuet.piano)

        /** Two eighths in the first bar's third beat, E4 slurred to F4 and beamed with it, then long enough to scroll anywhere. */
        val crossing: Score = score(
            listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), note(64, HoldLength.EIGHTH, joined = true), note(65, HoldLength.EIGHTH)) +
                listOf(67, 71).map { note(it, HoldLength.QUARTER) } + List(40) { note(69, HoldLength.QUARTER) },
        )

        /** A flute tune up to c⁴, the flute's top: the staff makes room over it and stands smaller. */
        val toC4: Score = score(listOf(60, 72, 84, 96).map { note(it, HoldLength.QUARTER) })

        /** [toC4] with a loudness and a staccato under its low C and a fermata over its c⁴: the most room under and over, the smallest staff. */
        val toC4Marked: Score = score(
            listOf(note(60, HoldLength.QUARTER).copy(marks = Marks(articulations = setOf(Articulation.STACCATO), loudness = Loudness.FF, hairpin = Hairpin.CRESCENDO))) +
                listOf(72, 84).map { note(it, HoldLength.QUARTER) } + note(96, HoldLength.QUARTER).copy(marks = Marks(fermata = true)),
        )

        /** E4 to G4: two steps of the first bar and the first of the second. */
        val part = ChosenPart(2, 4)
    }
}
