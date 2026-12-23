// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.fitOrScroll
import hr.bertlab.fluteassistant.ui.common.tourTarget
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** A group of a page of stickers: its [label] over its [items], in the page's order. */
internal class StickerGroup(@StringRes val label: Int, val items: List<ScaleItem>)

/**
 * A kind's page as groups, the one place they are said: what the page draws and what [ScaleStickersGeometry] counts its height by. The keys'
 * scales and arpeggios as majors and minors, the chromatic scales under "Start on", the dominant sevenths under "Dominant, in" and the
 * diminished one under "Diminished, start on".
 */
internal fun stickerGroups(kind: ScaleKind): List<StickerGroup> = when (kind) {
    ScaleKind.SCALE, ScaleKind.ARPEGGIO -> ScaleItems.of(kind).partition { !it.minor }.let { (majors, minors) ->
        listOf(StickerGroup(R.string.scale_row_major, majors), StickerGroup(R.string.scale_row_minor, minors))
    }
    ScaleKind.CHROMATIC -> listOf(StickerGroup(R.string.scale_row_start_on, ScaleItems.of(kind)))
    ScaleKind.SEVENTH -> ScaleItems.of(kind).filterIsInstance<SeventhChord>().partition { it.shape == Shape.DOMINANT_SEVENTH }
        .let { (dominant, diminished) ->
            listOf(StickerGroup(R.string.scale_row_dominant_in, dominant), StickerGroup(R.string.scale_row_diminished_on, diminished))
        }
}

/**
 * Whether [this] kind's page has the chips Minor as under its stickers: the scales' alone, since a minor's form is a scale's (a minor
 * arpeggio is the natural minor's). Said for every kind, so a new one has to say.
 */
internal val ScaleKind.hasForms: Boolean
    get() = when (this) {
        ScaleKind.SCALE -> true
        ScaleKind.ARPEGGIO, ScaleKind.CHROMATIC, ScaleKind.SEVENTH -> false
    }

/**
 * The stickers of [kind], every one of them (2026-12-22, spec `2026-12-22-scales-tap-to-play-design.md`, "The stickers"; the user's pick C,
 * in place of a list she made and the game drew from): a tap on a sticker plays that thing ([onPlay]), so nothing on the page is on or off
 * and there is no OK. Each is a [ScaleSticker] in its note's color, filled as far as it is learned ([progress]) with its star over the
 * corner. The stickers stand in groups under their labels ([stickerGroups]); on the scales' page the chips "Minor as" stand under them, one
 * choice of three ([form]) that every minor scale takes: a tap on one is [onForm] and plays nothing.
 *
 * Upright and on its side it is the same page, in the card's inside with the title elsewhere: the line's length and the chips' label (over
 * them, or beside them) are all that differs ([ScaleStickersGeometry]). The block stands in the middle of the room left over.
 * [modifier] brings the wait for a double tap (`OpenGame`'s): a sticker may stand where the tile that opened it stood.
 */
@Composable
internal fun ScaleStickers(
    kind: ScaleKind,
    form: Mode,
    progress: ScaleProgress,
    onPlay: (ScaleItem) -> Unit,
    onForm: (Mode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sideways = LocalSideways.current
    val groups = stickerGroups(kind)
    BoxWithConstraints(modifier.tourTarget(TourTarget.SCALE_CHOICES), contentAlignment = Alignment.TopCenter) {
        val keys = ScaleStickersGeometry.keys(kind, DpSize(maxWidth, maxHeight), sideways)
        val minHeight = ScaleStickersGeometry.minHeight(kind, sideways)
        // One size for every label of the page, the chips' too.
        val labels = groups.map { it.label } + if (kind.hasForms) listOf(R.string.scale_row_forms) else emptyList()
        val labelSize = labelSize(labels, keys.line)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ScaleStickersGeometry.GROUP_GAP, Alignment.CenterVertically),
            modifier = Modifier
                .fitOrScroll(fits = maxHeight >= minHeight, minHeight = minHeight)
                .fillMaxWidth()
                .padding(top = ScaleStickersGeometry.TOP_PAD, bottom = ScaleStickersGeometry.BOTTOM_PAD),
        ) {
            groups.forEach { group ->
                Column(Modifier.width(keys.line), verticalArrangement = Arrangement.spacedBy(ScaleStickersGeometry.LABEL_GAP)) {
                    GroupLabel(group.label, labelSize)
                    StickerLines(group.items, keys, progress, onPlay)
                }
            }
            if (kind.hasForms) FormChips(form, onForm, labelSize, beside = sideways, Modifier.width(keys.line))
        }
    }
}

/**
 * The stickers of [items] in lines of [keys]' columns. Each takes a tap as far as halfway to its neighbors, in 48 x 48 dp at least, and
 * [HitSlack] past it across the line: a width and a gap come to whole pixels, which left a hairline between two stickers that took no tap.
 */
@Composable
private fun StickerLines(items: List<ScaleItem>, keys: ScaleStickersGeometry.Keys, progress: ScaleProgress, onPlay: (ScaleItem) -> Unit) {
    HitAreas(DpSize(keys.width + keys.gap + HitSlack, keys.height + NoteKeyDepth + ScaleStickersGeometry.LINE_GAP)) {
        Column(verticalArrangement = Arrangement.spacedBy(ScaleStickersGeometry.LINE_GAP)) {
            items.chunked(keys.columns).forEach { line ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(keys.gap),
                    // Stickers and gaps come to whole pixels: a line a pixel or two longer than the block never squeezes its last sticker.
                    modifier = Modifier.height(keys.height + NoteKeyDepth).wrapContentWidth(Alignment.Start, unbounded = true),
                ) {
                    line.forEach { item ->
                        ScaleSticker(
                            item = item,
                            progress = progress,
                            width = keys.width,
                            height = keys.height,
                            onClick = { onPlay(item) },
                            // On the node a tap presses: `scale_sticker_<KIND>_<storedName>`.
                            button = Modifier.testTag("scale_sticker_${item.kind.name}_${item.storedName}"),
                        )
                    }
                }
            }
        }
    }
}

/** Where two areas meet the nearer sticker takes the tap, so a little too much costs nothing. */
private val HitSlack = 1.dp

/** "Minor as" and its three chips, exactly one of them on: the label over them, or [beside] them where the height is short. */
@Composable
private fun FormChips(form: Mode, onForm: (Mode) -> Unit, labelSize: TextUnit, beside: Boolean, modifier: Modifier) {
    val chips = ScaleChoice.FORMS.map { mode -> Chip(stringResource(formRes(mode)), mode == form) { onForm(mode) } }
    HitAreas(DpSize(ScaleStickersGeometry.MIN_TOUCH, ScaleStickersGeometry.MIN_TOUCH)) {
        if (beside) {
            Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ScaleStickersGeometry.KEY_GAP)) {
                GroupLabel(R.string.scale_row_forms, labelSize)
                ChipGroup(chips, Modifier.weight(1f))
            }
        } else {
            Column(modifier, verticalArrangement = Arrangement.spacedBy(ScaleStickersGeometry.CHIP_LABEL_GAP)) {
                GroupLabel(R.string.scale_row_forms, labelSize)
                ChipGroup(chips)
            }
        }
    }
}

/** A label of the page: plain words, not a button, in one line [ScaleStickersGeometry.LABEL] tall at [size] ([labelSize]). */
@Composable
private fun GroupLabel(@StringRes text: Int, size: TextUnit) {
    Box(Modifier.height(ScaleStickersGeometry.LABEL), contentAlignment = Alignment.CenterStart) {
        Text(
            text = stringResource(text),
            style = labelStyle().copy(fontSize = size),
            color = FluteTheme.colors.mutedText,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun labelStyle(): TextStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 1.1.em)

/**
 * The one size of a page's [labels]: [LabelFont], so it grows with the phone's text, down to the largest at which each stands whole on one
 * line in [room] across and [ScaleStickersGeometry.LABEL] down, never under [LabelFloor] in dp.
 */
@Composable
private fun labelSize(labels: List<Int>, room: Dp): TextUnit {
    val words = labels.map { stringResource(it) }
    val style = labelStyle()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(words, style, density, room) {
        with(density) {
            val width = room.toPx()
            val tall = ScaleStickersGeometry.LABEL.toPx()
            largestLabelSize { px ->
                words.all { label ->
                    measurer.measure(label, style.copy(fontSize = px.toSp()), maxLines = 1, softWrap = false).size.let { it.width <= width && it.height <= tall }
                }
            }
        }
    }
}

/** From [LabelFont] down in steps of [LabelStep] to the first size, in px, at which [fits] says yes, never under [LabelFloor]. */
private fun Density.largestLabelSize(fits: (Float) -> Boolean): TextUnit {
    val floor = LabelFloor.toPx()
    var px = LabelFont.toPx()
    while (px > floor && !fits(px)) px = max(floor, px - LabelStep.toPx())
    return px.toSp()
}

/** A label's size at its most (it grows with the text), the least it shrinks to (in dp: a floor in sp doubles), and the step down. */
private val LabelFont = 13.sp
private val LabelFloor = 9.dp
private val LabelStep = 0.5.dp

/** What a chip says ([text]), whether it is the one chosen ([on]), and what a tap does. */
private class Chip(val text: String, val on: Boolean, val onClick: () -> Unit)

/**
 * The chips side by side, one choice of them, all in one size of word: the largest, up to [ChipFont], at which every word stands whole in
 * its chip (each as wide as its word and a share of what is left), and never smaller than [ChipFloor] in dp. The words are measured, so a
 * line that is wider than the room ("prirodna, harmonijska, melodijska" on a 360 dp phone) shrinks as one and keeps its look.
 */
@Composable
private fun ChipGroup(chips: List<Chip>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val style = chipStyle()
        val base = with(density) { ChipFont.toPx() }
        val natural = chips.map { chip ->
            ceil(measurer.measure(chip.text, style.copy(fontSize = ChipFont), maxLines = 1, softWrap = false).multiParagraph.maxIntrinsicWidth)
        }
        val pad = with(density) { ChipSide.toPx() }
        val gaps = with(density) { ChipGap.toPx() } * (chips.size - 1)
        val room = constraints.maxWidth - gaps - 2 * pad * chips.size
        // A little over the measure, so rounding in the text never costs a word its last pixel; and no taller than the chip holds
        // inside its outline, so a larger text size does not push a word past the top and bottom (a line is 1.2 of its font).
        val tall = (with(density) { (ScaleStickersGeometry.CHIP_HEIGHT - 2 * OutlineWidth).toPx() } / CHIP_LINE) / base
        val share = min(1f, min(room / (natural.sum() * 1.03f), tall))
        val fontPx = max(base * share, with(density) { ChipFloor.toPx() })
        val size = with(density) { fontPx.toSp() }
        val grown = fontPx / base
        Row(
            horizontalArrangement = Arrangement.spacedBy(ChipGap),
            modifier = Modifier.fillMaxWidth().selectableGroup(),
        ) {
            chips.forEachIndexed { index, chip ->
                ChipFace(chip, size, style, Modifier.weight(natural[index] * grown + 2 * pad))
            }
        }
    }
}

/**
 * One chip of the group: chosen, a [ChunkyButton] in the chosen color with the ink word; not, dashed with a muted word, as the notes
 * picker's keys that are off are. A screen reader hears one of three, chosen or not (`Role.RadioButton`). The chip and the room for its
 * shadow are [ScaleStickersGeometry.CHIP_ROW] tall either way, so nothing moves when another is chosen.
 */
@Composable
private fun ChipFace(chip: Chip, size: TextUnit, style: TextStyle, modifier: Modifier) {
    val colors = FluteTheme.colors
    val shape = RoundedCornerShape(ScaleStickersGeometry.CHIP_HEIGHT / 2)
    val word: @Composable () -> Unit = {
        Text(
            text = chip.text,
            style = style.copy(fontSize = size),
            color = if (chip.on) Color.Unspecified else colors.mutedText,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = ChipSide),
        )
    }
    val face = Modifier.fillMaxWidth().height(ScaleStickersGeometry.CHIP_HEIGHT)
    Box(modifier.height(ScaleStickersGeometry.CHIP_ROW)) {
        if (chip.on) {
            ChunkyButton(
                onClick = chip.onClick,
                selected = true,
                shape = shape,
                color = colors.chosen,
                depth = ScaleStickersGeometry.CHIP_DEPTH,
                modifier = face,
            ) { word() }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = face
                    .offLook(shape)
                    .selectable(selected = false, role = Role.RadioButton, onClick = chip.onClick),
            ) { word() }
        }
    }
}

@Composable
private fun chipStyle(): TextStyle =
    MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, lineHeight = CHIP_LINE.em)

/** A chip's line is this many times its font. */
private const val CHIP_LINE = 1.2f

/** The most a chip's word is, and the least in dp (a floor in sp doubles at the largest text); the room between its ends and the gap between chips. */
private val ChipFont = 15.sp
private val ChipFloor = 9.dp
private val ChipSide = 6.dp
private val ChipGap = 4.dp

/**
 * [content] whose taps reach every target in at least [least] (never under [ScaleStickersGeometry.MIN_TOUCH] either way), its drawing and
 * layout unchanged (the final review of 2026-12-03: the chips are drawn 32 dp tall and a sticker on its side can be 34 dp wide). Compose
 * gives a touch that lands on no target to the nearest one whose [ViewConfiguration.minimumTouchTargetSize] around it holds the touch; this
 * sets that size, so a target smaller than it takes taps that far around it and two neighbors' areas meet halfway across the gap between
 * them. Everything else of the phone's [ViewConfiguration] stays as it is.
 */
@Composable
private fun HitAreas(least: DpSize, content: @Composable () -> Unit) {
    val parent = LocalViewConfiguration.current
    val size = DpSize(maxOf(least.width, ScaleStickersGeometry.MIN_TOUCH), maxOf(least.height, ScaleStickersGeometry.MIN_TOUCH))
    val config = remember(parent, size) {
        object : ViewConfiguration by parent {
            override val minimumTouchTargetSize: DpSize get() = size
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides config, content = content)
}
