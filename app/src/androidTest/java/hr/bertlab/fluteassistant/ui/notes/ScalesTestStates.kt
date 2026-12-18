// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.PlayedNote
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleLine
import hr.bertlab.fluteassistant.domain.notes.ScaleMark
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.ScaleTurn
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.roundEndInset
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The scales game as the screen gets it, for the screen tests (the upright ones, the sideways ones and the tablets'): [item]'s round
 * (by default [key]'s scale, or its arpeggio for [shape] `ARPEGGIO`; since 2026-12-04 any thing, a chromatic scale or a seventh too)
 * in [mode] (read by a minor scale only; by default the thing's own, the natural minor for a minor key and the major's for the rest,
 * since 2026-12-04, so a minor key's round is never asked in the major's mode) over [span], with [played] notes played, the first [firstTries] at the first try (all of them
 * by default) and the rest at the second, [misses] on the note asked and the round over once it [over]. What the phone says of the
 * microphone is not the game's state: a test hands `NotesContent` a `MicAccess` for that.
 */
internal fun scalesUiState(
    key: ScaleKey = ScaleKey.G_MAJOR,
    mode: Mode? = null,
    span: Span = Span.OCTAVE,
    shape: Shape = Shape.SCALE,
    item: ScaleItem = if (shape == Shape.ARPEGGIO) KeyArpeggio(key) else KeyScale(key),
    played: Int = 0,
    misses: Int = 0,
    missCount: Int = misses,
    over: Boolean = false,
    summaryUp: Boolean = false,
    firstTries: Int? = null,
    failed: Boolean = false,
    progress: ScaleProgress = ScaleProgress.EMPTY,
    startProgress: ScaleProgress = progress,
    choice: ScaleChoice = ScaleChoice.DEFAULT,
): ScaleUiState {
    // A default can read only the parameters before it, and [item] comes after [mode]: the thing's own mode is worked out here.
    val scale = item.scale(span, mode ?: if (item.minor) Mode.NATURAL_MINOR else Mode.MAJOR)
    val notes = ScaleNotes.of(scale)
    val count = if (over) notes.size else played
    val round = ScaleState(
        notes = notes,
        played = notes.take(count).mapIndexed { index, pitch ->
            PlayedNote(pitch, pitch.midi, if (firstTries == null || index < firstTries) ScaleMark.FIRST else ScaleMark.SECOND)
        },
        misses = if (over) 0 else misses,
        missCount = missCount,
    )
    return ScaleUiState(
        turn = ScaleTurn(item, scale), round = round, choice = choice, progress = progress, startProgress = startProgress,
        summaryUp = summaryUp, micFailed = failed,
    )
}

/**
 * The name button's lines to hold whole, each a round's state, its title and its second line (2026-12-07): every second line a seventh
 * can have, dominant and diminished over one octave and over two, and the longest titles of the other kinds with their lines. On the
 * emulator "dominantni, jedna oktava" lost "oktava" at 360 dp, where only the two-octave line was held, which had been thought the
 * longest ("jedna" is wider than "dvije").
 */
internal val nameButtonLines: Map<Locale, List<Triple<ScaleUiState, String, String>>> = mapOf(
    Locale.ENGLISH to listOf(
        Triple(scalesUiState(item = SeventhChord.DOMINANT_IN_G, span = Span.OCTAVE), "Seventh in G", "dominant, one octave"),
        Triple(scalesUiState(item = SeventhChord.DOMINANT_IN_G, span = Span.TWO_OCTAVES), "Seventh in G", "dominant, two octaves"),
        Triple(scalesUiState(item = SeventhChord.DIMINISHED_FROM_E_FLAT, span = Span.OCTAVE), "Seventh from E♭", "diminished, one octave"),
        Triple(scalesUiState(item = SeventhChord.DIMINISHED_FROM_E_FLAT, span = Span.TWO_OCTAVES), "Seventh from E♭", "diminished, two octaves"),
        Triple(scalesUiState(key = ScaleKey.E_MINOR, mode = Mode.HARMONIC_MINOR, span = Span.TWELFTH), "E minor, harmonic", "a twelfth"),
        Triple(scalesUiState(key = ScaleKey.F_SHARP_MINOR, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES), "F♯ minor, harmonic", "two octaves"),
        Triple(scalesUiState(item = ChromaticScale.FROM_C_SHARP, span = Span.TWO_OCTAVES), "Chromatic from C♯", "two octaves"),
    ),
    Locale.forLanguageTag("hr") to listOf(
        Triple(scalesUiState(item = SeventhChord.DOMINANT_IN_G, span = Span.OCTAVE), "Septakord u G-duru", "dominantni, jedna oktava"),
        Triple(scalesUiState(item = SeventhChord.DOMINANT_IN_G, span = Span.TWO_OCTAVES), "Septakord u G-duru", "dominantni, dvije oktave"),
        Triple(scalesUiState(item = SeventhChord.DIMINISHED_FROM_E_FLAT, span = Span.OCTAVE), "Septakord od es", "smanjeni, jedna oktava"),
        Triple(scalesUiState(item = SeventhChord.DIMINISHED_FROM_E_FLAT, span = Span.TWO_OCTAVES), "Septakord od es", "smanjeni, dvije oktave"),
        Triple(scalesUiState(key = ScaleKey.E_MINOR, mode = Mode.HARMONIC_MINOR, span = Span.TWELFTH), "e-mol, harmonijska", "duodecima"),
        Triple(scalesUiState(key = ScaleKey.F_SHARP_MINOR, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES), "fis-mol, harmonijska", "dvije oktave"),
        Triple(scalesUiState(item = ChromaticScale.FROM_C_SHARP, span = Span.TWO_OCTAVES), "Kromatska od cis", "dvije oktave"),
    ),
)

/**
 * [nameButtonLines] in [locale]: English and Croatian as typed above (the Croatian words are asserted as they are), any other language of
 * the app (since 2026-12-17: German, Spanish, Italian and French) the same states with the title and the second line read from that
 * language's own resources, as the name button works them out ([scaleTitle], [scaleRangeWords]).
 */
internal fun nameButtonLinesIn(locale: Locale): List<Triple<ScaleUiState, String, String>> = nameButtonLines[locale] ?: run {
    val resources = notesResources(locale)
    nameButtonLines.getValue(Locale.ENGLISH).map { (state, _, _) ->
        Triple(state, scaleTitle(resources, state.turn.item, form = state.turn.scale.mode), scaleRangeWords(resources, state.turn.item, state.turn.scale.span))
    }
}

/** How far in from the bars' box the first bar's drawn edge stands, across and up: the bar 1 dp in, less half its 1.2 dp stroke. */
private val BAR_DRAWN_IN = 0.4.dp

/** How far below a line's top its letters' tops stand, as a share of its ascent: about a capital's height over the baseline. */
private const val LETTERS_TOP = 0.3f

/**
 * The name button's lines keep clear of its rounded ends (2026-12-04; upright and on its side): each of [words] (the title's text node,
 * the second line's) 1 dp from the outline's inner edge at its letters' top and at their foot, where its line ends (since 2026-12-08: at
 * the box's middle height, which this checked before, the curve is furthest from the words, and on the emulator the last "a" of
 * "dominantni, jedna oktava" came within 0.4 dp of the outline at its foot), and the first of the [bars] 1 dp at its foot, its edge as
 * drawn (0.4 dp in from the bars' left edge and 0.4 up from their bottom: the bar 1 dp in and 1 up, its stroke's half outside it)
 * ([roundEndInset], to the inner edge since 2026-12-07). The button's [face] is a pill, so the room at a line's ends is less than its
 * width says: at 360 dp the end of "dominantni, dvije oktave" touched the outline, and on 2026-12-07 the first bar's foot ran into it
 * when "dominantni, jedna oktava" filled its room.
 *
 * With [atTheLetters] false the words are measured as before 2026-12-08, 2 dp at their box's middle height, where the curve is
 * furthest from them: the name button on its side keeps that measure, as its fullest lines do not clear the outline by a dp at their
 * letters' foot (see `NotesSidewaysTest.scales_the_name_buttons_longest_lines_are_whole_on_every_phone`).
 */
internal fun assertClearOfTheRoundEnds(
    case: String,
    face: DpRect,
    bars: DpRect,
    words: List<SemanticsNodeInteraction>,
    atTheLetters: Boolean = true,
) {
    words.forEach { node ->
        val box = node.getUnclippedBoundsInRoot()
        if (!atTheLetters) {
            val room = face.right - box.right - face.roundEndInset((box.top + box.bottom) / 2)
            assertTrue("$case: $box runs into the button's rounded end ($room clear of $face)", room >= 2.dp)
            return@forEach
        }
        val layouts = mutableListOf<TextLayoutResult>()
        val semantics = node.fetchSemanticsNode()
        semantics.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        with(semantics.layoutInfo.density) {
            val baseline = layout.getLineBaseline(0)
            val lettersTop = layout.getLineTop(0) + LETTERS_TOP * (baseline - layout.getLineTop(0))
            val end = box.left + layout.getLineRight(0).toDp()
            listOf("top" to lettersTop, "foot" to baseline).forEach { (where, y) ->
                val room = face.right - end - face.roundEndInset(box.top + y.toDp())
                assertTrue("$case: \"${layout.layoutInput.text}\" ends ${room} clear of the button's rounded end at its letters' $where ($face)", room >= 1.dp)
            }
        }
    }
    val foot = bars.bottom - BAR_DRAWN_IN
    val room = bars.left + BAR_DRAWN_IN - face.left - face.roundEndInset(foot)
    assertTrue("$case: the first bar of $bars runs into the button's rounded end ($room clear of $face)", room >= 1.dp)
}

// ---- Pick as the tray (2026-12-08, spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The tray") ----

private val scaleKeys = ScaleItems.of(ScaleKind.SCALE)
private val arpeggioKeys = ScaleItems.of(ScaleKind.ARPEGGIO)

/** A choice of [items] (each kind's in Pick's order whatever the order given), the minor's natural form. */
internal fun choiceOfThings(items: List<ScaleItem>) = ScaleChoice(items.toSet(), setOf(Mode.NATURAL_MINOR))

/** Seven things of three kinds: the scales of C, G, D and A, the arpeggios of C and G, the chromatic scale from G. */
internal val sevenThings = choiceOfThings(scaleKeys.take(4) + arpeggioKeys.take(2) + ChromaticScale.FROM_G)

/** Thirteen things of the four kinds: seven scales, four arpeggios, a chromatic scale and a seventh. */
internal val thirteenThings = choiceOfThings(scaleKeys.take(7) + arpeggioKeys.take(4) + ChromaticScale.FROM_G + SeventhChord.DOMINANT_IN_G)

/** All forty-two things. */
internal val everyThing = choiceOfThings(ScaleItems.ALL)

/** The kinds' emoji, as the tray's marks are drawn and as [ScalePickDrawn] names them. */
internal val kindMarks = mapOf(ScaleKind.SCALE to "🪜", ScaleKind.ARPEGGIO to "🔺", ScaleKind.CHROMATIC to "🌈", ScaleKind.SEVENTH to "🔻")

/** The rows of the tray (or of the corner) as drawn ([ScalePickDrawnKey]): the one node that carries them. */
internal fun SemanticsNodeInteractionsProvider.scalePickDrawn(): ScalePickDrawn =
    onNode(SemanticsMatcher.keyIsDefined(ScalePickDrawnKey), useUnmergedTree = true).fetchSemanticsNode().config[ScalePickDrawnKey]

/** The tray's button, its face (`scale_pick_tray`). */
internal fun SemanticsNodeInteractionsProvider.trayFace(): DpRect = onNodeWithTag("scale_pick_tray").getBoundsInRoot()

/**
 * The boxes of the tray's cells: every bead (`scale_pick_bead`) and every kind's mark (`scale_pick_kind`), in no order. Unclipped: a cell
 * pushed past its row's room or the face is cut to them in the clipped bounds, so it would never be seen standing past them.
 */
internal fun SemanticsNodeInteractionsProvider.trayCells(): List<DpRect> =
    listOf("scale_pick_bead", "scale_pick_kind").flatMap { tag ->
        onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().indices.map { onAllNodesWithTag(tag, useUnmergedTree = true)[it].getUnclippedBoundsInRoot() }
    }

/**
 * The tray's corners' radius, as the tests hold it (their own figure, not the code's): half the name button's 60 dp face, whatever the
 * tray's height (2026-12-08).
 */
private val trayCorner = 30.dp

/** The air the tray keeps inside its outline at either end, as the tests hold it. */
private val trayEnd = 14.dp

/**
 * Each of [cells] (a bead or a kind's mark, or the backpack: round pictures, each taken as the circle its box holds, as wide as the
 * box's longer side) stands inside the tray's [face] and clear of its rounded corners ([trayCorner]), to the outline's inner edge. A
 * cell between the corners' centres need only be inside the outline; one beside a corner keeps its circle within the corner's inner
 * circle. A box's own corner would stand past the curve where the bead does not.
 */
internal fun assertCellsClearOfTheEnds(case: String, face: DpRect, cells: List<DpRect>) {
    // A corner is never more than half the face across, as a shape draws it (a 60 dp face laid out a pixel short has 29.98 dp ends).
    val round = minOf(trayCorner, (face.bottom - face.top) / 2, (face.right - face.left) / 2)
    val inner = round - OutlineWidth
    cells.forEach { cell ->
        val radius = maxOf(cell.right - cell.left, cell.bottom - cell.top) / 2
        val cx = (cell.left + cell.right) / 2
        val cy = (cell.top + cell.bottom) / 2
        assertTrue("$case: $cell stands inside $face's outline", cy - radius >= face.top + OutlineWidth - 0.5.dp && cy + radius <= face.bottom - OutlineWidth + 0.5.dp)
        val ax = cx.coerceIn(face.left + round, face.right - round)
        val ay = cy.coerceIn(face.top + round, face.bottom - round)
        val reach = Dp(hypot((cx - ax).value, (cy - ay).value)) + radius
        assertTrue("$case: $cell reaches $reach from its corner's centre, the outline's inside is $inner in ($face)", reach <= inner + 0.5.dp)
    }
}

/** The tray's rows end [trayEnd] inside its outline: no cell's right edge passes it, give or take a pixel. */
internal fun SemanticsNodeInteractionsProvider.assertRowsEndInsideTheTray(case: String) {
    val face = trayFace()
    val end = face.right - OutlineWidth - trayEnd
    val last = trayCells().maxOf { it.right }
    assertTrue("$case: the rows end at $last, past $end, the tray's end air inside its outline ($face)", last <= end + 0.5.dp)
}

/**
 * The tray's rows stand in the middle of its face, up and down: as much room over the first row as under the last, give or take a
 * pixel ([slack], a pixel in dp).
 */
internal fun SemanticsNodeInteractionsProvider.assertRowsInTheMiddleOfTheTray(case: String, slack: Dp) {
    val face = trayFace()
    val cells = trayCells()
    val over = cells.minOf { it.top } - face.top
    val under = face.bottom - cells.maxOf { it.bottom }
    assertTrue("$case: $over over the first row and $under under the last ($face)", abs((over - under).value) <= slack.value + 0.01f)
}

/**
 * Pick's two beads for G major (learned) and D major (not yet), by pixels: the tray's or the corner's, [case] names which. The first is G's
 * solid colour and the second D's pale tint, each read as the commonest colour of the bead's inside, at [density] pixels to the dp. A
 * device's: the JVM draws no such picture. The round's own thing is ringed, and the ring is drawn over its neighbours (`zIndex`), so its bead
 * stands last in the semantics tree whatever its place: the beads are taken left to right, as the layout puts them.
 */
internal fun SemanticsNodeInteractionsProvider.assertGMajorIsSolidAndDMajorItsTint(case: String, density: Float) {
    val beads = onAllNodesWithTag("scale_pick_bead", useUnmergedTree = true)
    val leftToRight = beads.fetchSemanticsNodes().indices.sortedBy { beads[it].getBoundsInRoot().left }
    fun commonest(place: Int): Color {
        val image = beads[leftToRight[place]].captureToImage().toPixelMap()
        val c = image.width / 2f
        val r = image.width / 2f - 2 * density
        val counts = mutableMapOf<Int, Int>()
        for (x in (c - r).toInt()..(c + r).toInt()) for (y in (c - r).toInt()..(c + r).toInt()) {
            if ((x - c) * (x - c) + (y - c) * (y - c) <= r * r) image[x, y].toArgb().let { counts[it] = (counts[it] ?: 0) + 1 }
        }
        return Color(counts.maxBy { it.value }.key)
    }
    assertEquals("$case: G major is learned: its bead is G's colour", noteColor(Pitch(Letter.G, 0, 4)).toArgb(), commonest(0).toArgb())
    assertEquals("$case: D major is not: its bead is D's tint", LightFluteColors.noteTints[Letter.D.ordinal].toArgb(), commonest(1).toArgb())
}

// ---- Pick in the column's corner on a phone's side (2026-12-08, spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`,
// "A phone on its side") ----

/** The corner button's face (`scale_pick_corner`), where nothing clips it: a cell or the shadow past a room is not cut to it. */
internal fun SemanticsNodeInteractionsProvider.cornerFace(): DpRect = onNodeWithTag("scale_pick_corner").getUnclippedBoundsInRoot()

/**
 * The app's strings as a phone set to [locale] reads them (since 2026-12-17: for any of the six languages): what a screen shown in that
 * language says, for a test to look for, worked out from the language's own resources and not typed in the test.
 */
internal fun notesResources(locale: Locale): Resources {
    val base = InstrumentationRegistry.getInstrumentation().targetContext
    return base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocales(LocaleList(locale)) }).resources
}

/**
 * Runs [check] once for each of the app's languages ([APP_LOCALES], or [locales]), after [speak] has put the screen up in it (a test holds
 * its language in state and changes it on the one composition), and fails at the end with every language that missed, its words in the
 * message, so one run shows all six and not the first that fails. A check that missed may have left the screen where it was (Pick open, say),
 * where the next language would not find its way: [recover] is tried after a miss, to put the screen back, and its own failure is ignored.
 */
internal fun inEveryLanguage(
    speak: (Locale) -> Unit,
    locales: List<Locale> = APP_LOCALES,
    recover: (Resources) -> Unit = {},
    check: (Locale, Resources) -> Unit,
) {
    val misses = mutableListOf<String>()
    for (locale in locales) {
        speak(locale)
        val resources = notesResources(locale)
        runCatching { check(locale, resources) }.onFailure {
            misses += "${locale.language}: ${it.message ?: it}"
            runCatching { recover(resources) }
        }
    }
    assertTrue("${misses.size} of ${locales.size} languages missed:\n${misses.joinToString("\n")}", misses.isEmpty())
}

/**
 * The languages the app has had since 2026-12-17 (German, Spanish, Italian and French): a test that keeps its exact English and Croatian
 * words as typed goes through these as well, their words read from their own strings ([inEveryLanguage]'s `locales`).
 */
internal val NEWER_LOCALES: List<Locale> = APP_LOCALES.filter { it.language !in setOf("en", "hr") }

/**
 * The words of the scales game's one line for [scales] in the language of [resources], as the screen says them ([ScaleLine]; the note, named
 * as that language writes it, where the line has one: "🪈 Start on F♯4", "👀 This one: B4", "🪈 Kreni od fis1"): worked out from the
 * language's strings and its note names, not typed in the test. The microphone failing says its own words in place of the line's.
 */
internal fun scaleLineIn(resources: Resources, scales: ScaleUiState): String {
    val format = if (scales.micFailed) R.string.mic_failed else when (scales.round.line) {
        ScaleLine.START -> R.string.scale_start
        ScaleLine.THIS_ONE -> R.string.scale_this_one
        ScaleLine.TRY_AGAIN -> R.string.scale_try_again
        ScaleLine.DONE -> R.string.scale_done
        ScaleLine.NEXT -> R.string.scale_next
    }
    val words = resources.getString(format)
    return if (format == R.string.scale_start || format == R.string.scale_this_one) {
        words.replace("%1\$s", noteLabel(resources, checkNotNull(scales.round.wanted)))
    } else {
        words
    }
}

/**
 * What the tray or the corner draws for [choice] in English, cell by cell, as [ScalePickDrawn] names them: every kind that has something
 * chosen, its emoji and then its things' labels in Pick's order.
 */
internal fun drawnFor(choice: ScaleChoice): List<String> {
    val resources = notesResources(Locale.ENGLISH)
    return ScaleKind.entries.flatMap { kind ->
        val things = choice.of(kind)
        if (things.isEmpty()) emptyList() else listOf(kindMarks.getValue(kind)) + things.map { scaleItemLabel(resources, it) }
    }
}

/**
 * Each corner of [box] (a word's box, say) stands inside [face]'s outline and clear of its rounded corners ([trayCorner]), to the outline's
 * inner edge, give or take the half dp a pixel grid allows, and [clearBy] more: [assertCellsClearOfTheEnds] for a box that is not a circle.
 */
internal fun assertBoxClearOfTheCorners(case: String, face: DpRect, box: DpRect, clearBy: Dp = 0.dp) {
    val round = minOf(trayCorner, (face.bottom - face.top) / 2, (face.right - face.left) / 2)
    val inner = round - OutlineWidth
    listOf(box.left to box.top, box.right to box.top, box.left to box.bottom, box.right to box.bottom).forEach { (x, y) ->
        val ax = x.coerceIn(face.left + round, face.right - round)
        val ay = y.coerceIn(face.top + round, face.bottom - round)
        val reach = Dp(hypot((x - ax).value, (y - ay).value))
        assertTrue("$case: the corner $x x $y of $box reaches $reach from its corner's centre, the outline's inside is $inner in ($face), and ${clearBy} more is asked", reach <= inner + 0.5.dp - clearBy)
    }
}
