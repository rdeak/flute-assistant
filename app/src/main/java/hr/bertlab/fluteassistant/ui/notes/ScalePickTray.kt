// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.notes.ScalePickTrayGeometry.Cell
import hr.bertlab.fluteassistant.ui.notes.ScalePickTrayGeometry.KindMark
import hr.bertlab.fluteassistant.ui.notes.ScalePickTrayGeometry.More
import hr.bertlab.fluteassistant.ui.notes.ScalePickTrayGeometry.Thing
import hr.bertlab.fluteassistant.ui.notes.ScalePickTrayGeometry.Tray
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.Sun

/*
 * The scales game's Pick upright as a tray (2026-12-08, spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The hero row
 * upright" and "The tray"; the user's "A" to the drawing): one button as wide as the screen under the name button, which has the
 * hero row to itself, holding "🎒 Pick", a thin upright rule and a bead for every chosen thing, a kind after a kind, each kind led by its
 * emoji. Which bead stands in which row, and every number of the button, are [ScalePickTrayGeometry]'s; here they are drawn. The rows
 * ([ScalePickRows]) are drawn from either of its layouts, the tray's or the sideways corner's.
 */

/**
 * The tray as worked out once for a tab's row: its [layout] ([ScalePickTrayGeometry.tray]: the beads' size and which cells stand in which
 * row) and the word's room ([wordRoom], [trayWordRoom]) they were fitted beside, so the tray draws its word in the room its rows were
 * counted with.
 */
internal data class TrayLayout(val layout: Tray, val wordRoom: Dp)

/**
 * The tray for [choice] in a tab's row [width] wide: worked out once, where the tab's least height is, and handed to [ScalePickTray]. The
 * beads' room is the row less the tray's insets and the word's room ([ScalePickTrayGeometry.beadsRoom]), the same at every text size.
 */
@Composable
internal fun rememberScaleTray(choice: ScaleChoice, width: Dp): TrayLayout {
    val word = trayWordRoom(stringResource(R.string.pick_notes))
    val widths = rememberBeadWidths()
    // Counted in the screen's whole pixels, as each cell, gap and inset is drawn (2026-12-17: a French row ran 1.4 dp past its room).
    val pixel = 1f / LocalDensity.current.density
    return remember(choice, width, word, widths, pixel) {
        val room = ScalePickTrayGeometry.beadsRoom(width.value, word.value, pixel)
        TrayLayout(ScalePickTrayGeometry.tray(choice.inOrder, room, widths, pixel), word)
    }
}

/**
 * How wide a thing's bead is at a bead size, both in dp: its label measured as [PickBead] fits it ([beadWidth]), so the rows count a bead
 * that widened into a pill (2026-12-17, four more languages). New with the language.
 */
@Composable
internal fun rememberBeadWidths(): (ScaleItem, Float) -> Float {
    val resources = LocalResources.current
    val locales = resources.configuration.locales
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(resources, locales, density, measurer) {
        { item, bead -> beadWidth(scaleItemLabel(resources, item), bead.dp, measurer, density).value }
    }
}

/**
 * The scales game's two rows upright, on the question and on the summary: [row] (the hero row, [HeroRowHeight] tall: the name button or
 * the fingering, or the summary's headline, the whole width) and under it the tray ([ScalePickTray]) of [tray] for [scales], its face
 * [ScalePickTrayGeometry.UNDER_NAME] under the name button's shadow, and as much room under its own shadow as the hero row keeps under
 * the notes' Pick ([ScalePickTrayGeometry.HERO_FOOT]), so the card stands as far under the tray as it stands under Pick in the other games.
 * 72 dp more than the hero row alone, with a tray of its own height. The tray rings the round's thing ([ScaleUiState.turn]): on the summary
 * the thing just played.
 */
@Composable
internal fun ScaleRowAndTray(tray: TrayLayout, scales: ScaleUiState, onChoose: () -> Unit, row: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        row()
        ScalePickTray(
            tray = tray,
            progress = scales.progress,
            now = scales.turn.item,
            onChoose = onChoose,
            modifier = Modifier.padding(
                top = (ScalePickTrayGeometry.UNDER_NAME - ScalePickTrayGeometry.HERO_FOOT).dp,
                bottom = ScalePickTrayGeometry.HERO_FOOT.dp,
            ),
        )
    }
}

/**
 * Pick as the tray: the whole width, one button ("Choose scales"), [now] ringed. Tag "scale_pick_tray".
 *
 * A [ChunkyButton] of the name button's face and shadow ([ScalePickTrayGeometry.FACE], [ScalePickTrayGeometry.DEPTH]), taller by
 * [ScalePickTrayGeometry.growth] where its rows need more than two rows of 20 dp beads, its corners [ScalePickTrayGeometry.FACE_CORNER]
 * whatever its height. Inside, from its start ([ScalePickTrayGeometry.INSETS]): [ScalePickTrayGeometry.SIDE] in from the outline, the
 * backpack, a gap and the word ("Pick", "Odaberi", `pick_notes`), the rule in the border's colour with its air either side, the rows
 * ([ScalePickRows]) in the middle of the face, up and down, and [ScalePickTrayGeometry.SIDE] at the end. The word stands in
 * [TrayLayout.wordRoom], its width at the text's normal size, so larger text shrinks it into that room ([PickWordFloor] at the least) and
 * never takes the beads'. A tap anywhere on it opens Pick ([onChoose]); a bead takes no tap of its own. A screen reader hears the one
 * button, "Choose scales", as the Pick button was named: the word and the beads' labels are hidden from it, and the emoji say nothing.
 */
@Composable
internal fun ScalePickTray(
    tray: TrayLayout,
    progress: ScaleProgress,
    now: ScaleItem?,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluteTheme.colors
    val description = stringResource(R.string.choose_scales)
    val style = trayWordStyle()
    ChunkyButton(
        onClick = onChoose,
        shape = RoundedCornerShape(ScalePickTrayGeometry.FACE_CORNER.dp),
        depth = ScalePickTrayGeometry.DEPTH.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = ScalePickTrayGeometry.DEPTH.dp)
            .height((ScalePickTrayGeometry.FACE + ScalePickTrayGeometry.growth(tray.layout)).dp)
            .testTag("scale_pick_tray")
            .semantics { contentDescription = description },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = OutlineWidth + ScalePickTrayGeometry.SIDE.dp),
        ) {
            // A picture in dp, its text box held to its picture as the Pick button's is (the box is wider than the picture).
            val backpack = ScalePickTrayGeometry.BACKPACK.dp
            Emoji(
                BACKPACK_EMOJI,
                size = backpack,
                modifier = Modifier.testTag("scale_pick_backpack").width(backpack).wrapContentWidth(unbounded = true),
            )
            Spacer(Modifier.width(ScalePickTrayGeometry.WORD_GAP.dp))
            Text(
                stringResource(R.string.pick_notes),
                style = style,
                maxLines = 1,
                autoSize = shrinkTo(PickWordFloor, style.fontSize),
                modifier = Modifier.width(tray.wordRoom).semantics { hideFromAccessibility() },
            )
            Spacer(Modifier.width(ScalePickTrayGeometry.RULE_GAP.dp))
            Box(
                Modifier
                    .width(ScalePickTrayGeometry.RULE.dp)
                    .fillMaxHeight()
                    .padding(vertical = OutlineWidth + ScalePickTrayGeometry.RULE_INSET.dp)
                    .background(colors.border),
            )
            Spacer(Modifier.width(ScalePickTrayGeometry.RULE_GAP.dp))
            // Never squeezed: the rows were fitted to this room in dp, and a dp's whole pixels can add up to a pixel or two more.
            ScalePickRows(tray.layout, progress, now, Modifier.wrapContentWidth(Alignment.Start, unbounded = true))
        }
    }
}

/** A cell's place in the rows as drawn: its [row], counted from the first, and its [index] in that row, from the kind's emoji or first bead. */
internal data class ScalePickCell(val row: Int, val index: Int)

/**
 * The rows as drawn, for a test: a kind's emoji or a thing's label a cell ("…" for the plain bead), the bead's size, the ringed thing's label
 * ([now]) and its place ([nowAt]). A label says nothing of which bead is ringed where several share it (a scale, an arpeggio and a chromatic
 * scale of G are three "G"), so the place is what a test asks.
 */
internal data class ScalePickDrawn(val bead: Float, val rows: List<List<String>>, val now: String?, val nowAt: ScalePickCell?)

internal val ScalePickDrawnKey = SemanticsPropertyKey<ScalePickDrawn>("ScalePickDrawn")
private var SemanticsPropertyReceiver.scalePickDrawn by ScalePickDrawnKey

/**
 * The cells of a tray's rows as beads and marks, [tray]'s sizes, [now] ringed: drawn from either of [ScalePickTrayGeometry]'s layouts,
 * the tray's or the sideways corner's ([Tray.indent], [More]).
 *
 * A kind's mark is its emoji ([kindEmoji], the name button's), a picture the size of a bead; a thing's bead is [scaleItemBead]'s ([progress]:
 * solid once learned), drawn as Pick's other beads are ([PickBead], one text measurer for them all); the plain bead is [PlainBead]. Between
 * two cells [Tray.gap], and [ScalePickTrayGeometry.KIND_GAP] before a mark that does not begin its row; a corner's row that begins with a
 * bead stands under its kind's first bead ([Tray.indent]). The ring on [now] (the place it stands in the rows, [ScalePickCell]) is drawn over
 * the bead's neighbours and outside its outline ([ringed]), so it moves no cell.
 */
@Composable
internal fun ScalePickRows(tray: Tray, progress: ScaleProgress, now: ScaleItem?, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    val outline = FluteTheme.colors.outline
    val measurer = rememberTextMeasurer()
    val bead = tray.bead.dp
    val gap = tray.gap.dp
    val letterStyle = beadLetterStyle(bead)
    // The ringed cell is a place in the rows, and the ring is drawn where that place is: what a test reads is where the ring is.
    val ringedAt = remember(tray, now) {
        now?.let { item ->
            tray.rows.indexOfFirst { Thing(item) in it }.takeIf { it >= 0 }?.let { row -> ScalePickCell(row, tray.rows[row].indexOf(Thing(item))) }
        }
    }
    val drawn = remember(tray, ringedAt, resources) {
        val words = tray.rows.map { row -> row.map { cellWords(resources, it) } }
        ScalePickDrawn(tray.bead, words, ringedAt?.let { words[it.row][it.index] }, ringedAt)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(tray.rowGap.dp),
        modifier = modifier.semantics { scalePickDrawn = drawn },
    ) {
        tray.rows.forEachIndexed { rowIndex, row ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (tray.indent && row.first() !is KindMark) Spacer(Modifier.width(bead + gap))
                row.forEachIndexed { index, cell ->
                    if (index > 0) Spacer(Modifier.width(if (cell is KindMark) ScalePickTrayGeometry.KIND_GAP.dp else gap))
                    when (cell) {
                        is KindMark -> KindMarkCell(cell.kind, bead)
                        is Thing -> PickBead(
                            scaleItemBead(resources, cell.item, progress),
                            bead,
                            letterStyle,
                            measurer,
                            Modifier
                                .testTag("scale_pick_bead")
                                .then(if (ScalePickCell(rowIndex, index) == ringedAt) Modifier.ringed(outline, tray.bead) else Modifier),
                        )
                        More -> PlainBead(bead, Modifier.testTag("scale_pick_bead"), letterStyle)
                    }
                }
            }
        }
    }
}

/** A kind's mark: its emoji as a picture [bead] dp across, its text box (wider and taller than the picture) held to the bead's room. */
@Composable
private fun KindMarkCell(kind: ScaleKind, bead: Dp) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(bead).testTag("scale_pick_kind")) {
        Emoji(kindEmoji(kind).first, size = bead, modifier = Modifier.wrapContentSize(unbounded = true))
    }
}

/** What a cell shows, in words: a kind's emoji, a thing's label ([scaleItemLabel]), the plain bead's "…". */
private fun cellWords(resources: Resources, cell: Cell): String = when (cell) {
    is KindMark -> kindEmoji(cell.kind).first
    is Thing -> scaleItemLabel(resources, cell.item)
    More -> MORE_BEAD
}

/**
 * The ring on the thing being played: [ScalePickTrayGeometry.ringSun] of the sun's yellow round the bead's outline and
 * [ScalePickTrayGeometry.ringInk] of [outline] round that, for a bead [bead] dp across, following the bead's shape (a circle, or a pill where
 * a label widened it). The widths are the same share of every bead (2 and 1.5 dp round a 20 dp bead), so a 12 dp bead's ring does not crowd
 * its neighbours. Drawn after the bead and over its neighbours (a 16 dp row's gap is 3 dp, the ring 2.8), outside the bead's box, so it takes no
 * room and moves nothing.
 */
private fun Modifier.ringed(outline: Color, bead: Float): Modifier = zIndex(1f).drawWithContent {
    drawContent()
    val sun = ScalePickTrayGeometry.ringSun(bead).dp.toPx()
    val ink = ScalePickTrayGeometry.ringInk(bead).dp.toPx()
    drawRing(out = sun / 2, stroke = sun, color = Sun)
    drawRing(out = sun + ink / 2, stroke = ink, color = outline)
}

/** A line [stroke] wide whose middle stands [out] outside the bead's edge, its ends rounded as the bead's. */
private fun DrawScope.drawRing(out: Float, stroke: Float, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(-out, -out),
        size = Size(size.width + 2 * out, size.height + 2 * out),
        cornerRadius = CornerRadius(size.height / 2 + out),
        style = Stroke(stroke),
    )
}

/** The tray's word: the Pick button's style at [ScalePickTrayGeometry.WORD_SIZE] on a [ScalePickTrayGeometry.WORD_LINE] line. */
@Composable
private fun trayWordStyle(): TextStyle =
    MaterialTheme.typography.titleMedium.copy(fontSize = ScalePickTrayGeometry.WORD_SIZE.sp, lineHeight = ScalePickTrayGeometry.WORD_LINE.sp)

/**
 * The word's room: its width at the text's normal size, whatever size the phone sets, in whole pixels. Measured as dp, so it does not grow
 * with large text, which shrinks the word into it instead.
 */
@Composable
private fun trayWordRoom(word: String): Dp {
    val style = trayWordStyle()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(word, style, density) {
        val normal = Density(density.density, fontScale = 1f)
        with(density) { measurer.measure(word, style, softWrap = false, maxLines = 1, density = normal).size.width.toDp() }
    }
}
