// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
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
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.BigActionButton
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.fitOrScroll
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * A page of the scales game's Pick (since 2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick"; one card with every row
 * from 2026-12-03, spec `2026-12-03-notes-scales-game-design.md`), opened from its picture ([ScalePictures]), in the card in place of the
 * staff: [kind]'s stickers and nothing else, a chosen one a [ScaleSticker] that fills as she learns it and an off one dashed, and OK last.
 * The scales' page and the arpeggios' have two labelled rows of the keys', the nine majors and the eight minors, and the scales' page
 * under them the labelled row of chips Minor as (natural, harmonic, melodic: any, at least one); the chromatic scales' page has one line
 * of four under "Start on", the sevenths' a line of three under "Dominant, in" and one under "Diminished, start on" ([ShortPageLines]: the
 * labels are too long for the rows' column and stand over their lines), in the middle of the room over OK. Choices apply as they are
 * tapped ([actions]: the choice keeps the last thing, of any kind, and the last form from being switched off), so OK ([onDone]) only goes
 * back to the four pictures. Its stickers, chips and OK take no touch for a double tap's time after the page comes up
 * ([seesNoTouchForADoubleTap]): a sticker may stand where the tile that opened it stood.
 *
 * On the key pages the labels stand beside their rows ([ScalesPickerGeometry]: the stickers wrap under each other, six to a line on a
 * 411 dp phone and five on a 360 dp one, as tall as the card's height leaves), and the page counts its own height to the dp: it fits the
 * tab's minimum, 602 dp, with nothing scrolling. A sticker is the same size on every page. A chip that is on is a [ChunkyButton] in the
 * chosen colour; one that is off is dashed and plain, as the notes picker's keys are (a [ChunkyButton] always draws its solid outline and
 * shadow).
 */
@Composable
internal fun ScalesPage(
    kind: ScaleKind,
    choice: ScaleChoice,
    progress: ScaleProgress,
    actions: NotesActions,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.seesNoTouchForADoubleTap()) {
        val room = DpSize(maxWidth, maxHeight)
        val keys = ScalesPickerGeometry.keys(kind, room)
        val minHeight = ScalesPickerGeometry.minHeight(kind, room)
        // A short page's labels stand across the card, less its side rooms and the lines' indent.
        val labelRoom = maxWidth - 2 * ScalesPickerGeometry.SIDE_PAD - ScalesPickerGeometry.SHORT_INDENT
        Column(
            modifier = Modifier
                .fitOrScroll(fits = maxHeight >= minHeight, minHeight = minHeight)
                .padding(
                    start = ScalesPickerGeometry.SIDE_PAD,
                    end = ScalesPickerGeometry.SIDE_PAD,
                    top = ScalesPickerGeometry.TOP_PAD,
                    bottom = ScalesPickerGeometry.BOTTOM_PAD,
                ),
            verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.SECTION_GAP),
        ) {
            if (kind.isKeyPage) {
                Column(
                    // The scales' page's chips stand far enough under the stickers that their tap areas never meet.
                    verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.FORMS_GAP),
                    modifier = Modifier.weight(1f),
                ) {
                    // The rows' labels are one size, measured once for the stickers' rows and the chips'.
                    val labelSize = rowLabelSize()
                    ScaleStickerRows(keys, choice, progress, actions, labelSize, kind)
                    if (kind.hasForms) ScaleFormsRow(choice, actions, labelSize)
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    ShortPageLines(kind, keys, choice, progress, actions, labelRoom)
                }
            }
            PickerOk(onDone)
        }
    }
}

/** OK at the foot of Pick's four pictures and of each page, the app's big button with its shadow's room under it. */
@Composable
internal fun PickerOk(onDone: () -> Unit) {
    BigActionButton(
        icon = AppIcons.Done,
        text = stringResource(R.string.choose_notes_done),
        color = ActionGo,
        onClick = onDone,
        modifier = Modifier.padding(bottom = ScalesPickerGeometry.OK_DEPTH),
    )
}

/**
 * The majors' and the minors' stickers of [kind] (a key page's: the keys' scales, or their arpeggios) ([StickerRow]), one under the other
 * [ScalesPickerGeometry.GROUP_GAP] apart: the scales' and the arpeggios' pages', upright and on its side. [labelSize] is the picker's one
 * size for its rows' labels ([rowLabelSize]).
 */
@Composable
internal fun ScaleStickerRows(
    keys: ScalesPickerGeometry.Keys,
    choice: ScaleChoice,
    progress: ScaleProgress,
    actions: NotesActions,
    labelSize: TextUnit,
    kind: ScaleKind = ScaleKind.SCALE,
) {
    val (minors, majors) = ScaleItems.of(kind).partition { it.minor }
    Column(verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.GROUP_GAP)) {
        StickerRow(R.string.scale_row_major, majors, keys, choice, progress, actions, labelSize)
        StickerRow(R.string.scale_row_minor, minors, keys, choice, progress, actions, labelSize)
    }
}

/**
 * A short page's lines ([shortLines], 2026-12-04), each under its label ([OverLabel]) and [ScalesPickerGeometry.SHORT_GROUP_GAP] from the
 * next. Indented [ScalesPickerGeometry.SHORT_INDENT] from the card's side room, as the drawing has them; the labels stand whole in
 * [labelRoom] across. The page's, upright and on its side (`ScalesPickerSideways`).
 */
@Composable
internal fun ShortPageLines(
    kind: ScaleKind,
    keys: ScalesPickerGeometry.Keys,
    choice: ScaleChoice,
    progress: ScaleProgress,
    actions: NotesActions,
    labelRoom: Dp,
) {
    val lines = shortLines(kind)
    val labelSize = overLabelSize(lines.map { it.label }, labelRoom)
    Column(
        verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.SHORT_GROUP_GAP),
        modifier = Modifier.padding(start = ScalesPickerGeometry.SHORT_INDENT),
    ) {
        lines.forEach { line ->
            Column(verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.OVER_LABEL_GAP)) {
                OverLabel(line.label, labelSize)
                HitAreas(DpSize(keys.width + ScalesPickerGeometry.KEY_GAP, keys.height + NoteKeyDepth + ScalesPickerGeometry.SHORT_GROUP_GAP)) {
                    StickerLines(line.items, keys, choice, progress, actions)
                }
            }
        }
    }
}

/**
 * Whether [this] kind's page is a page of keys, the majors' and the minors' lines (the scales' and the arpeggios'), and not a short page of
 * lines under their labels (the chromatic scales' and the sevenths', [shortLines]). Said for every kind, so a new kind has to say which; the
 * page, the page on its side and [ScalesPickerGeometry] ask it.
 */
internal val ScaleKind.isKeyPage: Boolean
    get() = when (this) {
        ScaleKind.SCALE, ScaleKind.ARPEGGIO -> true
        ScaleKind.CHROMATIC, ScaleKind.SEVENTH -> false
    }

/**
 * Whether [this] kind's page has the row of chips Minor as under its stickers ([ScaleFormsRow]): the scales' page alone, a key page,
 * since a minor's form is a scale's (a minor arpeggio is the natural minor's). Said for every kind, as [isKeyPage] is, and the one
 * place it is said: the page, the page on its side and [ScalesPickerGeometry]'s height ask it.
 */
internal val ScaleKind.hasForms: Boolean
    get() = when (this) {
        ScaleKind.SCALE -> true
        ScaleKind.ARPEGGIO, ScaleKind.CHROMATIC, ScaleKind.SEVENTH -> false
    }

/** One line of a short page: its [label] over it and its [items], in the page's order. */
internal class ShortLine(@StringRes val label: Int, val items: List<ScaleItem>)

/**
 * A short page's lines, the one place they are said: what the page draws and what [ScalesPickerGeometry] counts its height by. The
 * chromatic scales' four under "Start on"; the dominant sevenths' three under "Dominant, in" and the diminished one under "Diminished,
 * start on". The key pages have none.
 */
internal fun shortLines(kind: ScaleKind): List<ShortLine> = when (kind) {
    ScaleKind.CHROMATIC -> listOf(ShortLine(R.string.scale_row_start_on, ScaleItems.of(kind)))
    ScaleKind.SEVENTH -> ScaleItems.of(kind).filterIsInstance<SeventhChord>().partition { it.shape == Shape.DOMINANT_SEVENTH }
        .let { (dominant, diminished) ->
            listOf(ShortLine(R.string.scale_row_dominant_in, dominant), ShortLine(R.string.scale_row_diminished_on, diminished))
        }
    ScaleKind.SCALE, ScaleKind.ARPEGGIO -> emptyList()
}

/**
 * A short page's label over its line: plain words in the rows' labels' style, not a button, one line at most
 * [ScalesPickerGeometry.OVER_LABEL] tall, at [size] ([overLabelSize], the one size of the page's labels).
 */
@Composable
private fun OverLabel(@StringRes text: Int, size: TextUnit) {
    Text(
        text = stringResource(text),
        style = rowLabelStyle().copy(fontSize = size),
        color = FluteTheme.colors.mutedText,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.heightIn(max = ScalesPickerGeometry.OVER_LABEL),
    )
}

/**
 * The one size of a short page's labels: [RowLabelFont], as the rows' labels (it grows with the phone's text), down in steps of
 * [RowLabelStep] to the largest at which each of [labels] stands whole on one line in [room] across and in
 * [ScalesPickerGeometry.OVER_LABEL], never under [RowLabelFloor] in dp.
 */
@Composable
private fun overLabelSize(labels: List<Int>, room: Dp): TextUnit {
    val words = labels.map { stringResource(it) }
    val style = rowLabelStyle()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(words, style, density, room) {
        with(density) {
            val width = room.toPx()
            val tall = ScalesPickerGeometry.OVER_LABEL.toPx()
            largestLabelSize { px ->
                words.all { label ->
                    measurer.measure(label, style.copy(fontSize = px.toSp()), maxLines = 1, softWrap = false).size.let { it.width <= width && it.height <= tall }
                }
            }
        }
    }
}

/**
 * The row of chips Minor as ([ChipRow]): the picker's, upright and on its side, its label at the picker's one [labelSize]. A chip
 * is a box to tick; any number may be on, and the last stays on.
 */
@Composable
internal fun ScaleFormsRow(choice: ScaleChoice, actions: NotesActions, labelSize: TextUnit) {
    ChipRow(
        R.string.scale_row_forms,
        ScaleChoice.FORMS.map { mode -> Chip(stringResource(formRes(mode)), mode in choice.forms) { actions.onToggleScaleForm(mode) } },
        labelSize,
    )
}

/**
 * One row's label, [ScalesPickerGeometry.LABEL_WIDTH] wide beside the row it names: one or two lines, a chip row's tall, centred in
 * its room, at [size], the one size of every row's label ([rowLabelSize]).
 */
@Composable
internal fun RowLabel(@StringRes text: Int, size: TextUnit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .width(ScalesPickerGeometry.LABEL_WIDTH)
            .height(ScalesPickerGeometry.CHIP_ROW),
    ) {
        Text(
            text = stringResource(text),
            style = rowLabelStyle().copy(fontSize = size),
            color = FluteTheme.colors.mutedText,
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun rowLabelStyle(): TextStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 1.1.em)

/**
 * The one size of every row's label (since the final review of 2026-12-03): [RowLabelFont], 13 sp, so it grows with the phone's text
 * for a child who reads large text, and the three shrink together, in steps of [RowLabelStep], to the largest size at which each stands
 * whole in its column ([ScalesPickerGeometry.LABEL_WIDTH] wide, a chip row tall, two lines at most, broken only between its words),
 * never under [RowLabelFloor] in dp. One size, so the column reads even ("Dur" and "Mol" once grew to twice the size of "Mol kao").
 * A picker asks once and hands the size to its rows, so the search over the sizes runs once.
 */
@Composable
internal fun rowLabelSize(): TextUnit {
    val words = ROW_LABELS.map { stringResource(it) }
    val style = rowLabelStyle()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(words, style, density) {
        with(density) {
            val width = ScalesPickerGeometry.LABEL_WIDTH.roundToPx()
            val tall = ScalesPickerGeometry.CHIP_ROW.toPx()
            largestLabelSize { px ->
                val sized = style.copy(fontSize = px.toSp())
                words.all { label ->
                    label.split(' ').all { word -> measurer.measure(word, sized, maxLines = 1, softWrap = false).size.width <= width } &&
                        measurer.measure(label, sized, maxLines = 2, constraints = Constraints(maxWidth = width))
                            .let { !it.multiParagraph.didExceedMaxLines && it.size.height <= tall }
                }
            }
        }
    }
}

/**
 * The search both kinds of label share, the rows' ([rowLabelSize]) and the short pages' ([overLabelSize]): from [RowLabelFont] down in
 * steps of [RowLabelStep] to the first size, in px, at which [fits] says yes, never under [RowLabelFloor].
 */
private fun Density.largestLabelSize(fits: (Float) -> Boolean): TextUnit {
    val floor = RowLabelFloor.toPx()
    var px = RowLabelFont.toPx()
    while (px > floor && !fits(px)) px = max(floor, px - RowLabelStep.toPx())
    return px.toSp()
}

/** The three rows' labels, in the picker's order. */
private val ROW_LABELS = listOf(R.string.scale_row_major, R.string.scale_row_minor, R.string.scale_row_forms)

/** The row labels' size at its most (it grows with the text), the least it shrinks to (in dp: a floor in sp doubles), and the step down. */
private val RowLabelFont = 13.sp
private val RowLabelFloor = 9.dp
private val RowLabelStep = 0.5.dp

/**
 * [content] whose taps reach every target in at least [least] (never under [ScalesPickerGeometry.MIN_TOUCH] either way), its drawing and
 * layout unchanged (the final review of 2026-12-03: the chips are drawn 32 dp tall and the stickers down to 34, or 29 wide at 595 dp on its
 * side). Compose gives a touch that lands on no target to the nearest one whose [ViewConfiguration.minimumTouchTargetSize] around it holds
 * the touch; this sets that size, so a target smaller than it takes taps that far around it and two neighbours' areas meet halfway across
 * the gap between them. Where two things reach unequally far (a chip under a sticker) the gap keeps their areas apart
 * ([ScalesPickerGeometry.FORMS_GAP]): where they met, a tap just over the chip went to the nearer sticker. Everything else of the phone's
 * [ViewConfiguration] stays as it is.
 */
@Composable
private fun HitAreas(least: DpSize, content: @Composable () -> Unit) {
    val parent = LocalViewConfiguration.current
    val size = DpSize(maxOf(least.width, ScalesPickerGeometry.MIN_TOUCH), maxOf(least.height, ScalesPickerGeometry.MIN_TOUCH))
    val config = remember(parent, size) {
        object : ViewConfiguration by parent {
            override val minimumTouchTargetSize: DpSize get() = size
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides config, content = content)
}

/**
 * [label] (at [labelSize]) beside the stickers of [items], in lines of [grid]'s columns under each other: a thing that is chosen is a
 * [ScaleSticker] (its colour filled as far as it is learned, [progress]), one that is not is dashed. A tap switches the thing; each
 * takes a tap as far as halfway to its neighbours, and in 48 x 48 dp at least ([HitAreas]).
 */
@Composable
internal fun StickerRow(
    @StringRes label: Int,
    items: List<ScaleItem>,
    grid: ScalesPickerGeometry.Keys,
    choice: ScaleChoice,
    progress: ScaleProgress,
    actions: NotesActions,
    labelSize: TextUnit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.LABEL_GAP),
    ) {
        RowLabel(label, labelSize)
        HitAreas(
            DpSize(
                grid.width + ScalesPickerGeometry.KEY_GAP,
                grid.height + NoteKeyDepth + ScalesPickerGeometry.LINE_GAP,
            ),
        ) {
            StickerLines(items, grid, choice, progress, actions)
        }
    }
}

/** The stickers of [items] in lines of [grid]'s columns, [StickerRow]'s. */
@Composable
private fun StickerLines(items: List<ScaleItem>, grid: ScalesPickerGeometry.Keys, choice: ScaleChoice, progress: ScaleProgress, actions: NotesActions) {
    Column(verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.LINE_GAP)) {
        items.chunked(grid.columns).forEach { line ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.KEY_GAP),
                modifier = Modifier.height(grid.height + NoteKeyDepth),
            ) {
                line.forEach { item ->
                    // Each sticker's tag is its thing's, on the node that switches it: `scale_sticker_<KIND>_<storedName>`.
                    val tag = Modifier.testTag("scale_sticker_${item.kind.name}_${item.storedName}")
                    if (item in choice.items) {
                        ScaleSticker(
                            item = item,
                            progress = progress,
                            width = grid.width,
                            height = grid.height,
                            onClick = { actions.onToggleScaleItem(item) },
                            button = tag,
                        )
                    } else {
                        OffSticker(item, grid.width, grid.height, tag) { actions.onToggleScaleItem(item) }
                    }
                }
            }
        }
    }
}

/**
 * A thing that is not chosen: dashed and plain, its label muted, as the notes picker's keys that are off are; a tap chooses it. A screen
 * reader hears its spoken name ([scaleSpokenName]: an arpeggio's says so, since 2026-12-04, as a chosen one's does) and that it is off.
 */
@Composable
private fun OffSticker(item: ScaleItem, width: Dp, height: Dp, modifier: Modifier, onClick: () -> Unit) {
    val title = scaleSpokenName(item)
    val label = scaleItemLabel(LocalResources.current, item)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width = width, height = height)
            .offKey(keyShape(height), onClick = onClick),
    ) {
        StickerLabel(label, FluteTheme.colors.mutedText, (height * LABEL_SHARE).asTextSize(), Modifier.semantics { contentDescription = title })
    }
}

/** What a chip says ([text]), whether it is [on], and what a tap does: a box to tick (the group of which exactly one was on, How far, went on 2026-12-04). */
internal class Chip(val text: String, val on: Boolean, val onClick: () -> Unit)

/**
 * [label] (at [labelSize]) beside its [chips]: the row is a chip and its shadow tall. A chip takes a tap in 48 x 48 dp at least,
 * and [ScalesPickerGeometry.CHIP_ROW_GAP] taller than its row ([HitAreas]).
 */
@Composable
internal fun ChipRow(@StringRes label: Int, chips: List<Chip>, labelSize: TextUnit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.LABEL_GAP),
        modifier = Modifier.height(ScalesPickerGeometry.CHIP_ROW),
    ) {
        RowLabel(label, labelSize)
        HitAreas(DpSize(ScalesPickerGeometry.MIN_TOUCH, ScalesPickerGeometry.CHIP_ROW + ScalesPickerGeometry.CHIP_ROW_GAP)) {
            ChipGroup(chips, Modifier.weight(1f))
        }
    }
}

/**
 * The chips of one row, side by side, all in one size of word: the largest, up to [ChipFont], at which every word stands whole
 * in its chip (each as wide as its word and a share of what is left), and never smaller than [ChipFloor] in dp. The words are
 * measured, so a Croatian row that is wider than the room ("prirodna, harmonijska, melodijska" beside its label on a 360 dp
 * phone) shrinks as one and keeps its look; a word cut short is worse than a small one.
 */
@Composable
internal fun ChipGroup(chips: List<Chip>, modifier: Modifier = Modifier) {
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
        val tall = (with(density) { (ScalesPickerGeometry.CHIP_HEIGHT - 2 * OutlineWidth).toPx() } / CHIP_LINE) / base
        val share = min(1f, min(room / (natural.sum() * 1.03f), tall))
        val fontPx = max(base * share, with(density) { ChipFloor.toPx() })
        val size = with(density) { fontPx.toSp() }
        val grown = fontPx / base
        Row(
            horizontalArrangement = Arrangement.spacedBy(ChipGap),
            modifier = Modifier.fillMaxWidth(),
        ) {
            chips.forEachIndexed { index, chip ->
                ChipFace(chip, size, style, Modifier.weight(natural[index] * grown + 2 * pad))
            }
        }
    }
}

/**
 * One chip: on, a [ChunkyButton] in the chosen colour with the ink word, a box to tick (`Role.Checkbox`, `checked`); off, dashed
 * with a muted word, plain as the notes picker's keys that are off, with the same role. The chip and the room for its shadow are
 * [ScalesPickerGeometry.CHIP_HEIGHT] and [ScalesPickerGeometry.CHIP_DEPTH] tall, on or off, so nothing moves when one is switched.
 */
@Composable
private fun ChipFace(chip: Chip, size: TextUnit, style: TextStyle, modifier: Modifier) {
    val colors = FluteTheme.colors
    val shape = RoundedCornerShape(ScalesPickerGeometry.CHIP_HEIGHT / 2)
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
    val face = Modifier.fillMaxWidth().height(ScalesPickerGeometry.CHIP_HEIGHT)
    Box(modifier.height(ScalesPickerGeometry.CHIP_ROW)) {
        if (chip.on) {
            ChunkyButton(
                onClick = chip.onClick,
                checked = true,
                shape = shape,
                color = colors.chosen,
                depth = ScalesPickerGeometry.CHIP_DEPTH,
                modifier = face,
            ) { word() }
        } else {
            Box(contentAlignment = Alignment.Center, modifier = face.offKey(shape, onClick = chip.onClick)) { word() }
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
 * The things whose beads the Pick button shows ([items]: the chosen ones in Pick's order, [ScaleChoice.inOrder]: scales, arpeggios,
 * chromatic scales, sevenths, the first [MAX_KEY_BEADS]) and whether more were chosen than fit ([more]: one plain bead, no figure).
 */
internal data class BeadItems(val items: List<ScaleItem>, val more: Boolean)

internal fun beadItems(choice: ScaleChoice): BeadItems {
    val chosen = choice.inOrder
    return BeadItems(chosen.take(MAX_KEY_BEADS), more = chosen.size > MAX_KEY_BEADS)
}

/** The most things a Pick button shows a bead for. */
internal const val MAX_KEY_BEADS = 5

/**
 * The beads of the Pick button for [choice]: [beads], one for each of [BeadItems.items] (a bead is its thing's note's letter's colour,
 * solid once the thing is learned ([progress]) and its pale tint before, with the thing's whole label on it ([scaleItemLabel]: a major's
 * capital, a minor's small, its sign too, B♭, f♯; Es, fis, so a colour-blind child reads the key where the colours look alike, since the
 * final review of 2026-12-03: a first letter alone made E and E♭, A and A♭, f and f♯ one bead, and B♭ read "B"; [BeadRow] fits it; a
 * chromatic scale's and a seventh's the note on their sticker, since 2026-12-04, alike whatever the kind), and [more], whether one plain
 * "…" bead follows. [count] is how many there are all told, which sizes them. The upright button ([ScalePickButton]) and the sideways one
 * (`SidewaysScalePick`) both draw them.
 */
internal class ScaleBeads(val beads: List<Bead>, val more: Boolean) {
    val count: Int get() = beads.size + if (more) 1 else 0
}

@Composable
internal fun scaleBeads(choice: ScaleChoice, progress: ScaleProgress): ScaleBeads {
    val (items, more) = beadItems(choice)
    val resources = LocalResources.current
    return ScaleBeads(items.map { item -> scaleItemBead(resources, item, progress) }, more)
}

/**
 * A thing's bead, the Pick button's and Pick's tiles' (`ScalePictures.kt`): its note's letter's colour, solid once the thing is learned
 * ([progress]) and its pale tint before, with its label ([scaleItemLabel]).
 */
internal fun scaleItemBead(resources: Resources, item: ScaleItem, progress: ScaleProgress): Bead =
    Bead(noteColor(item.note), scaleItemLabel(resources, item), progress.isLearned(item))

/**
 * The scales game's Pick: "🎒 Pick" over a bead for each chosen thing, in Pick's order, up to [MAX_KEY_BEADS] (more than that
 * adds one plain "…" bead and no figure: the tab shows no number; [scaleBeads]). The beads are [uprightBeadSize] big, counting the plain
 * one. A screen reader hears "Choose scales", and no letter.
 */
@Composable
internal fun ScalePickButton(choice: ScaleChoice, progress: ScaleProgress, onChoose: () -> Unit) {
    val beads = scaleBeads(choice, progress)
    PickShell(R.string.choose_scales, onChoose) {
        BeadRow(beads.beads, beads.more, size = uprightBeadSize(beads.count), gap = 2.dp)
    }
}
