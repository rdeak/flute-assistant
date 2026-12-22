// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.SlurArc
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.yOf
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

// The slurs and ties over the staff's row, and the arcs under its name pills: where each stands and how it is drawn.
// The curves themselves are SlurPath.kt's.

/**
 * Where a step's pieces stand along the row, in dp at rest from its first mark: each piece's head and its pill's middle (a
 * tied note is one step, since 2026-11-26).
 */
internal class StepPlace(val heads: List<Float>, val pills: List<Float>, val signed: Boolean = false)

internal fun stepPlaces(lineMarks: List<LineMark>, starts: List<Float>): Map<Int, StepPlace> =
    lineMarks.withIndex().filter { it.value is LineMark.Step }.associate { (at, mark) ->
        val step = mark as LineMark.Step
        val layout = StaffGeometry.layout(step)
        step.index to StepPlace(layout.heads.map { starts[at] + it }, layout.pills.map { starts[at] + it }, signed = step.sign != null)
    }

/**
 * The arcs over joined notes (since 2026-11-16, the ⌒ key; the staff line's [SlurArc]s since 2026-11-26): a slur under the heads in ink, a crescent
 * ([StaffGeometry.slurCurve]) passing under the heads and ties between its ends, with one muted arc under the name pills
 * of its notes (a tie between two presses of one note is no arc here since 2026-11-25: it is drawn inside the one note its
 * run is written as);
 * and, while [joinWaiting], a dashed half arc running on from the last note, on the staff and under its pill. The arcs under
 * the pills are drawn only with the pills ([names], and the staff's names row, `LocalStaffNamesRow`; since 2026-12-11). One layer
 * over the row, placed from the row's own layout at every frame as [WalkingAnimal] is, so an arc whose first note has
 * scrolled away is still drawn, and clipped at the row's sides only.
 */
@Composable
internal fun SlurLayer(
    tune: List<LineItem>,
    slurs: List<SlurArc>,
    places: Map<Int, StepPlace>,
    starts: List<Float>,
    listState: LazyListState,
    joinWaiting: Boolean,
    ink: StaffInk,
    selectedIndex: Int? = null,
    names: Boolean = true,
    caret: Int = tune.size,
) {
    // From the note before the caret (since 2026-12-12; the last note before), or, with a step chosen (since 2026-11-24),
    // from the note before it.
    val waitingFrom = ScoreWriter.joinFrom(tune, selectedIndex, caret)?.takeIf { joinWaiting }
    val waitingOn = waitingFrom?.let { tune[it] as Sounding }
    if (slurs.isEmpty() && waitingOn == null) return
    val muted = FluteTheme.colors.mutedText
    // The arcs under the pills stand as much lower as the names do (since 2026-12-09), and go with them (since 2026-12-11):
    // none while the pills are not drawn, at rest on the first screen or with no names row.
    val under = LocalStaffUnder.current
    val pillTop = StaffGeometry.pillArcTop(under, pills = names && LocalStaffNamesRow.current)
    // Built once per tune and look, not on every frame the row scrolls or the animal hops.
    val drawings = remember(tune, slurs, places, waitingFrom, ink.line, muted, pillTop) {
        slurs.flatMap { joinArc(it, tune, places, ink.line, muted, pillTop, under) } +
            (waitingOn?.let { note -> places[waitingFrom]?.let { waitingArc(it, note, ink.line, muted, pillTop) } } ?: emptyList())
    }
    RowLayer(starts, listState) {
        for (drawing in drawings) drawPath(drawing.path, drawing.color, style = drawing.style)
    }
}

/**
 * A layer over the row (the slurs, the beams since 2026-11-25), placed from the row's own layout at every frame as
 * [WalkingAnimal] is, so what it draws for a step that has scrolled away is still drawn, and clipped at the row's sides
 * only; [draw] draws in the staff's dp at rest ([atStaff]).
 */
@Composable
internal fun RowLayer(starts: List<Float>, listState: LazyListState, draw: DrawScope.() -> Unit) {
    val s = LocalStaffScale.current
    val room = LocalStaffRoom.current
    Box(
        Modifier
            .fillMaxSize()
            .clippedAtRowSides(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .followsRow(starts, listState, s)
                .drawBehind { atStaff(s, room) { draw() } },
        )
    }
}

/**
 * Keeps a layer over the row on the row: where the row stands is read from its own layout ([listState], its items starting
 * at [starts], dp at rest, at [scale]) inside the layer, so a scroll only moves the layer: what it draws is not drawn again,
 * and neither is the stage under it. The first item shown is the reference, as for the walking animal; while the row has
 * laid nothing out the layer does not show.
 */
internal fun Modifier.followsRow(starts: List<Float>, listState: LazyListState, scale: Float): Modifier = graphicsLayer {
    val info = listState.layoutInfo
    val first = info.visibleItemsInfo.firstOrNull()
    val firstStart = first?.let { starts.getOrNull(it.index) }
    alpha = if (firstStart == null) 0f else 1f
    if (first != null && firstStart != null) translationX = info.beforeContentPadding + first.offset - firstStart * scale * density
}

/**
 * Clips a layer over the row (the slurs, the walking animal) at the row's sides only: the animal's hop, a slur's
 * belly and the highest note's stem may reach above or below the box.
 */
internal fun Modifier.clippedAtRowSides(): Modifier =
    drawWithContent { clipRect(top = -size.height, bottom = size.height * 2) { this@drawWithContent.drawContent() } }

/** The y of a note's head on the staff. */
private fun headY(note: Sounding): Float = yOf(note.pitch.place)

/** One stroke or fill of the slur layer, in dp, made once and drawn on every frame. */
private class ArcDrawing(val path: Path, val color: Color, val style: DrawStyle = Fill)

private fun pillArc(from: Float, to: Float, color: Color, top: Float) =
    ArcDrawing(pillArcPath(from, to, top), color, Stroke(2f, cap = StrokeCap.Round))

/**
 * What one slur ([SlurArc]) draws, in dp: the slur and its arc under the pills. A tie is drawn inside the one note its
 * run is written as (`drawStep`, since 2026-11-25), so the slur layer is handed none.
 */
private fun joinArc(arc: SlurArc, tune: List<LineItem>, places: Map<Int, StepPlace>, ink: Color, muted: Color, pillTop: Float?, under: Float): List<ArcDrawing> {
    val from = places[arc.from] ?: return emptyList()
    val to = places[arc.to] ?: return emptyList()
    val slur = ArcDrawing(slurPath(slurFor(arc, tune, places, under)), ink)
    return listOfNotNull(slur, pillTop?.let { pillArc(from.pills.first(), to.pills.last(), muted, it) })
}

/**
 * The slur of [arc] (not a tie), from its first note's head to its last's, passing under what lies between, with [under]
 * of room under the staff. Since 2026-12-09 the marks under its notes stand inside it (the spec's call): it passes under
 * them, and an end head with marks starts or ends it [MarkGeometry.SLUR_UNDER_MARKS] under their foot.
 */
internal fun slurFor(arc: SlurArc, tune: List<LineItem>, places: Map<Int, StepPlace>, under: Float = 0f): StaffGeometry.SlurCurve {
    val from = places.getValue(arc.from)
    val to = places.getValue(arc.to)
    val first = tune[arc.from] as Sounding
    val last = tune[arc.to] as Sounding
    // Everything between the slur's two end heads it must pass under: the other heads, and the ties under them.
    val tieLow = StaffGeometry.TIE_LOW
    val clear = mutableListOf<Pair<Float, Float>>()
    for (index in arc.from..arc.to) {
        val note = tune[index] as Sounding
        val place = places[index] ?: continue
        val y = headY(note)
        place.heads.forEachIndexed { k, x ->
            val end = (index == arc.from && k == 0) || (index == arc.to && k == place.heads.lastIndex)
            if (!end) clear += x to y + StaffGeometry.HEAD_RY
        }
        // The marks under the first head, unless the slur starts or ends there, under them.
        val foot = MarkGeometry.marksFoot(note)
        val endsUnder = index == arc.from || (index == arc.to && place.heads.size == 1)
        if (foot != null && !endsUnder) clear += place.heads.first() to foot
        place.heads.zipWithNext().forEach { (a, b) -> clear += (a + b) / 2 to y + tieLow }
        // A sign before a head the slur reaches, its foot cleared by SIGN_SLUR_AIR rather than a head's SLUR_CLEAR
        // (the final review's look: a slur coming down onto F♯ ran through its sharp). The first note's sign is behind it.
        if (place.signed && index != arc.from) {
            val sign = place.heads.first() - StaffGeometry.SIGN_X
            val foot = y + StaffGeometry.SIGN_BELOW - StaffGeometry.SLUR_CLEAR + StaffGeometry.SIGN_SLUR_AIR
            for (x in listOf(sign - StaffGeometry.SIGN_HALF_WIDTH + 2f, sign + StaffGeometry.SIGN_HALF_WIDTH - 2f)) clear += x to foot
        }
    }
    val floor = StaffGeometry.NAMES_TOP + under - StaffGeometry.SLUR_PILL_AIR
    val lastY = if (to.heads.size == 1) endY(last) else headY(last)
    return StaffGeometry.slurCurve(from.heads.first(), endY(first), to.heads.last(), lastY, clear, floor)
}

/** The head height a slur's end at [note] is drawn from: the head's, or, with marks under it, as far down as puts the end under them. */
private fun endY(note: Sounding): Float {
    val foot = MarkGeometry.marksFoot(note) ?: return headY(note)
    return maxOf(headY(note), foot + MarkGeometry.SLUR_UNDER_MARKS - StaffGeometry.SLUR_END_DROP)
}

/**
 * Where the dashed arc of a join waiting on [note], drawn at [place], starts: along the row and down the staff, in dp at
 * rest. Where a slur's end at that note does ([endY]): under its head, or under the marks under its head (since 2026-12-22:
 * it started at the head and ran through a staccato dot or an accent).
 */
internal fun waitingArcStart(place: StepPlace, note: Sounding): Pair<Float, Float> =
    place.heads.last() + StaffGeometry.SLUR_END_INSET to endY(note) + StaffGeometry.SLUR_END_DROP

/** What the join waiting for its next note draws: a dashed half arc running on from the last note's head ([waitingArcStart]), and from under its pill. */
private fun waitingArc(place: StepPlace, note: Sounding, ink: Color, muted: Color, pillTop: Float?): List<ArcDrawing> {
    val dashes = PathEffect.dashPathEffect(floatArrayOf(3f, 4f))
    val (x, y) = waitingArcStart(place, note)
    val staff = ArcDrawing(
        Path().apply {
            val l = StaffGeometry.WAITING_ARC_LENGTH
            moveTo(x, y)
            cubicTo(x + l * 0.3f, y + 7f, x + l * 0.7f, y + 8f, x + l, y + 6f)
        },
        ink,
        Stroke(2.2f, cap = StrokeCap.Round, pathEffect = dashes),
    )
    val pill = place.pills.last() + 3f
    val pills = pillTop?.let { top ->
        ArcDrawing(
            Path().apply {
                val l = StaffGeometry.WAITING_ARC_LENGTH - 2f
                moveTo(pill, top)
                quadraticTo(pill + l * 0.45f, top + 8f, pill + l, top + 6f)
            },
            muted,
            Stroke(2f, cap = StrokeCap.Round, pathEffect = dashes),
        )
    }
    return listOfNotNull(staff, pills)
}
