// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.content.res.Resources
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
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
import hr.bertlab.fluteassistant.domain.score.Sounding

import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.noteText
import hr.bertlab.fluteassistant.ui.common.rememberMusicPaint
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import hr.bertlab.fluteassistant.ui.theme.Nunito
import hr.bertlab.fluteassistant.ui.theme.Sun
import kotlin.math.roundToInt

/** The piano's writing stage, for the tests. */
internal const val PIANO_WRITING_TAG = "flute_piano_writing"

/** Its row of steps, for the tests. */
internal const val PIANO_ROW_TAG = "flute_piano_row"

/** The yellow column's first piece in the row, for the tests. */
internal const val PIANO_COLUMN_TAG = "flute_piano_column"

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

/** A bar line through the piano's pills, and the ring round a chosen or held one, in dp. */
private const val PILL_BAR_WIDTH = 3f
private const val RING_WIDTH = 4f
private const val RING_AIR = 2f

/** The air a bar line keeps from a name in a pill, and the name's glyphs over and under its baseline, in ems. */
private const val NAME_AIR = 1.5f
private const val GLYPH_UP = 0.8f
private const val GLYPH_DOWN = 0.2f

/**
 * The stage while 🎹 is chosen (since stage 2 of the piano, spec `2026-12-08-flute-piano-design.md`, "The stage while 🎹 is
 * chosen"; drawn in `piano-matching-icons.html`), in the flute's box, [box] dp tall, so no key moves: a block centred under
 * the toggle ([PianoWritingGeometry.blockTop]) of the flute's names as small pills (said by nothing; a tap on one chooses
 * the piano step under it, whose cell runs the block's height: the user's yes at the final review), the
 * piano's two lines as Play's card draws them (`drawPianoLines`, `drawPianoNotes`) and under them a pill a step, the note's
 * name in its letter's colour, a chord's cut in two (its highest letter over its lowest), a silence's 💤, the bar lines
 * through them stopping at a name they meet ([drawPillBar]). The yellow column
 * stands where the next note goes, the held note's room while it grows, and not while a step is chosen; the chosen or held
 * step is ringed and its heads are in their letters' colours.
 *
 * One row, never one wide node: a `LazyRow` of the steps' pieces, the column and the flute's bars past the piano, each its
 * room wide ([PianoWritingGeometry.cells]), takes the taps ([onStepTap] with a step's index), the scroll and the screen
 * reader (the row "Your piano, 3 notes", `flute_piano_line`); the canvas under it draws what is in view from the row's
 * place (`rowPx`), as Play's card reads the flute's row.
 * The row follows the column as the flute's writing staff follows its line ([PianoWritingGeometry.follow]): what comes
 * just before the column at its start, and on as far as the column's end needs. While a step is chosen or a key changes it,
 * and once that is let go until a key writes at the end, it stays where the child has it ([PianoLetGo]). A stage that comes
 * with [from] (since 2026-12-10: the time at the flute row's left, where the child left it) opens there and stays, as a step
 * let go; with none it follows the column. [toggle]: the 🪈 | 🎹 toggle stands in the box (on its side), and the block
 * keeps clear of it; upright it stands over the box (since 2026-12-10).
 */
@Composable
internal fun PianoWriting(
    state: FluteUiState,
    box: Float,
    onStepTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    from: () -> PianoTime? = { null },
    toggle: Boolean = true,
) {
    val score = state.score
    val colors = FluteTheme.colors
    val paint = rememberMusicPaint()
    val density = LocalDensity.current
    val resources = LocalResources.current
    val measurer = rememberTextMeasurer()
    val geometry = remember(score, state.pianoHeld) { PianoWritingGeometry.of(score, state.pianoHeld) }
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
    val litIndex = chosen ?: held?.takeIf { !it.replaces }?.start?.let { at -> steps.indexOfFirst { it.start == at }.takeIf { it >= 0 } }
    val lit = litIndex?.let(steps::getOrNull)
    val names = remember(resources, measurer, density) { PillNames(resources, measurer, density) }
    val pills = remember(geometry, steps) { PillRooms(geometry, steps) }
    val top = PianoWritingGeometry.blockTop(box, toggle)
    val line = score.line.items

    // The row follows the column, and stays where the child has it while a step is chosen or changed and after.
    val replacing = held?.replaces == true
    val letGo = remember { PianoLetGo() }
    val firstPlace = remember { booleanArrayOf(true) }
    // The row's width, which a stage made anew (a turn of the phone) learns a frame late, as the flute's staff does.
    var rowWidth by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(geometry, chosen, replacing, rowWidth) {
        if (rowWidth <= 0f) return@LaunchedEffect
        val start = if (firstPlace[0]) from() else null
        if (start != null) {
            firstPlace[0] = false
            letGo.keep(score.piano)
            listState.scrollToItem(geometry.cellAt(geometry.xOf(start)))
            return@LaunchedEffect
        }
        val growing = held != null && !replacing
        if (letGo.holds(choosing = chosen != null || replacing, following = growing, part = score.piano)) return@LaunchedEffect
        val (item, into) = geometry.follow(
            rowWidth = rowWidth,
            pad = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP,
            holding = growing,
            silent = { steps[it].notes.isEmpty() },
        )
        val offset = (into * density.density).roundToInt()
        if (firstPlace[0]) listState.scrollToItem(item, offset) else listState.animateScrollToItem(item, offset)
        firstPlace[0] = false
    }

    Box(modifier.testTag(PIANO_WRITING_TAG)) {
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
                    // The column under everything, from over the flute's names to under the piano's.
                    if (chosen == null) {
                        val next = geometry.next
                        drawRoundRect(
                            colors.heldBand,
                            topLeft = Offset(px(next.x + 1f), (top - PianoWritingGeometry.COLUMN_AIR) * dp),
                            size = Size((next.width - 2f) * dp, (PianoWritingGeometry.BLOCK + 2 * PianoWritingGeometry.COLUMN_AIR) * dp),
                            cornerRadius = CornerRadius(StaffGeometry.BAND_RADIUS * dp),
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
                            texts = listOf(
                                if (item is Sounding) names.name(item.pitch, FLUTE_NAME, nameRoom(room.width) * dp) else names.sleep(FLUTE_SLEEP),
                            ),
                            nameX = px(room.x + minOf(room.width, StaffGeometry.BEAT_WIDTH) / 2),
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
                    val nameSize = if (chord) CHORD_NAME else PIANO_NAME
                    val nameWidth = nameRoom(room.width) * dp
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
                        texts = when {
                            notes.isEmpty() -> listOf(names.sleep(PIANO_SLEEP))
                            chord -> listOf(names.name(notes.last().pitch, nameSize, nameWidth), names.name(notes.first().pitch, nameSize, nameWidth))
                            else -> listOf(names.name(notes.single().pitch, nameSize, nameWidth))
                        },
                        nameX = px(room.x + minOf(room.width, StaffGeometry.BEAT_WIDTH) / 2),
                    )
                    if (i == litIndex) drawRing(px(room.x + StaffGeometry.PILL_GAP / 2), px(room.x + room.width - StaffGeometry.PILL_GAP / 2), pianoTop)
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
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(
                start = (StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP).dp,
                end = StaffGeometry.endPadding(running = false).dp,
            ),
            modifier = Modifier
                .padding(start = StaffGeometry.NOTES_CLIP.dp)
                .offset(y = (top - PianoWritingGeometry.COLUMN_AIR).dp)
                .height((PianoWritingGeometry.BLOCK + 2 * PianoWritingGeometry.COLUMN_AIR).dp)
                .fillMaxWidth()
                .onSizeChanged { rowWidth = it.width / density.density }
                .semantics { contentDescription = description }
                .testTag(PIANO_ROW_TAG),
        ) {
            itemsIndexed(geometry.cells) { i, cell ->
                val width = with(density) { (cellPx[i + 1] - cellPx[i]).toDp() }
                when {
                    cell.step != null -> StepCell(steps[cell.step], cell.step, cell.first, cell.step == chosen, onStepTap, Modifier.width(width))
                    cell.next && cell.first -> Spacer(Modifier.width(width).fillMaxHeight().testTag(PIANO_COLUMN_TAG))
                    else -> Spacer(Modifier.width(width).fillMaxHeight())
                }
            }
        }
    }
}

/**
 * Whether the piano's row stays where the child has it, as the flute's staff's `LetGoPlace`: while a step is chosen or a key
 * changes it, and once that is let go, until the part changes again or a key grows a note at the end. Read only by the
 * follow effect, which asks each time the geometry or the choice changes.
 */
private class PianoLetGo {
    private var chosen = false
    private var part: PianoPart? = null

    /** The child's place, kept from the flute's row as the stage came: held until [part] changes or a note grows. */
    fun keep(part: PianoPart) {
        this.part = part
    }

    fun holds(choosing: Boolean, following: Boolean, part: PianoPart): Boolean {
        if (choosing) {
            chosen = true
            return true
        }
        if (chosen) {
            chosen = false
            if (!following) {
                this.part = part
                return true
            }
        }
        if (this.part == part && !following) return true
        this.part = null
        return false
    }
}

/** How wide a name may be in a pill [width] wide: its first beat's room inside the outline. */
private fun nameRoom(width: Float): Float = minOf(width, StaffGeometry.BEAT_WIDTH) - StaffGeometry.PILL_GAP - 2 * PIANO_OUTLINE - 1f

/**
 * One piece of piano step [index] (or a bar line's room inside it), the block's height: a tap chooses the step; its [first]
 * piece is what a screen reader hears, a button ([stepWords]: its names or "Rest", then its length), selected while [chosen].
 */
@Composable
private fun StepCell(step: PianoStep, index: Int, first: Boolean, chosen: Boolean, onTap: (Int) -> Unit, modifier: Modifier) {
    val currentOnTap by rememberUpdatedState(onTap)
    val changeLabel = stringResource(R.string.flute_step_change)
    val description = if (first) stepWords(step) else ""
    Box(
        modifier
            .fillMaxHeight()
            .clearAndSetSemantics {
                if (first) {
                    contentDescription = description
                    if (chosen) selected = true
                    onClick(label = changeLabel) { currentOnTap(index); true }
                }
            }
            .pointerInput(index) { detectTapGestures(onTap = { currentOnTap(index) }) },
    )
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

    /** [pitch]'s name at [size] dp, smaller where [room] px is too little for it, never under [NAME_FLOOR]; null if it never fits. */
    fun name(pitch: Pitch, size: Float, room: Float): TextLayoutResult? {
        val text = { noteText(resources, pitch) }
        val full = measure(pitch, size, text)
        if (full.size.width <= room) return full
        val smaller = size * room / full.size.width
        if (smaller < NAME_FLOOR) return null
        return measure(pitch, (smaller * 2).toInt() / 2f, text).takeIf { it.size.width <= room }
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
    val radius = minOf(StaffGeometry.PILL_RADIUS * height / PianoWritingGeometry.PIANO_PILL, (right - left) / 2, height / 2)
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

/** The yellow ring round the chosen or held step's pill, from [left] to [right] px, the piano's pill at [top]. */
private fun DrawScope.drawRing(left: Float, right: Float, top: Float) {
    val stroke = RING_WIDTH.dp.toPx()
    val outset = RING_AIR.dp.toPx() + stroke / 2
    val height = PianoWritingGeometry.PIANO_PILL.dp.toPx()
    drawRoundRect(
        color = Sun,
        topLeft = Offset(left - outset, top - outset),
        size = Size(right - left + 2 * outset, height + 2 * outset),
        cornerRadius = CornerRadius(StaffGeometry.PILL_RADIUS.dp.toPx() + outset),
        style = Stroke(stroke),
    )
}
