// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.PlayedNote
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleMark
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.ScaleTurn
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.ui.common.roundEndInset
import org.junit.Assert.assertTrue
import java.util.Locale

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
