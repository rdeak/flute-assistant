// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.graphics.Paint
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.HairpinSpan
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.hairpins
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.drawMusicSymbol

// The marks and loud and soft on the flute's staff (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`,
// "The staff"; where each stands is `MarkGeometry`): a step draws its own marks and loudness, so they scroll with it, and
// the hairpins are a layer over the row, as the slurs are.


/** Where a hairpin is drawn along the row, in dp at rest from the row's first mark: from [x0] to [x1]. */
internal data class HairpinShape(val x0: Float, val x1: Float, val kind: Hairpin)

/**
 * Where [spans] are drawn along the row whose marks are [lineMarks], laid at [starts]: from [MarkGeometry.HAIRPIN_END_AIR]
 * after its item's loudness mark, or [MarkGeometry.HAIRPIN_LEAD] before its head, to [MarkGeometry.HAIRPIN_END_AIR] before
 * the next mark (a loudness mark's ink, or the next hairpin's start), or before the end of the last item's room. One with
 * less than [MarkGeometry.HAIRPIN_LEAST] between those (marks under short notes side by side) is drawn that long, its
 * middle midway between them: a hairpin the child stuck on is always seen (the final review of 2026-12-09). The last item
 * is the last of the child's own, the first [owned] of [tune] (since 2026-12-22, the user's pick): the first screen's page
 * goes on with a rest to the piano's end, and a hairpin never ended ran on under all of it.
 */
internal fun hairpinShapes(
    spans: List<HairpinSpan>,
    tune: List<LineItem>,
    lineMarks: List<LineMark>,
    starts: List<Float>,
    places: Map<Int, StepPlace> = stepPlaces(lineMarks, starts),
    owned: Int = tune.size,
): List<HairpinShape> {
    if (spans.isEmpty()) return emptyList()
    val air = MarkGeometry.HAIRPIN_END_AIR
    val last = lineMarks.indexOfLast { mark ->
        when (mark) {
            is LineMark.Step -> mark.index < owned
            is LineMark.Breath -> mark.index < owned
            LineMark.BarLine -> false
        }
    }
    val end = if (last < 0) 0f else starts[last + 1]
    return spans.mapNotNull { span ->
        val head = places[span.from]?.heads?.first() ?: return@mapNotNull null
        val x0 = tune[span.from].marks.loudness?.let { head + loudHalf(it) + air } ?: (head - MarkGeometry.HAIRPIN_LEAD)
        val x1 = when (val to = span.to) {
            null -> end - air
            else -> {
                val next = places[to]?.heads?.first() ?: return@mapNotNull null
                tune[to].marks.loudness?.let { next - loudHalf(it) - air } ?: (next - MarkGeometry.HAIRPIN_LEAD - air)
            }
        }
        if (x1 - x0 >= MarkGeometry.HAIRPIN_LEAST) {
            HairpinShape(x0, x1, span.kind)
        } else {
            val middle = (x0 + x1) / 2
            HairpinShape(middle - MarkGeometry.HAIRPIN_LEAST / 2, middle + MarkGeometry.HAIRPIN_LEAST / 2, span.kind)
        }
    }
}

/** Half the width of [loudness]'s ink: it stands centered under its head. */
private fun loudHalf(loudness: Loudness): Float = MarkGeometry.loudInk(loudness).let { (it.right - it.left) / 2 }

/**
 * The color a mark is drawn in: the staff's ink, the current note's too (the spec's call): the lit color goes to the
 * head, stem, flag, dot and sign, never to the marks.
 */
internal fun markInk(ink: StaffInk): Color = ink.line

/**
 * [item]'s marks, drawn by its step in the staff's dp at rest ([atStaff]), with [under] of room under the staff:
 * staccato, tenuto and the accent under the first head ([underMarks], [MarkGeometry.underMarks]'s places); the fermata over the last head, or a
 * rest's over the staff ([MarkGeometry.fermataTop]; over the beam its last piece is under, [fermataBeam], `fermataBeams`);
 * pp to ff centered under the first head on the loudness line.
 */
internal fun DrawScope.drawStickers(
    item: LineItem,
    heads: List<Float>,
    ink: StaffInk,
    under: Float,
    underMarks: List<Pair<Articulation, Float>> = MarkGeometry.underMarks(item),
    fermataBeam: Float? = null,
) {
    val marks = item.marks
    if (marks.isEmpty || heads.isEmpty()) return
    val color = markInk(ink)
    val markEm = StaffGeometry.EM * MarkGeometry.MARK_SHARE
    for ((articulation, middle) in underMarks) {
        val baseline = middle - MarkGeometry.markHeight(articulation) / 2 // the marks under a head hang from their baseline
        drawMusicSymbol(ink.symbols, MarkGeometry.symbol(articulation), heads.first(), baseline, markEm, color, Paint.Align.CENTER)
    }
    MarkGeometry.fermataTop(item, fermataBeam)?.let { top ->
        val baseline = top + MusicSymbols.FERMATA_RISE * MarkGeometry.MARK_SPACE
        drawMusicSymbol(ink.symbols, MusicSymbols.FERMATA_ABOVE, heads.last(), baseline, markEm, color, Paint.Align.CENTER)
    }
    marks.loudness?.let { loudness ->
        // The letters lean past their advance on the left: the ink's middle, not the advance's, stands under the head.
        val x = heads.first() - MarkGeometry.loudInk(loudness).middle
        drawMusicSymbol(ink.symbols, MarkGeometry.symbol(loudness), x, MarkGeometry.loudBaseline(under), StaffGeometry.EM * MarkGeometry.LOUD_SHARE, color)
    }
}

/**
 * The hairpins over the row ([hairpins]): two lines on the loudness line, [MarkGeometry.HAIRPIN_OPEN] open at the wide end,
 * in the staff's ink. A [RowLayer] as the slurs are, clipped at the row's sides only, so one whose start has slid out is
 * drawn from the row's edge; built once per tune, never one node as wide as the row. [owned]: how many of [tune]'s items
 * are the child's own, where one never ended ends ([hairpinShapes]).
 */
@Composable
internal fun HairpinLayer(
    tune: List<LineItem>,
    lineMarks: List<LineMark>,
    starts: List<Float>,
    places: Map<Int, StepPlace>,
    listState: LazyListState,
    ink: StaffInk,
    owned: Int = tune.size,
) {
    val shapes = remember(tune, lineMarks, starts, places, owned) { hairpinShapes(hairpins(tune), tune, lineMarks, starts, places, owned) }
    if (shapes.isEmpty()) return
    val middle = MarkGeometry.loudBaseline(LocalStaffUnder.current) - MarkGeometry.HAIRPIN_OVER_BASE
    RowLayer(starts, listState) {
        for (shape in shapes) drawHairpin(shape, middle, markInk(ink))
    }
}

/** One hairpin: a crescendo opens from its point at [HairpinShape.x0], a diminuendo closes to its point at [HairpinShape.x1]. */
private fun DrawScope.drawHairpin(shape: HairpinShape, middle: Float, color: Color) {
    val half = MarkGeometry.HAIRPIN_OPEN / 2
    val (point, open) = if (shape.kind == Hairpin.CRESCENDO) shape.x0 to shape.x1 else shape.x1 to shape.x0
    for (side in listOf(-half, half)) {
        drawLine(color, Offset(point, middle), Offset(open, middle + side), MarkGeometry.HAIRPIN_WIDTH, StrokeCap.Round)
    }
}

/**
 * What a step's description says of its [marks], after its name and length: ", staccato, forte, crescendo begins"
 * (the articulations, the fermata, the loudness, then the hairpin); none without marks.
 */
@Composable
internal fun markWords(marks: Marks): String? {
    if (marks.isEmpty) return null
    val words = ArrayList<String>()
    for (articulation in Articulation.entries) if (articulation in marks.articulations) words += stringResource(articulationWord(articulation))
    if (marks.fermata) words += stringResource(R.string.flute_sticker_fermata)
    marks.loudness?.let { words += stringResource(loudnessWord(it)) }
    marks.hairpin?.let {
        words += stringResource(if (it == Hairpin.CRESCENDO) R.string.flute_hairpin_cresc_begins else R.string.flute_hairpin_dim_begins)
    }
    return words.joinToString("") { ", $it" }
}

/** The word for [articulation], the sticker's own name too. */
@StringRes
internal fun articulationWord(articulation: Articulation): Int = when (articulation) {
    Articulation.STACCATO -> R.string.flute_sticker_staccato
    Articulation.ACCENT -> R.string.flute_sticker_accent
    Articulation.TENUTO -> R.string.flute_sticker_tenuto
}

/** The word for [loudness], the sticker's own name too. */
@StringRes
internal fun loudnessWord(loudness: Loudness): Int = when (loudness) {
    Loudness.PP -> R.string.flute_sticker_pp
    Loudness.P -> R.string.flute_sticker_p
    Loudness.MP -> R.string.flute_sticker_mp
    Loudness.MF -> R.string.flute_sticker_mf
    Loudness.F -> R.string.flute_sticker_f
    Loudness.FF -> R.string.flute_sticker_ff
}
