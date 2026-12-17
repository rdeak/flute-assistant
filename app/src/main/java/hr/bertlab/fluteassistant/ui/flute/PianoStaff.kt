// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.PianoChord
import hr.bertlab.fluteassistant.domain.engrave.PianoPage
import hr.bertlab.fluteassistant.domain.engrave.PianoRest
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoStep
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.bar
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.drawMusicSymbol
import hr.bertlab.fluteassistant.ui.common.fadedUnless
import hr.bertlab.fluteassistant.ui.common.rememberMusicPaint
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.Nunito

/** The piano's lines, for the tests. */
internal const val PIANO_STAFF_TAG = "flute_piano_staff"

/** The share of a SMuFL em the piano's symbols are drawn at, a space being the lines' gap. */
private const val CLEF_SHARE = 0.875f
private const val HEAD_SHARE = 0.95f
private const val SIGN_SHARE = 0.8f
private const val REST_SHARE = 0.9f

/** Line widths, in dp. */
private const val LINE_WIDTH = 1.2f
private const val SYSTEM_WIDTH = 1.6f
private const val BAR_WIDTH = 1.4f
private const val STEM_WIDTH = 1.3f

/**
 * The piano's two lines under the flute's, one canvas that reads the flute row's place ([listState], through `rowPx`) and is
 * no row of its own: [score]'s piano as [PianoPage] keeps it, each moment under the flute's place for it
 * ([PianoGeometry.xOf]), the lines as [PianoGeometry.fit] spaces them in [height] (Play's card; on a phone on its side,
 * since stage 5 of the redesign, what they need, [PianoGeometry.sidewaysHeight]). Its clefs and time figures stand at the
 * flute's places at [scale], its notes after the flute's clip, its bar lines on the flute's; no key signature, so a black
 * note carries its own sign. In the staff's ink, a book's way: a hollow head for a half or longer, a flag under a quarter, a
 * stem down from the middle line up, no beams; the [lit] step, while the piano is [awake], on the lit rectangle ([PianoLit],
 * as the flute's playing note, since 2026-12-15) with its heads in their letters' colours. Asleep ([awake] false) it all
 * fades and nothing is lit. A screen reader hears nothing of it. Laid along the flute's [row] as the page lays it out, the
 * page's own, [score]'s at [scale]. [tag] is what the tests find it by: the folded strip's glimpse has its own (since
 * 2026-12-17), so only the open piano's lines are found as them.
 */
@Composable
internal fun PianoStaff(
    score: Score,
    row: StaffRow,
    lit: PianoStep?,
    awake: Boolean,
    scale: Float,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    height: Float = PianoGeometry.CARD,
    tag: String = PIANO_STAFF_TAG,
) {
    val colors = FluteTheme.colors
    val paint = rememberMusicPaint()
    // The flute's row at [scale], the page's own (the review's second round): [score]'s, remembered under the score, the
    // scale and the screen's density ([rememberStaffRow]).
    val marks = row.marks
    val starts = row.starts
    val times = remember(score, starts) { PianoGeometry.RowTimes(score.line.items, marks, starts) }
    val page = remember(score, times, scale) { PianoPage.of(score, { times.x(it) * scale }) }
    val lines = remember(page, height) { PianoGeometry.fit(page, height) }
    // Each chord and rest as drawn, worked out once a page and not each frame (the final review of 2026-12-09), along the
    // row in dp at rest, with the flute's bar lines.
    val drawing = remember(page, times, score, marks, starts) { PianoDrawing(page, score, times::x, barLinesOf(marks, starts)) }
    val figures = rememberPianoFigures(score.time, lines.gap)
    val ink = colors.text
    // Only a piano that is awake lights its step; the one the page leaves out of its heads (rule 1) lights nothing.
    val awakeLit = lit?.takeIf { awake }
    val litStep = remember(awakeLit, drawing, times, lines, height) { awakeLit?.let { PianoLit.of(it, drawing, times, lines, height) } }
    Canvas(
        modifier
            .fadedUnless(awake, 0.dp)
            .testTag(tag),
    ) {
        val g = lines.gap.dp.toPx()
        val upper = lines.upper.dp.toPx()
        val lower = lines.lower.dp.toPx()
        val clip = (StaffGeometry.notesClip(score.key) * scale).dp.toPx()
        // The row's place: where its x = 0 stands now, and a dp at rest in px.
        val zero = rowPx(listState, starts, 0f, scale)
        // The lit rectangle under everything, the lines drawn over it, as the flute's.
        if (zero != null && litStep != null) clipRect(left = clip) { drawLitStep(litStep, clip, zero, scale.dp.toPx(), colors.litBand) }
        drawPianoLines(paint, upper, lower, g, figures, (StaffGeometry.signatureX(score.key) * scale).dp.toPx(), ink)
        if (zero == null) return@Canvas
        drawPianoNotes(paint, drawing, upper, lower, g, clip, zero, (scale).dp.toPx(), awakeLit, colors.litNote, ink)
    }
}

/**
 * The step Play lights on the piano's lines (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`, "Play's piano step"),
 * worked out once a step and not each frame. The rectangle is the flute step's own room, as the flute's rectangle is: from
 * where the room of the flute's piece that the step starts in begins (its sign's room in) to where the room of the piece it
 * ends in ends ([PianoGeometry.RowTimes.roomStart], [PianoGeometry.RowTimes.roomEnd]; the spacing gives a head's place, not a
 * room's edge). So it stops before a bar line or a breath between steps, as the flute's does, and the next one begins after,
 * and a bar line inside a flute note's room stays inside the rectangle of a step that crosses it. It is never narrower than
 * what it holds, the heads and a black note's sign and the rests drawn while it lasts ([PianoGeometry.litAcross]), and runs from
 * over the upper staff to under the lower ([PianoGeometry.litDown]). A silence is lit across its room, its rest held, as the
 * flute's rest is.
 *
 * @property roomLeft the room's left and [roomRight] its right, dp at rest along the row.
 * @property at where the step's heads stand, dp at rest.
 * @property reach how far its heads and a black note's sign reach either side of [at], in dp as drawn (null: a silence).
 * @property rests the rests drawn while it lasts, each held in the rectangle as heads are.
 * @property down its top and foot, dp from the card's top.
 */
internal class PianoLit(
    val roomLeft: Float,
    val roomRight: Float,
    val at: Float,
    val reach: ClosedFloatingPointRange<Float>?,
    val rests: List<HeldRest>,
    val down: ClosedFloatingPointRange<Float>,
) {
    /**
     * Where the rectangle stands across, in px: the room ([roomLeft] to [roomRight]) never narrower than what it holds
     * ([PianoGeometry.litAcross]). A place along the row (dp at rest) is [origin] px plus [perDp] px a dp; a reach is in dp as
     * drawn, [dpToPx] px each.
     */
    fun across(origin: Float, perDp: Float, dpToPx: Float): ClosedFloatingPointRange<Float> {
        var from = Float.POSITIVE_INFINITY
        var to = Float.NEGATIVE_INFINITY
        if (reach != null) {
            from = origin + at * perDp + reach.start * dpToPx
            to = origin + at * perDp + reach.endInclusive * dpToPx
        }
        for (rest in rests) {
            from = minOf(from, origin + rest.at * perDp + rest.reach.start * dpToPx)
            to = maxOf(to, origin + rest.at * perDp + rest.reach.endInclusive * dpToPx)
        }
        return PianoGeometry.litAcross(origin + roomLeft * perDp, origin + roomRight * perDp, if (from <= to) from..to else null)
    }

    companion object {
        /**
         * [step]'s lit rectangle on the page [drawing] holds, its lines at [lines] in a card [height] tall: null for a step with
         * notes of which the page draws no struck head (rule 1's 12 dp, rule 3's ledger lines; a chord there of heads tied in
         * only is no step's), which lights nothing, as it shows nothing.
         */
        fun of(step: PianoStep, drawing: PianoDrawing, times: PianoGeometry.RowTimes, lines: PianoGeometry.Lines, height: Float): PianoLit? {
            val page = drawing.page
            val chords = page.chords.indices.filter { page.chords[it].start == step.start }
            if (step.notes.isNotEmpty() && chords.none { drawing.shapes[it].struck.any { struck -> struck } }) return null
            val reach = chords.map { drawing.shapes[it].reach(lines.gap) }.takeIf { it.isNotEmpty() }
                ?.let { reaches -> reaches.minOf { it.start }..reaches.maxOf { it.endInclusive } }
            // The rests drawn while it lasts, each where it stands (a silence of several rests, the later ones off its start; a
            // whole bar's, in its bar's middle, is no moment's).
            val rests = page.rests.indices.filter { page.rests[it].at >= step.start && page.rests[it].at < step.end && !page.rests[it].wholeBar }
                .map { HeldRest(drawing.restsX[it], page.rests[it].reach(lines.gap)) }
            val heads = PianoGeometry.headsAt(chords.map(page.chords::get), lines.upper, lines.lower, lines.gap)
            return PianoLit(
                times.roomStart(step.start),
                times.roomEnd(step.end),
                times.x(step.start),
                reach,
                rests,
                PianoGeometry.litDown(lines, height, heads, StaffGeometry.LIT_AIR),
            )
        }
    }
}

/** A rest the lit step holds: where it stands along the row (dp at rest) and how far its glyph reaches either side of that, in dp as drawn. */
internal class HeldRest(val at: Float, val reach: ClosedFloatingPointRange<Float>)

/**
 * [lit]'s rectangle ([drawLitRect], in px, its corners the flute's [StaffGeometry.BAND_RADIUS]) in [color], the row's x = 0 at
 * [zero] px right of [clip] and a dp at rest [perDp] px. The caller clips it at the notes' clip.
 */
private fun DrawScope.drawLitStep(lit: PianoLit, clip: Float, zero: Float, perDp: Float, color: Color) {
    val across = lit.across(clip + zero, perDp, 1.dp.toPx())
    drawLitRect(across.start, lit.down.start.dp.toPx(), across.endInclusive, lit.down.endInclusive.dp.toPx(), color, StaffGeometry.BAND_RADIUS.dp.toPx())
}

/** The time's two figures for the piano's lines [gap] apart: the flute's figures' share of its own gap. */
@Composable
internal fun rememberPianoFigures(time: TimeSignature, gap: Float): Pair<TextLayoutResult, TextLayoutResult> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(measurer, time, gap, density) {
        val size = with(density) { (StaffGeometry.SIGNATURE_SIZE / StaffGeometry.LINE_GAP * gap).dp.toPx().toSp() }
        val style = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = size)
        measurer.measure(time.beatsPerBar.toString(), style) to measurer.measure(time.noteValue.toString(), style)
    }
}

/**
 * What drawing [page] needs that stays the same frame to frame, along the row in dp at rest ([xOf]): each chord's shape and
 * place (in the chords' order, so never falling), each rest's, the rests by their place (a whole bar's stands in its bar's
 * middle, after the other hand's shorter ones there), each tie's first head, how far the longest tie reaches back (a chord
 * this far past the view may have its arc in it), and the [bars]' lines. Play's card and the piano's writing stage share it.
 */
internal class PianoDrawing(val page: PianoPage, score: Score, xOf: (PianoTime) -> Float, val bars: List<Float>) {
    val shapes = page.chords.map(::ChordShape)
    val chordsX = FloatArray(page.chords.size) { xOf(page.chords[it].start) }
    val restsX = FloatArray(page.rests.size) { restX(page.rests[it], score, xOf) }
    val restsByX = restsX.indices.sortedBy { restsX[it] }.toIntArray()
    val restsSortedX = FloatArray(restsByX.size) { restsX[restsByX[it]] }

    /** The bar lines' places, sorted, to draw only those near the view. */
    val barsSortedX: FloatArray = bars.sorted().toFloatArray()
    val tiesFrom = tiesFrom(page.chords)
    val tieReach = tiesFrom.withIndex().maxOfOrNull { (i, ties) -> ties.values.maxOfOrNull { chordsX[i] - chordsX[it] } ?: 0f } ?: 0f
}

/**
 * The grand staff's fixed part, [g] apart with the staves' top lines at [upper] and [lower]: the ten lines across, the line
 * joining them, the two clefs and the time's [figures] at [figureX]. No key signature: a black note carries its own sign.
 */
internal fun DrawScope.drawPianoLines(
    paint: Paint,
    upper: Float,
    lower: Float,
    g: Float,
    figures: Pair<TextLayoutResult, TextLayoutResult>,
    figureX: Float,
    ink: Color,
) {
    for (top in listOf(upper, lower)) {
        for (line in 0..4) drawLine(ink, Offset(0f, top + line * g), Offset(size.width, top + line * g), LINE_WIDTH.dp.toPx())
    }
    drawLine(ink, Offset(0f, upper), Offset(0f, lower + 4 * g), SYSTEM_WIDTH.dp.toPx())
    val em = 4 * g
    drawMusicSymbol(paint, MusicSymbols.G_CLEF, 2.dp.toPx(), upper + 3 * g, em * CLEF_SHARE, ink)
    drawMusicSymbol(paint, MusicSymbols.F_CLEF, 3.dp.toPx(), lower + g, em * CLEF_SHARE, ink)
    val drop = 0.35f * (StaffGeometry.SIGNATURE_SIZE / StaffGeometry.LINE_GAP) * g
    for (top in listOf(upper, lower)) {
        drawCentred(figures.first, figureX, top + g + drop, ink)
        drawCentred(figures.second, figureX, top + 3 * g + drop, ink)
    }
}

/**
 * [drawing]'s bar lines, rests, chords and ties right of [clip], the row's x = 0 at [zero] px and a dp at rest [perDp] px: only
 * what may be in view, found by a binary search, not every chord and rest of the tune each frame. The [lit] step's heads in
 * their letters' colours ([litColors]): on the lit rectangle, which the caller draws under the lines (Play's card since
 * 2026-12-15, the writing stage's too), with no ring round them.
 */
internal fun DrawScope.drawPianoNotes(
    paint: Paint,
    drawing: PianoDrawing,
    upper: Float,
    lower: Float,
    g: Float,
    clip: Float,
    zero: Float,
    perDp: Float,
    lit: PianoStep?,
    litColors: List<Color>,
    ink: Color,
) {
    val page = drawing.page
    fun topOf(hand: Hand) = if (hand == Hand.UPPER) upper else lower
    fun px(x: Float) = clip + zero + x * perDp
    // What may be in view, in dp at rest, a dp wider each way than the checks below, which decide as before.
    val viewFrom = (-3 * g - clip - zero) / perDp - 1f
    val viewTo = (size.width + 3 * g - clip - zero) / perDp + 1f
    clipRect(left = clip) {
        // The bar lines near the view (a long file's hundreds are not drawn off it).
        val barsX = drawing.barsSortedX
        for (b in barsX.firstAbove(viewFrom, strictly = false) until barsX.firstAbove(viewTo, strictly = true)) {
            val x = barsX[b]
            drawLine(ink, Offset(px(x), upper), Offset(px(x), lower + 4 * g), BAR_WIDTH.dp.toPx())
        }
        // The rests near the view, in the page's order (as drawn before), for one to overlap another as it did.
        val nearRests = (drawing.restsSortedX.firstAbove(viewFrom, strictly = false) until drawing.restsSortedX.firstAbove(viewTo, strictly = true))
            .map { drawing.restsByX[it] }.sorted()
        for (i in nearRests) {
            val rest = page.rests[i]
            val x = px(drawing.restsX[i])
            if (x > -3 * g && x < size.width + 3 * g) drawRest(paint, rest, x, topOf(rest.hand), g, ink)
        }
        val chordsX = drawing.chordsX
        for (i in chordsX.firstAbove(viewFrom, strictly = false) until chordsX.firstAbove(viewTo + drawing.tieReach, strictly = true)) {
            val chord = page.chords[i]
            val x = px(chordsX[i])
            if (x < clip - 3 * g) continue
            val top = topOf(chord.hand)
            if (x <= size.width + 3 * g) {
                val sounding = lit != null && chord.start == lit.start
                drawChord(paint, drawing.shapes[i], x, top, g, ink, if (sounding) litColors else null)
            }
            // A tie shows from its first head: a note held from a wide bar's start has its arc before its next head
            // comes into view (the final review of 2026-12-09).
            for ((key, from) in drawing.tiesFrom[i]) {
                val fromX = px(chordsX[from])
                if (fromX <= size.width + 3 * g) drawTie(drawing.shapes[i], key, fromX, x, top, g, ink)
            }
        }
    }
}

/** Where [rest] stands along the row ([xOf]): under its moment, or, for a whole bar's, in the middle of its bar. */
private fun restX(rest: PianoRest, score: Score, xOf: (PianoTime) -> Float): Float {
    if (!rest.wholeBar) return xOf(rest.at)
    val bar = PianoTime.of(score.time.bar).ticks
    val first = rest.at == PianoTime.ZERO && score.pickup > Duration.ZERO
    val end = PianoTime(rest.at.ticks + if (first) PianoTime.of(score.pickup).ticks else bar)
    return (xOf(rest.at) + xOf(minOf(end, score.piano.end))) / 2
}

/**
 * For each of [chords], each key tied in from the bar before ([PianoChord.tiedIn]) and the chord its tie comes from: the
 * last chord of its hand before it whose piece of that key ends where this one begins. A tie whose first head is not drawn
 * (rule 1 left it out) comes from nothing, and its head stands without it.
 */
private fun tiesFrom(chords: List<PianoChord>): List<Map<Int, Int>> {
    val last = mutableMapOf<Pair<Hand, Int>, Int>() // by hand and key: the last chord holding it
    return chords.mapIndexed { i, chord ->
        val from = chord.tiedIn.mapNotNull { key ->
            last[chord.hand to key]?.takeIf { j -> chords[j].notes.any { it.pitch.midi == key && it.end == chord.start } }?.let { key to it }
        }.toMap()
        for (note in chord.notes) last[chord.hand to note.pitch.midi] = i
        from
    }
}

/**
 * The tie into [shape]'s head of [key] at [x], from the head at [fromX]: an arc under the heads, or over them when the
 * stem goes down, as a book draws it.
 */
private fun DrawScope.drawTie(shape: ChordShape, key: Int, fromX: Float, x: Float, top: Float, g: Float, ink: Color) {
    val i = shape.notes.indexOfFirst { it.pitch.midi == key }
    if (i < 0) return
    val head = MusicSymbols.NOTE_WIDTH * g * HEAD_SHARE
    val side = if (shape.down) -1 else 1
    val y = top + PianoGeometry.down(shape.places[i]) * g + side * PianoGeometry.TIE_OFF * g
    val path = Path().apply {
        moveTo(fromX + head * PianoGeometry.TIE_IN, y)
        quadraticTo((fromX + x) / 2, y + side * PianoGeometry.TIE_RISE * g, x - head * PianoGeometry.TIE_IN, y)
    }
    drawPath(path, ink, style = Stroke(PianoGeometry.TIE_WIDTH.dp.toPx(), cap = StrokeCap.Round))
}

/** The flute's bar lines along its row, in dp at rest: between steps, and inside a step that runs over one. */
private fun barLinesOf(marks: List<LineMark>, starts: List<Float>): List<Float> = buildList {
    for ((i, mark) in marks.withIndex()) {
        when (mark) {
            LineMark.BarLine -> add(starts[i] + StaffGeometry.BAR_SLOT / 2)
            is LineMark.Step -> StaffGeometry.layout(mark).bars.forEach { add(starts[i] + it) }
            is LineMark.Breath -> Unit
        }
    }
}

/** Draws [layout] centred on [x] with its baseline at [baseline]. */
private fun DrawScope.drawCentred(layout: TextLayoutResult, x: Float, baseline: Float, color: Color) {
    drawText(layout, color = color, topLeft = Offset(x - layout.size.width / 2f, baseline - layout.firstBaseline))
}

/** [rest] at [x] on the staff whose top line is [top], [g] between lines: a whole rest from the fourth line, others on the middle. */
private fun DrawScope.drawRest(paint: Paint, rest: PianoRest, x: Float, top: Float, g: Float, ink: Color) {
    val symbol = when (rest.value) {
        NoteValue.WHOLE -> MusicSymbols.REST_WHOLE
        NoteValue.HALF, NoteValue.DOTTED_HALF -> MusicSymbols.REST_HALF
        NoteValue.QUARTER, NoteValue.DOTTED_QUARTER -> MusicSymbols.REST_QUARTER
        NoteValue.EIGHTH, NoteValue.DOTTED_EIGHTH -> MusicSymbols.REST_EIGHTH
        NoteValue.SIXTEENTH -> MusicSymbols.REST_SIXTEENTH
    }
    val baseline = if (rest.value == NoteValue.WHOLE) top + g else top + 2 * g
    drawMusicSymbol(paint, symbol, x, baseline, 4 * g * REST_SHARE, ink, Paint.Align.CENTER)
    if (rest.value.dotted) drawMusicSymbol(paint, MusicSymbols.DOT, x + 0.9f * g, top + 1.5f * g, 4 * g * REST_SHARE, ink, Paint.Align.CENTER)
}

/** Lower than this index: the first of these places, all sorted upward, above [value] ([strictly]) or at least it. */
private fun FloatArray.firstAbove(value: Float, strictly: Boolean): Int {
    var low = 0
    var high = size
    while (low < high) {
        val middle = (low + high) ushr 1
        if (if (strictly) this[middle] <= value else this[middle] < value) low = middle + 1 else high = middle
    }
    return low
}

/**
 * What drawing [chord] needs that stays the same frame to frame: its notes lowest first with their places, the stem's
 * side and whether it has one and a flag, each head's side of the stem ([side]: a second's upper head beside the stem
 * on its right, -1 on its left with the stem down, else 0), each head's symbol, and which heads are struck now (a head
 * tied in from the bar before is not: never lit, and its sign is not written again).
 */
internal class ChordShape(chord: PianoChord) {
    val notes = chord.notes.sortedBy { PianoGeometry.place(it) }
    val places = IntArray(notes.size) { PianoGeometry.place(notes[it]) }
    val down = PianoGeometry.stemDown(chord)
    val stem = PianoGeometry.hasStem(chord)
    val flag = notes.minOf { it.length.ticks } < PianoGeometry.QUARTER_TICKS
    val struck = BooleanArray(notes.size) { notes[it].pitch.midi !in chord.tiedIn }
    val symbols = Array(notes.size) {
        when {
            notes[it].length.ticks >= PianoGeometry.WHOLE_TICKS -> MusicSymbols.NOTE_WHOLE
            notes[it].length.ticks >= PianoGeometry.HALF_TICKS -> MusicSymbols.NOTE_HALF
            else -> MusicSymbols.NOTE_BLACK
        }
    }
    val side = IntArray(notes.size)
    /** The leftmost and rightmost of [side], each 0 at the least that way. */
    val leftmost: Int
    val rightmost: Int

    init {
        // A second beside the head under it (stem up) or over it (stem down) stands on the stem's other side.
        val order = if (down) notes.indices.reversed() else notes.indices
        var last: Int? = null
        var lastShifted = false
        for (i in order) {
            val place = places[i]
            val second = last != null && kotlin.math.abs(place - last) == 1 && !lastShifted
            side[i] = if (second) (if (down) -1 else 1) else 0
            lastShifted = second
            last = place
        }
        leftmost = minOf(0, side.minOrNull() ?: 0)
        rightmost = maxOf(0, side.maxOrNull() ?: 0)
    }
}

/**
 * How far [this] rest reaches either side of the x it is drawn at, [g] between lines, in dp as drawn: its glyph's own width
 * ([MusicSymbols], the font's advance, which [drawRest] centres it by) at [REST_SHARE] of the em, and a dotted one's dot
 * 0.9 [g] right of its centre. A whole and a half rest are the block's width, a quarter, an eighth and a sixteenth each their own.
 */
private fun PianoRest.reach(g: Float): ClosedFloatingPointRange<Float> {
    val width = when (value) {
        NoteValue.WHOLE, NoteValue.HALF, NoteValue.DOTTED_HALF -> MusicSymbols.REST_BLOCK_WIDTH
        NoteValue.QUARTER, NoteValue.DOTTED_QUARTER -> MusicSymbols.REST_QUARTER_WIDTH
        NoteValue.EIGHTH, NoteValue.DOTTED_EIGHTH -> MusicSymbols.REST_EIGHTH_WIDTH
        NoteValue.SIXTEENTH -> MusicSymbols.REST_SIXTEENTH_WIDTH
    }
    val half = width * g * REST_SHARE / 2
    val right = if (value.dotted) 0.9f * g + MusicSymbols.DOT_WIDTH * g * REST_SHARE / 2 else half
    return -half..maxOf(half, right)
}

/**
 * How far [this] chord's heads reach either side of its x, [g] between lines, in the unit of [g]: the heads (a second's beside
 * the stem too) and a black note's sign before the leftmost, where [drawChord] puts it. What the lit rectangle holds.
 */
private fun ChordShape.reach(g: Float): ClosedFloatingPointRange<Float> {
    val head = MusicSymbols.NOTE_WIDTH * g * HEAD_SHARE
    val edge = leftmost * head - head / 2
    var left = edge
    for ((i, note) in notes.withIndex()) {
        val alter = note.pitch.alter
        if (alter == 0 || !struck[i]) continue
        val sign = if (alter > 0) Accidental.SHARP else Accidental.FLAT
        left = minOf(left, edge - 0.2f * g - MusicSymbols.widthOf(sign) * g * SIGN_SHARE)
    }
    return left..(rightmost * head + head / 2)
}

/**
 * [shape]'s chord with its heads centred on [x], on the staff whose top line is [top], [g] between lines: ledger lines,
 * the heads (a second's upper head beside the stem on its right, a lower one on its left with the stem down), a black
 * note's sign, the stem and a flag. With [lit], the heads and signs in the letters' colours, but for a head tied in.
 */
private fun DrawScope.drawChord(paint: Paint, shape: ChordShape, x: Float, top: Float, g: Float, ink: Color, lit: List<Color>?) {
    val em = 4 * g
    val head = MusicSymbols.NOTE_WIDTH * g * HEAD_SHARE
    val notes = shape.notes
    val down = shape.down
    fun y(place: Int) = top + PianoGeometry.down(place) * g
    val left = x - head / 2 + shape.leftmost * head - 0.4f * g
    val right = x + head / 2 + shape.rightmost * head + 0.4f * g
    val low = shape.places.first()
    val high = shape.places.last()
    for (q in -2 downTo low step 2) drawLine(ink, Offset(left, y(q)), Offset(right, y(q)), LINE_WIDTH.dp.toPx())
    for (q in 10..high step 2) drawLine(ink, Offset(left, y(q)), Offset(right, y(q)), LINE_WIDTH.dp.toPx())
    val one = lit?.let { colours -> notes.singleOrNull()?.takeIf { shape.struck[0] }?.let { colours[it.pitch.letter.ordinal] } } ?: ink
    if (shape.stem) {
        val stem = STEM_WIDTH.dp.toPx()
        val stemX = if (down) x - head / 2 + stem / 2 else x + head / 2 - stem / 2
        val from = if (down) y(high) else y(low)
        val to = if (down) y(low) + PianoGeometry.STEM * g else y(high) - PianoGeometry.STEM * g
        drawLine(one, Offset(stemX, from), Offset(stemX, to), stem)
        if (shape.flag) {
            val flag = if (down) MusicSymbols.FLAG_EIGHTH_DOWN else MusicSymbols.FLAG_EIGHTH
            drawMusicSymbol(paint, flag, stemX - stem / 2, to, em * HEAD_SHARE, one)
        }
    }
    for ((i, note) in notes.withIndex()) {
        val struck = shape.struck[i]
        val colour = lit?.takeIf { struck }?.get(note.pitch.letter.ordinal) ?: ink
        val cx = x + shape.side[i] * head
        val cy = y(shape.places[i])
        drawMusicSymbol(paint, shape.symbols[i], cx, cy, em * HEAD_SHARE, colour, Paint.Align.CENTER)
        // No key signature on the piano's lines (the spec's "nothing to remember"): a black note carries its own sign.
        val alter = note.pitch.alter
        if (alter != 0 && struck) {
            val sign = if (alter > 0) Accidental.SHARP else Accidental.FLAT
            val signX = x + shape.leftmost * head - head / 2 - 0.2f * g - MusicSymbols.widthOf(sign) * g * SIGN_SHARE / 2
            drawMusicSymbol(paint, MusicSymbols.of(sign), signX, cy, em * SIGN_SHARE, colour, Paint.Align.CENTER)
        }
    }
}
