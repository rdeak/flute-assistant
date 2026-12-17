// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.content.res.Resources
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.engrave.PianoPage
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoStep
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding

import hr.bertlab.fluteassistant.ui.common.NamePill
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.noteText
import hr.bertlab.fluteassistant.ui.common.rememberMusicPaint
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import hr.bertlab.fluteassistant.ui.theme.Nunito
import kotlin.math.roundToInt

/** The piano's writing stage, for the tests. */
internal const val PIANO_WRITING_TAG = "flute_piano_writing"

/** Its row of steps, for the tests. */
internal const val PIANO_ROW_TAG = "flute_piano_row"

/** A pill as drawn, for a test: its room's [width] in dp at rest, and its [names] as drawn (null where one is left out). */
internal data class PillDrawn(val width: Float, val names: List<String?>)

/**
 * What the stage's pills draw, for a test: each piano step's ([piano], a chord's upper name first, 💤 on a silence) and each of the
 * flute line's items' ([flute], 💤 on a rest, none in a breath's empty room).
 */
internal data class PianoPills(val piano: List<PillDrawn>, val flute: List<PillDrawn>)

internal val PianoPillsKey = SemanticsPropertyKey<PianoPills>("PianoPills")
private var SemanticsPropertyReceiver.pianoPills by PianoPillsKey

/** The names on the pills, in dp: the piano's, a chord's two, the flute's small ones, the least a name shrinks to. */
private const val PIANO_NAME = 15.5f
private const val CHORD_NAME = 11.5f
private const val FLUTE_NAME = 12f
private const val NAME_FLOOR = 9f

/** 💤 on a silent step's pill and on a flute rest's. */
private const val PIANO_SLEEP = 14f
private const val FLUTE_SLEEP = 11f

/** The pills' outlines, in dp: the piano's as the flute's names (`OutlineWidth`), the flute's small ones thinner. */
private const val PIANO_OUTLINE = 3f
private const val FLUTE_OUTLINE = 2f

/** A bar line through the piano's pills, in dp. */
private const val PILL_BAR_WIDTH = 3f

/** The air a bar line keeps from a name in a pill, and the name's glyphs over and under its baseline, in ems. */
private const val NAME_AIR = 1.5f
private const val GLYPH_UP = 0.8f
private const val GLYPH_DOWN = 0.2f

/**
 * Where the piano's writing row stands when its stage comes ([PianoWriting]), as the flute's writing staff's (since 2026-12-15,
 * spec `2026-12-15-piano-caret-design.md`, "Where the row opens"): at the caret when writing opens, where the child left it
 * after a turn or back from 🪈 with the flute's row unmoved, at the time the flute's writing staff shows after a switch from 🪈
 * to 🎹 inside writing that the child placed (`from`, since 2026-12-10).
 */
internal sealed interface PianoOpening {
    /** At the caret: writing opened (the first screen's place is not carried in). */
    data object Caret : PianoOpening

    /** Where the row stands: a turn of the phone, or back from 🪈 with the flute's row unmoved. */
    data object Kept : PianoOpening

    /** At [time]: where the child left the flute's writing staff. */
    data class At(val time: PianoTime) : PianoOpening
}

/**
 * The stage while 🎹 is chosen (since stage 2 of the piano, spec `2026-12-08-flute-piano-design.md`, "The stage while 🎹 is
 * chosen"; drawn in `piano-matching-icons.html`), in the flute's box, [box] dp tall, so no key moves: a block centred in
 * it ([PianoWritingGeometry.blockTop]) of the flute's names as small pills (said by nothing; a tap on one is a tap on
 * the piano step under it, whose cell runs the block's height: the user's yes at the final review), the
 * piano's two lines as Play's card draws them (`drawPianoLines`, `drawPianoNotes`) and under them a pill a step, the note's
 * name in its letter's colour, a chord's cut in two (its highest letter over its lowest), a silence's 💤, the bar lines
 * through them stopping at a name they meet ([drawPillBar]).
 *
 * Since 2026-12-15 (spec `2026-12-15-piano-caret-design.md`, "The stage"; the user's look A, height 1) the flute's caret
 * stands where the next note goes ([CaretLayer] at [PianoWritingGeometry.caretX]), on an empty piano too, and not while a step
 * is chosen or the tune runs; the chosen or held step stands on the lit rectangle (`drawLitRect`), its room wide and as tall
 * as the caret ([PianoWritingGeometry.litSpan]), the staves drawn over it, its heads in their letters' colours. The yellow
 * column where the next note went and the yellow rings round the lit step's pill and heads went with it.
 *
 * One row, never one wide node: a `LazyRow` of the steps' pieces and the flute's bars past the piano, each its room wide
 * ([PianoWritingGeometry.cells]), takes the taps ([onStepTap] with a step's index; [onBarTap] with the step before a bar line's
 * room after a step, the piano's last bar line too; the card's, beside the steps and past the piano's end, is the writing
 * screen's), the scroll and the screen reader (the row "Your piano, 3 notes", `flute_piano_line`); the canvas under it draws
 * what is in view from the row's place (`rowPx`), as Play's card reads the flute's row. The row moves as the flute's writing
 * staff, a text editor's: when a key or 🧽 writes, or a key is let go, and the caret or the step before it would leave the
 * card ([StaffGeometry.writingMove], a held note followed by its head, never back), animated; when a tap leaves the caret off
 * the card ([StaffGeometry.tapMove]), at once; a drag never brings it back. Where it stands when the stage comes is
 * [opening]'s, asked once.
 *
 * The flute's taps and words are the piano's (since 2026-12-15, spec "Taps on the 🎹 stage", "Words and speech"): the clef and
 * the time figures ([ClefTap]) and the few dp before the first step ([beforeFirstStep], and the first step's own hand-off when
 * its touch target reaches there) are [onClefTap], the caret before the first step, none on an empty piano; a step says "Write
 * after this note", or "Change this note" with the caret after it or the step chosen.
 */
@Composable
internal fun PianoWriting(
    state: FluteUiState,
    box: Float,
    onStepTap: (Int) -> Unit,
    onClefTap: () -> Unit,
    onBarTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    opening: () -> PianoOpening = { PianoOpening.Caret },
) {
    val score = state.score
    val colors = FluteTheme.colors
    val paint = rememberMusicPaint()
    val density = LocalDensity.current
    val resources = LocalResources.current
    val measurer = rememberTextMeasurer()
    val locales = resources.configuration.locales
    // The names, measured once each; in another language anew, as the rooms they need are new (B, since 2026-12-17).
    val names = remember(resources, locales, measurer, density) { PillNames(resources, measurer, density) }
    val geometry = remember(score, names) { PianoWritingGeometry.of(score, names.needs(score)) }
    val texts = remember(geometry, names) { PillTexts(geometry, score, names) }
    val page = remember(score, geometry) { PianoPage.of(score, geometry::xOf, minApart = 0f) }
    val lines = remember(page) { PianoWritingGeometry.lines(page) }
    val drawing = remember(page, geometry, score) { PianoDrawing(page, score, geometry::xOf, geometry.bars) }
    val figures = rememberPianoFigures(score.time, lines.gap)
    // Where the row lays each item, in whole pixels, as dp at rest: the canvas stands on these, so a pill meets its cell.
    val cellPx = remember(geometry, density.density) {
        IntArray(geometry.cells.size + 1) { i -> ((geometry.cells.getOrNull(i)?.x ?: geometry.width) * density.density).roundToInt() }
    }
    val starts = remember(cellPx) { cellPx.map { it / density.density } }
    val steps = score.piano.steps
    // The row to a screen reader, as the flute's staff ("Your tune, 3 notes"): its sounding steps, a chord one.
    val sounding = remember(steps) { steps.count { it.notes.isNotEmpty() } }
    val description = pluralStringResource(R.plurals.flute_piano_line, sounding, sounding)
    val held = state.pianoHeld
    val chosen = state.pianoSelected
    // The step a key holds, the one that holds the held note's start (the flute's `heldIndex`: on a chosen step too), and the
    // step it grows (not one it writes over, which is the chosen one).
    val keyStep = held?.start?.let { at -> steps.indexOfFirst { it.start <= at && at < it.end }.takeIf { it >= 0 } }
    val growing = keyStep?.takeIf { held?.replaces == false }
    val litIndex = chosen ?: growing
    val lit = litIndex?.let(steps::getOrNull)
    val caret = state.pianoCaretAt
    // Where the next note goes is drawn, and spoken, only while nothing is chosen and the tune does not run, as the flute's.
    val caretOn = chosen == null && !state.isRunning
    val currentOnClefTap by rememberUpdatedState(onClefTap)
    val pills = remember(geometry, steps) { PillRooms(geometry, steps) }
    val top = PianoWritingGeometry.blockTop(box)
    val line = score.line.items
    // The caret's and the lit rectangle's span, dp from the stage's top: over the lit step's highest head where that is higher.
    val span = remember(page, lines, box, lit?.start) {
        PianoWritingGeometry.litSpan(box, lines, lit?.let { PianoWritingGeometry.highestHead(page, lines, box, it.start) })
    }

    // The row's width, which a stage made anew (a turn of the phone) learns a frame late, as the flute's staff does.
    var rowWidth by remember { mutableFloatStateOf(0f) }
    PianoPlace(listState, geometry, starts, score.piano, caret, chosen, keyStep, { rowWidth }, opening)

    Box(modifier.testTag(PIANO_WRITING_TAG).semantics { pianoPills = texts.drawn }) {
        Canvas(Modifier.matchParentSize()) {
            val dp = 1.dp.toPx()
            val clip = StaffGeometry.NOTES_CLIP * dp
            val g = lines.gap * dp
            val stavesTop = (top + PianoWritingGeometry.FLUTE_PILL) * dp
            val upper = stavesTop + lines.upper * dp
            val lower = stavesTop + lines.lower * dp
            val fluteTop = top * dp
            val pianoTop = (top + PianoWritingGeometry.BLOCK - PianoWritingGeometry.PIANO_PILL) * dp
            val zero = rowPx(listState, starts, 0f, 1f)
            fun px(x: Float) = clip + (zero ?: 0f) + x * dp
            val viewFrom = (-clip - (zero ?: 0f)) / dp
            val viewTo = (size.width - clip - (zero ?: 0f)) / dp
            if (zero != null) {
                clipRect(left = clip) {
                    // The lit rectangle under everything, the lit step's whole room wide (over a bar line inside it too, as the
                    // flute's band), from the caret's top to under the piano's names.
                    val room = litIndex?.let(geometry.steps::getOrNull)
                    if (room != null) {
                        drawLitRect(
                            px(room.x), span.start * dp, px(room.x + room.width), span.endInclusive * dp,
                            colors.litBand, radius = StaffGeometry.BAND_RADIUS * dp,
                        )
                    }
                    for (i in pills.flute(viewFrom, viewTo)) {
                        val room = geometry.flute[i]
                        val item = line[i]
                        drawPill(
                            left = px(room.x + StaffGeometry.PILL_GAP / 2),
                            right = px(room.x + room.width - StaffGeometry.PILL_GAP / 2),
                            top = fluteTop,
                            height = PianoWritingGeometry.FLUTE_PILL * dp,
                            outline = FLUTE_OUTLINE * dp,
                            outlineColor = colors.outline,
                            fills = listOf((item as? Sounding)?.let { noteColor(it.pitch) } ?: colors.track),
                            texts = listOf(texts.flute[i]),
                            nameX = px(room.x + room.nameWidth / 2),
                        )
                    }
                }
            }
            drawPianoLines(paint, upper, lower, g, figures, StaffGeometry.SIGNATURE_X * dp, colors.text)
            if (zero == null) return@Canvas
            drawPianoNotes(paint, drawing, upper, lower, g, clip, zero, dp, lit, colors.litNote, colors.text)
            clipRect(left = clip) {
                val nameBoxes = ArrayList<Rect>()
                for (i in pills.steps(viewFrom, viewTo)) {
                    val room = geometry.steps[i]
                    val notes = steps[i].notes.sortedBy { it.pitch.midi }
                    val chord = notes.size > 1
                    nameBoxes += drawPill(
                        left = px(room.x + StaffGeometry.PILL_GAP / 2),
                        right = px(room.x + room.width - StaffGeometry.PILL_GAP / 2),
                        top = pianoTop,
                        height = PianoWritingGeometry.PIANO_PILL * dp,
                        outline = PIANO_OUTLINE * dp,
                        outlineColor = colors.outline,
                        fills = when {
                            notes.isEmpty() -> listOf(colors.track)
                            chord -> listOf(noteColor(notes.last().pitch), noteColor(notes.first().pitch))
                            else -> listOf(noteColor(notes.single().pitch))
                        },
                        texts = texts.piano[i],
                        nameX = px(room.x + room.nameWidth / 2),
                    )
                }
                // The bar lines through the piano's pills, as through the flute's names, the ones in view; one inside a step can
                // fall where its name stands (its first piece can be narrower than a beat), and is left out of that pill.
                val bars = geometry.bars
                var b = bars.firstAtOrAbove(viewFrom - PILL_BAR_WIDTH)
                while (b < bars.size && bars[b] <= viewTo + PILL_BAR_WIDTH) {
                    drawPillBar(px(bars[b]), pianoTop, pianoTop + PianoWritingGeometry.PIANO_PILL * dp, nameBoxes, colors.text)
                    b++
                }
            }
        }
        // The clef and the time figures: the caret before the first step, as the flute's staff has them (none on an empty piano).
        if (steps.isNotEmpty()) ClefTap(StaffGeometry.NOTES_CLIP.dp, onClefTap)
        // The row, and the caret's layer over it in a box of the row's own size and place (`CaretLayer` reads its place).
        val rowTop = top - PianoWritingGeometry.COLUMN_AIR
        Box(
            Modifier
                .padding(start = StaffGeometry.NOTES_CLIP.dp)
                .offset(y = rowTop.dp)
                .height((PianoWritingGeometry.BLOCK + 2 * PianoWritingGeometry.COLUMN_AIR).dp)
                .fillMaxWidth(),
        ) {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(
                    start = (StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP).dp,
                    end = StaffGeometry.endPadding(running = false, writing = true).dp,
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { rowWidth = it.width / density.density }
                    .semantics { contentDescription = description }
                    // The few dp before the first step are the clef's, as the flute's row has them.
                    .then(if (steps.isNotEmpty()) Modifier.beforeFirstStep(listState) { currentOnClefTap() } else Modifier)
                    .testTag(PIANO_ROW_TAG),
            ) {
                itemsIndexed(geometry.cells) { i, cell ->
                    val width = with(density) { (cellPx[i + 1] - cellPx[i]).toDp() }
                    if (cell.step != null) {
                        StepCell(
                            step = steps[cell.step],
                            index = cell.step,
                            first = cell.first,
                            chosen = cell.step == chosen,
                            writeAfter = cell.step != chosen && !(caretOn && caret == cell.step + 1),
                            onTap = onStepTap,
                            onTapBefore = onClefTap.takeIf { i == 0 },
                            modifier = Modifier.width(width),
                        )
                    } else {
                        // A bar line's room after a step, between two steps or at the piano's end, is the bar's: the tap
                        // on the step before it. Beside the steps, in the flute's time past the piano, a room has no tap of
                        // its own, so the stage's takes it.
                        val before = geometry.stepBeforeBar(i)
                        if (before != null) {
                            BarSlot(before, onBarTap, Modifier.width(width))
                        } else {
                            Spacer(Modifier.width(width).fillMaxHeight())
                        }
                    }
                }
            }
            // Where the next note goes: not while a step is chosen or the tune runs (the writing screen shows no run).
            if (caretOn) {
                CaretLayer(
                    x = geometry.caretX(caret),
                    at = caret,
                    held = held != null,
                    starts = starts,
                    listState = listState,
                    top = span.start - rowTop,
                    foot = span.endInclusive - rowTop,
                    scale = 1f,
                )
            }
        }
    }
}

/**
 * The piano's writing row's place (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`, "What is shared"): the flute's
 * writing staff's rules on the piano's row, one composable for both (`TuneStaff.kt`'s [WritingRowPlace], with [WritingSeen]
 * saying when the row looks). The piano hands only its places: the caret's ([PianoWritingGeometry.caretX]), the start of the
 * step before it, the step a key holds ([held], as the flute's `heldIndex`, on a [chosen] step too: its head at
 * [PianoWritingGeometry.headX]), and where the row goes for a move to its anchor ([PianoWritingGeometry.anchor] of the caret,
 * or while a key is held [PianoWritingGeometry.heldTarget]); and its own opening, [opening]'s place when the stage comes.
 */
@Composable
private fun PianoPlace(
    listState: LazyListState,
    geometry: PianoWritingGeometry,
    starts: List<Float>,
    part: PianoPart,
    caret: Int,
    chosen: Int?,
    held: Int?,
    rowWidth: () -> Float,
    opening: () -> PianoOpening,
) {
    val density = LocalDensity.current
    val come = remember { Come() }
    WritingRowPlace(
        listState = listState,
        starts = starts,
        scale = 1f,
        content = part,
        changes = part,
        caret = caret,
        chosen = chosen,
        held = held,
        rowWidth = rowWidth,
        come = come,
        opening = {
            when (val open = opening()) {
                PianoOpening.Kept -> Unit
                PianoOpening.Caret -> listState.scrollToItem(geometry.anchor(caret))
                is PianoOpening.At -> listState.scrollToItem(geometry.cellAt(geometry.xOf(open.time)))
            }
        },
        written = { onRow ->
            val at = caret.coerceIn(0, geometry.steps.size)
            WrittenPlace(
                caret = onRow(geometry.caretX(at)),
                before = if (at > 0) onRow(geometry.steps[at - 1].x) else null,
                held = held?.let { h ->
                    StaffGeometry.HeldPlace(onRow(geometry.steps[h].x), onRow(geometry.headX(h)), last = h == geometry.steps.lastIndex)
                },
            )
        },
        caretX = geometry::caretX,
        target = {
            val step = held
            if (step == null) geometry.anchor(caret) to 0
            else geometry.heldTarget(step, rowWidth()).let { (item, by) -> item to (by * density.density).roundToInt() }
        },
    )
}

/** How wide a name may be in [room]'s pill, in dp: its names' room ([StepRoom.nameWidth]) inside the outline. */
private fun nameRoom(room: StepRoom): Float = room.nameWidth - NAME_INSIDE

/** What a pill's names' room has beside its names: the gap between pills, the outline either side and a dp. */
private const val NAME_INSIDE = StaffGeometry.PILL_GAP + 2 * PIANO_OUTLINE + 1f

/**
 * Each pill's texts ([PillNames]), measured for the row and not on a frame: each piano step's (a chord's upper name first, 💤 on a
 * silence) and each flute item's (💤 on a rest, none in a breath's empty room), and what they draw ([drawn]) for a test.
 */
private class PillTexts(geometry: PianoWritingGeometry, score: Score, names: PillNames) {
    val piano: List<List<TextLayoutResult?>> = score.piano.steps.mapIndexed { i, step ->
        val notes = step.notes.sortedBy { it.pitch.midi }
        val room = names.px(nameRoom(geometry.steps[i]))
        when {
            notes.isEmpty() -> listOf(names.sleep(PIANO_SLEEP))
            notes.size > 1 -> listOf(names.name(notes.last().pitch, CHORD_NAME, room), names.name(notes.first().pitch, CHORD_NAME, room))
            else -> listOf(names.name(notes.single().pitch, PIANO_NAME, room))
        }
    }
    val flute: List<TextLayoutResult?> = score.line.items.mapIndexed { i, item ->
        val room = geometry.flute[i]
        when {
            room.width == 0f -> null
            item is Sounding -> names.name(item.pitch, FLUTE_NAME, names.px(nameRoom(room)))
            else -> names.sleep(FLUTE_SLEEP)
        }
    }
    val drawn = PianoPills(
        piano = piano.mapIndexed { i, texts -> PillDrawn(geometry.steps[i].width, texts.map { it?.layoutInput?.text?.text }) },
        flute = flute.mapIndexed { i, text ->
            val room = geometry.flute[i]
            PillDrawn(room.width, if (room.width == 0f) emptyList() else listOf(text?.layoutInput?.text?.text))
        },
    )
}

/**
 * One piece of piano step [index] (or a bar line's room inside it), the block's height: a tap is a tap on the step (the
 * caret's table, `CaretTaps.tap` through `onPianoStepTapped`: the caret after it, a second tap chooses it, a third lets it go);
 * its [first] piece is what a screen reader hears, a button ([stepWords]: its names or "Rest", then its length) that says
 * "Write after this note", or, with the caret after it or the step [chosen], "Change this note" ([writeAfter] false; selected
 * while chosen). With [onTapBefore] (the row's first piece) a tap before its left edge is the clef's. The flute's steps say and
 * take all of this the same way (`StaffTaps.kt`: [stepTap], [stepActionLabel], [stepAction]).
 */
@Composable
private fun StepCell(
    step: PianoStep,
    index: Int,
    first: Boolean,
    chosen: Boolean,
    writeAfter: Boolean,
    onTap: (Int) -> Unit,
    onTapBefore: (() -> Unit)?,
    modifier: Modifier,
) {
    val currentOnTap by rememberUpdatedState(onTap)
    val tap = Modifier.stepTap({ currentOnTap(index) }, onTapBefore)
    val changeLabel = stepActionLabel(writeAfter)
    val description = if (first) stepWords(step) else ""
    Box(
        modifier
            .fillMaxHeight()
            .clearAndSetSemantics {
                if (first) {
                    contentDescription = description
                    stepAction(changeLabel, chosen) { currentOnTap(index) }
                }
            }
            .then(tap),
    )
}

/**
 * A bar line's room after a piano step, between two steps or at the piano's end, the block's height (since 2026-12-15): a tap
 * is the bar's, the tap on [stepBefore], the step before it (the caret right after it, a second tap there chooses it), as the
 * flute's bar line (`onBarTapped`). A screen reader is not stopped at it, as that step offers the same ("Write after this
 * note").
 */
@Composable
private fun BarSlot(stepBefore: Int, onTap: (Int) -> Unit, modifier: Modifier) {
    Box(modifier.fillMaxHeight().stepTap({ onTap(stepBefore) }))
}

/** What a screen reader hears of [step]: its notes' names low to high, or a silence's word, then its length, as a flute step's. */
@Composable
private fun stepWords(step: PianoStep): String {
    val resources = LocalResources.current
    val rest = stringResource(R.string.flute_rest)
    val names = if (step.notes.isEmpty()) rest else step.notes.sortedBy { it.pitch.midi }.joinToString(", ") { noteLabel(resources, it.pitch) }
    // Its length in beats as the flute's steps say theirs (the review of stage 2), where a step is whole sixteenths; a
    // triplet's has no words of its own, and says its names alone.
    val ticks = (step.end - step.start).ticks
    val sixteenth = PianoTime.of(Duration.SIXTEENTH).ticks
    return if (ticks % sixteenth == 0) lengthWords(names, Duration(ticks / sixteenth)) else names
}

/** The steps' and the flute's pills along the row, for the canvas to find what is in view. */
private class PillRooms(geometry: PianoWritingGeometry, steps: List<PianoStep>) {
    private val stepEnds = FloatArray(steps.size) { geometry.steps[it].let { room -> room.x + room.width } }
    private val stepStarts = FloatArray(steps.size) { geometry.steps[it].x }
    private val flute = geometry.flute
    private val fluteEnds = FloatArray(flute.size) { flute[it].x + flute[it].width }
    private val fluteStarts = FloatArray(flute.size) { flute[it].x }

    /** The steps whose room is in [from] to [to], dp at rest. */
    fun steps(from: Float, to: Float): IntRange = stepEnds.firstAbove(from) until stepStarts.firstAbove(to)

    /** The flute's items whose pill is in [from] to [to], a breath not. */
    fun flute(from: Float, to: Float): List<Int> =
        (fluteEnds.firstAbove(from) until fluteStarts.firstAbove(to)).filter { flute[it].width > 0f }

    /** The first of these places, sorted upward, above [value]. */
    private fun FloatArray.firstAbove(value: Float): Int {
        var low = 0
        var high = size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (this[middle] <= value) low = middle + 1 else high = middle
        }
        return low
    }
}

/** The names on the pills, measured once each at the size they are drawn at, in dp whatever the font scale. */
private class PillNames(private val resources: Resources, private val measurer: TextMeasurer, private val density: Density) {
    private val measured = HashMap<Pair<Any, Float>, TextLayoutResult>()

    /** [key]'s text at [size] dp, built ([text]) and measured only the first time it is asked for, not on every frame. */
    private fun measure(key: Any, size: Float, text: () -> AnnotatedString): TextLayoutResult = measured.getOrPut(key to size) {
        val style = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = with(density) { size.dp.toSp() }, color = InkOnFill)
        measurer.measure(text(), style)
    }

    /** [dp] in this density's pixels. */
    fun px(dp: Float): Float = dp * density.density

    /**
     * What [score]'s pills need for their names at [NAME_FLOOR] ([PianoWritingGeometry.of]): a piano step's widest, a flute
     * note's; nothing for a silence, a rest or a breath.
     */
    fun needs(score: Score): (NameAt) -> Float = { at ->
        when (at) {
            is NameAt.Piano -> need(score.piano.steps[at.step].notes.map { it.pitch })
            is NameAt.Flute -> (score.line.items[at.item] as? Sounding)?.let { need(listOf(it.pitch)) } ?: 0f
        }
    }

    /**
     * The names' room a pill needs for the widest of [pitches]' names at [NAME_FLOOR], in dp, and a pixel: the canvas draws the
     * name where it is, unrounded, so a pixel keeps a room made for it in dp from falling a hair short of it in pixels.
     */
    private fun need(pitches: List<Pitch>): Float {
        if (pitches.isEmpty()) return 0f
        val widest = pitches.maxOf { pitch -> measure(pitch, NAME_FLOOR) { noteText(resources, pitch) }.size.width }
        return (widest + 1) / density.density + NAME_INSIDE
    }

    /**
     * [pitch]'s name at [size] dp, smaller where [room] px is too little for it: first the size its width says, then half a dp
     * smaller at a time, never under [NAME_FLOOR]; null if it never fits (a flute pill narrower than a beat, which no name
     * widens). Until 2026-12-17 the first smaller size was the only one, and a name a text's uneven widths kept over it ("G♯4"
     * in a beat's pill) was left out.
     */
    fun name(pitch: Pitch, size: Float, room: Float): TextLayoutResult? {
        val text = { noteText(resources, pitch) }
        val full = measure(pitch, size, text)
        if (full.size.width <= room) return full
        var smaller = maxOf(NAME_FLOOR, minOf((size * room / full.size.width * 2).toInt() / 2f, size - 0.5f))
        while (smaller >= NAME_FLOOR) {
            val at = measure(pitch, smaller, text)
            if (at.size.width <= room) return at
            smaller -= 0.5f
        }
        return null
    }

    /** 💤 at [size] dp. */
    fun sleep(size: Float): TextLayoutResult = measure(SLEEP_EMOJI, size) { AnnotatedString(SLEEP_EMOJI) }
}

/**
 * A pill from [left] to [right] px, [height] tall from [top]: filled with [fills] (one, or a chord's two, the upper over the
 * lower, a line between them), its [outline], and each of [texts] centred on [nameX] in its part. Nothing too narrow for
 * its rounding is drawn.
 */
private fun DrawScope.drawPill(
    left: Float,
    right: Float,
    top: Float,
    height: Float,
    outline: Float,
    outlineColor: Color,
    fills: List<Color>,
    texts: List<TextLayoutResult?>,
    nameX: Float,
): List<Rect> {
    if (right - left < outline * 2) return emptyList()
    val radius = minOf(NamePill.corner(height), (right - left) / 2, height / 2)
    val shape = Path().apply { addRoundRect(RoundRect(left, top, right, top + height, CornerRadius(radius))) }
    val part = height / fills.size
    clipPath(shape) {
        for ((k, fill) in fills.withIndex()) drawRect(fill, Offset(left, top + k * part), Size(right - left, part))
        if (fills.size > 1) drawLine(outlineColor, Offset(left, top + part), Offset(right, top + part), outline * 2 / 3)
    }
    drawPath(shape, outlineColor, style = Stroke(outline))
    val boxes = ArrayList<Rect>(texts.size)
    for ((k, text) in texts.withIndex()) {
        text ?: continue
        val middle = top + part * (k + 0.5f)
        val at = Offset(nameX - text.size.width / 2f, middle - text.size.height / 2f)
        drawText(text, topLeft = at)
        boxes += glyphBox(text, at)
    }
    return boxes
}

/**
 * Where [text] drawn at [at] has its glyphs, with [NAME_AIR] round them: from its baseline up a letter's height and its
 * raised octave figure's, down to a little under the baseline (a note's name has no descender), not the line's whole box.
 */
private fun DrawScope.glyphBox(text: TextLayoutResult, at: Offset): Rect {
    val size = text.layoutInput.style.fontSize.toPx()
    val air = NAME_AIR.dp.toPx()
    val baseline = at.y + text.firstBaseline
    return Rect(at.x - air, baseline - GLYPH_UP * size - air, at.x + text.size.width + air, baseline + GLYPH_DOWN * size + air)
}

/**
 * A bar line at [x] px from [top] to [bottom] through the piano's pills, in [color]; none through a pill where it would
 * meet one of [names]: broken round a name it left stubs over and under it, a dot between a chord's two (the final review's
 * pictures), and the staves above show the bar line there.
 */
private fun DrawScope.drawPillBar(x: Float, top: Float, bottom: Float, names: List<Rect>, color: Color) {
    val width = PILL_BAR_WIDTH.dp.toPx()
    if (names.any { x + width / 2 > it.left && x - width / 2 < it.right }) return
    drawRoundRect(color, topLeft = Offset(x - width / 2, top), size = Size(width, bottom - top), cornerRadius = CornerRadius(width / 2))
}

/** The index of the first of these places, sorted upward, at or above [value]. */
private fun List<Float>.firstAtOrAbove(value: Float): Int {
    var low = 0
    var high = size
    while (low < high) {
        val middle = (low + high) ushr 1
        if (this[middle] < value) low = middle + 1 else high = middle
    }
    return low
}
