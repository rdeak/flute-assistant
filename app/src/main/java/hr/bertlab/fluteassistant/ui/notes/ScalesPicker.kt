// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.BigActionButton
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.dashedBorder
import hr.bertlab.fluteassistant.ui.common.fitOrScroll
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * The scales game's Pick (2026-12-03, spec `2026-12-03-notes-scales-game-design.md`, "Pick"; the user's pick A of the true-size
 * drawings, "keys, then three choices"), in the card in place of the staff: two labelled rows of key stickers, the nine majors
 * and the eight minors, a chosen key a [ScaleSticker] that fills as she learns it and an off one dashed; a rule; three labelled
 * rows of chips, Play (a scale, an arpeggio or both), Minor as (natural, harmonic, melodic: any, at least one) and How far (one
 * octave, a twelfth or two octaves: exactly one, in words); and OK last. Choices apply as they are tapped ([actions]: the
 * view model keeps the last key and the last of each row from being switched off), so OK ([onDone]) only brings the game back.
 *
 * The labels stand beside their rows ([ScalesPickerGeometry]: the stickers wrap under each other, six to a line on a 411 dp phone
 * and five on a 360 dp one, as tall as the card's height leaves), and the picker counts its own height to the dp: it fits the
 * tab's minimum, 602 dp, with nothing scrolling. A chip that is on is a [ChunkyButton] in the chosen colour; one that is off is
 * dashed and plain, as the notes picker's keys are (a [ChunkyButton] always draws its solid outline and shadow).
 */
@Composable
internal fun ScalesPicker(
    choice: ScaleChoice,
    progress: ScaleProgress,
    actions: NotesActions,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val room = DpSize(maxWidth, maxHeight)
        val keys = ScalesPickerGeometry.keys(room)
        val minHeight = ScalesPickerGeometry.minHeight(room)
        Column(
            modifier = Modifier
                .fitOrScroll(fits = maxHeight >= minHeight, minHeight = minHeight)
                .padding(
                    start = ScalesPickerGeometry.SIDE_PAD,
                    end = ScalesPickerGeometry.SIDE_PAD,
                    top = ScalesPickerGeometry.TOP_PAD,
                    bottom = ScalesPickerGeometry.BOTTOM_PAD,
                ),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            ScaleStickerRows(keys, choice, progress, actions)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(ScalesPickerGeometry.RULE_HEIGHT)
                    .background(FluteTheme.colors.border),
            )
            ScaleChipRows(choice, actions)
            BigActionButton(
                icon = AppIcons.Done,
                text = stringResource(R.string.choose_notes_done),
                color = ActionGo,
                onClick = onDone,
                modifier = Modifier.padding(bottom = ScalesPickerGeometry.OK_DEPTH),
            )
        }
    }
}

/** The majors' and the minors' stickers ([StickerRow]), one under the other [ScalesPickerGeometry.GROUP_GAP] apart: the picker's, upright and on its side. */
@Composable
internal fun ScaleStickerRows(keys: ScalesPickerGeometry.Keys, choice: ScaleChoice, progress: ScaleProgress, actions: NotesActions) {
    val labelSize = rowLabelSize()
    Column(verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.GROUP_GAP)) {
        StickerRow(R.string.scale_row_major, ScaleKey.MAJORS, keys, choice, progress, actions, labelSize)
        StickerRow(R.string.scale_row_minor, ScaleKey.MINORS, keys, choice, progress, actions, labelSize)
    }
}

/** The three rows of chips, Play, Minor as and How far ([ChipRow]), [ScalesPickerGeometry.CHIP_ROW_GAP] apart: the picker's, upright and on its side. */
@Composable
internal fun ScaleChipRows(choice: ScaleChoice, actions: NotesActions) {
    val labelSize = rowLabelSize()
    Column(verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.CHIP_ROW_GAP)) {
        ChipRow(
            R.string.scale_row_play,
            ScaleChoice.PLAYS.map { shape ->
                Chip(stringResource(playRes(shape)), shape in choice.play, radio = false) { actions.onToggleScalePlay(shape) }
            },
            labelSize,
        )
        ChipRow(
            R.string.scale_row_forms,
            ScaleChoice.FORMS.map { mode ->
                Chip(stringResource(formRes(mode)), mode in choice.forms, radio = false) { actions.onToggleScaleForm(mode) }
            },
            labelSize,
        )
        ChipRow(
            R.string.scale_row_span,
            Span.entries.map { span ->
                Chip(stringResource(spanRes(span)), span == choice.span, radio = true) { actions.onChooseScaleSpan(span) }
            },
            labelSize,
        )
    }
}

@StringRes
private fun playRes(shape: Shape): Int = if (shape == Shape.ARPEGGIO) R.string.scale_play_arpeggio else R.string.scale_play_scale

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
            .height(ScalesPickerGeometry.CHIP_HEIGHT + ScalesPickerGeometry.CHIP_DEPTH),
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
 * for a child who reads large text, and the five shrink together, in steps of [RowLabelStep], to the largest size at which each stands
 * whole in its column ([ScalesPickerGeometry.LABEL_WIDTH] wide, a chip row tall, two lines at most, broken only between its words),
 * never under [RowLabelFloor] in dp. One size, so the column reads even ("Dur" and "Mol" once grew to twice the size of "Mol kao"):
 * the longest, "Koliko daleko", holds the Croatian labels near 13 dp at twice the text, and English's short words grow.
 */
@Composable
private fun rowLabelSize(): TextUnit {
    val words = ROW_LABELS.map { stringResource(it) }
    val style = rowLabelStyle()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(words, style, density) {
        with(density) {
            val width = ScalesPickerGeometry.LABEL_WIDTH.roundToPx()
            val tall = (ScalesPickerGeometry.CHIP_HEIGHT + ScalesPickerGeometry.CHIP_DEPTH).toPx()
            fun fits(px: Float): Boolean {
                val sized = style.copy(fontSize = px.toSp())
                return words.all { label ->
                    label.split(' ').all { word -> measurer.measure(word, sized, maxLines = 1, softWrap = false).size.width <= width } &&
                        measurer.measure(label, sized, maxLines = 2, constraints = Constraints(maxWidth = width))
                            .let { !it.multiParagraph.didExceedMaxLines && it.size.height <= tall }
                }
            }
            val floor = RowLabelFloor.toPx()
            var px = RowLabelFont.toPx()
            while (px > floor && !fits(px)) px = max(floor, px - RowLabelStep.toPx())
            px.toSp()
        }
    }
}

/** The five rows' labels, in the picker's order. */
private val ROW_LABELS = listOf(R.string.scale_row_major, R.string.scale_row_minor, R.string.scale_row_play, R.string.scale_row_forms, R.string.scale_row_span)

/** The row labels' size at its most (it grows with the text), the least it shrinks to (in dp: a floor in sp doubles), and the step down. */
private val RowLabelFont = 13.sp
private val RowLabelFloor = 9.dp
private val RowLabelStep = 0.5.dp

/**
 * [content] whose taps reach every target in at least [least] (never under [MIN_TOUCH] either way), its drawing and layout unchanged
 * (the final review of 2026-12-03: the chips are drawn 32 dp tall and the stickers down to 34, or 29 wide at 595 dp on its side). Compose
 * gives a touch that lands on no target to the nearest one whose [ViewConfiguration.minimumTouchTargetSize] around it holds the touch;
 * this sets that size, so a target smaller than it takes taps that far around it and two neighbours' areas meet halfway across the gap
 * between them. Everything else of the phone's [ViewConfiguration] stays as it is.
 */
@Composable
private fun HitAreas(least: DpSize, content: @Composable () -> Unit) {
    val parent = LocalViewConfiguration.current
    val size = DpSize(maxOf(least.width, MIN_TOUCH), maxOf(least.height, MIN_TOUCH))
    val config = remember(parent, size) {
        object : ViewConfiguration by parent {
            override val minimumTouchTargetSize: DpSize get() = size
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides config, content = content)
}

/** The least a tap target is, either way: the platform's own. */
private val MIN_TOUCH = 48.dp

/**
 * [label] (at [labelSize]) beside the stickers of [keys], in lines of [grid]'s columns under each other: a key that is chosen is a
 * [ScaleSticker] (its colour filled as far as it is learned, [progress]), one that is not is dashed. A tap switches the key; each
 * takes a tap as far as halfway to its neighbours, and in 48 x 48 dp at least ([HitAreas]).
 */
@Composable
internal fun StickerRow(
    @StringRes label: Int,
    keys: List<ScaleKey>,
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
            StickerLines(keys, grid, choice, progress, actions)
        }
    }
}

/** The stickers of [keys] in lines of [grid]'s columns, [StickerRow]'s. */
@Composable
private fun StickerLines(keys: List<ScaleKey>, grid: ScalesPickerGeometry.Keys, choice: ScaleChoice, progress: ScaleProgress, actions: NotesActions) {
    Column(verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.LINE_GAP)) {
        keys.chunked(grid.columns).forEach { line ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.KEY_GAP),
                modifier = Modifier.height(grid.height + NoteKeyDepth),
            ) {
                line.forEach { key ->
                    if (key in choice.keys) {
                        ScaleSticker(
                            key = key,
                            progress = progress,
                            width = grid.width,
                            height = grid.height,
                            onClick = { actions.onToggleScaleKey(key) },
                        )
                    } else {
                        OffSticker(key, grid.width, grid.height) { actions.onToggleScaleKey(key) }
                    }
                }
            }
        }
    }
}

/** A key that is not chosen: dashed and plain, its label muted, as the notes picker's keys that are off are; a tap chooses it. */
@Composable
private fun OffSticker(key: ScaleKey, width: Dp, height: Dp, onClick: () -> Unit) {
    val colors = FluteTheme.colors
    val shape = keyShape(height)
    val title = scaleTitle(key)
    val label = stringArrayResource(R.array.scale_keys)[key.ordinal]
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = width, height = height)
            .dashedBorder(OutlineWidth / 2, colors.border, shape)
            .clip(shape)
            .toggleable(value = false, role = Role.Checkbox) { onClick() },
    ) {
        StickerLabel(label, colors.mutedText, (height * LABEL_SHARE).asTextSize(), Modifier.semantics { contentDescription = title })
    }
}

/** What a chip says ([text]), whether it is [on], whether it is one of a group of which exactly one is on ([radio]), and what a tap does. */
internal class Chip(val text: String, val on: Boolean, val radio: Boolean, val onClick: () -> Unit)

/**
 * [label] (at [labelSize]) beside its [chips]: the row is a chip and its shadow tall. A chip takes a tap in 48 x 48 dp at least,
 * as far as halfway to the row above and below ([HitAreas]).
 */
@Composable
internal fun ChipRow(@StringRes label: Int, chips: List<Chip>, labelSize: TextUnit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.LABEL_GAP),
        modifier = Modifier.height(ScalesPickerGeometry.CHIP_HEIGHT + ScalesPickerGeometry.CHIP_DEPTH),
    ) {
        RowLabel(label, labelSize)
        HitAreas(DpSize(MIN_TOUCH, ScalesPickerGeometry.CHIP_HEIGHT + ScalesPickerGeometry.CHIP_DEPTH + ScalesPickerGeometry.CHIP_ROW_GAP)) {
            ChipGroup(chips, Modifier.weight(1f))
        }
    }
}

/**
 * The chips of one row, side by side, all in one size of word: the largest, up to [ChipFont], at which every word stands whole
 * in its chip (each as wide as its word and a share of what is left), and never smaller than [ChipFloor] in dp. The words are
 * measured, so a Croatian row that is wider than the room ("prirodna, harmonijska, melodijska" beside its label on a 360 dp
 * phone) shrinks as one and keeps its look; a word cut short is worse than a small one. A group of which one is on is a
 * `selectableGroup`.
 */
@Composable
internal fun ChipGroup(chips: List<Chip>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val style = ChipStyle()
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
            modifier = Modifier.fillMaxWidth().then(if (chips.any { it.radio }) Modifier.selectableGroup() else Modifier),
        ) {
            chips.forEachIndexed { index, chip ->
                ChipFace(chip, size, style, Modifier.weight(natural[index] * grown + 2 * pad))
            }
        }
    }
}

/**
 * One chip: on, a [ChunkyButton] in the chosen colour with the ink word, a box to tick (`Role.Checkbox`, `checked`) or one of a
 * group (`Role.RadioButton`, `selected`); off, dashed with a muted word, plain as the notes picker's keys that are off, with the
 * same role. The chip and the room for its shadow are [ScalesPickerGeometry.CHIP_HEIGHT] and [ScalesPickerGeometry.CHIP_DEPTH] tall,
 * on or off, so nothing moves when one is switched.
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
    Box(modifier.height(ScalesPickerGeometry.CHIP_HEIGHT + ScalesPickerGeometry.CHIP_DEPTH)) {
        if (chip.on) {
            // One of a group is `selected` (a radio button), one to tick is `checked` (a checkbox): the button's role follows.
            ChunkyButton(
                onClick = chip.onClick,
                selected = true.takeIf { chip.radio },
                checked = true.takeIf { !chip.radio },
                shape = shape,
                color = colors.chosen,
                depth = ScalesPickerGeometry.CHIP_DEPTH,
                modifier = face,
            ) { word() }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = face
                    .dashedBorder(OutlineWidth / 2, colors.border, shape)
                    .clip(shape)
                    .then(
                        if (chip.radio) {
                            Modifier.selectable(selected = false, role = Role.RadioButton, onClick = chip.onClick)
                        } else {
                            Modifier.toggleable(value = false, role = Role.Checkbox) { chip.onClick() }
                        },
                    ),
            ) { word() }
        }
    }
}

@Composable
private fun ChipStyle(): TextStyle =
    MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, lineHeight = CHIP_LINE.em)

/** A chip's line is this many times its font. */
private const val CHIP_LINE = 1.2f

/** The most a chip's word is, and the least in dp (a floor in sp doubles at the largest text); the room between its ends and the gap between chips. */
private val ChipFont = 15.sp
private val ChipFloor = 9.dp
private val ChipSide = 6.dp
private val ChipGap = 4.dp

/**
 * The keys whose beads the Pick button shows ([keys]: the chosen ones in the picker's order, majors then minors, the first
 * [MAX_KEY_BEADS]) and whether more were chosen than fit ([more]: one plain bead, no figure).
 */
internal data class BeadKeys(val keys: List<ScaleKey>, val more: Boolean)

internal fun beadKeys(choice: ScaleChoice): BeadKeys {
    val chosen = ScaleKey.entries.filter { it in choice.keys }
    return BeadKeys(chosen.take(MAX_KEY_BEADS), more = chosen.size > MAX_KEY_BEADS)
}

/** The most keys a Pick button shows a bead for. */
internal const val MAX_KEY_BEADS = 5

/**
 * The beads of the Pick button for [choice]: [beads], one for each of [BeadKeys.keys] (a bead is its key's letter's colour, solid once the
 * key is learned ([progress]) and its pale tint before, with the key's label on it from `scale_keys` ([beadLabels]: a major's capital, a
 * minor's small, its sign too, so a colour-blind child reads the key where the colours look alike; [BeadRow] fits it), and [more], whether
 * one plain "…" bead follows. [count]
 * is how many there are all told, which sizes them. The upright button ([ScalePickButton]) and the sideways one (`SidewaysScalePick`) both draw them.
 */
internal class ScaleBeads(val beads: List<Bead>, val more: Boolean) {
    val count: Int get() = beads.size + if (more) 1 else 0
}

@Composable
internal fun scaleBeads(choice: ScaleChoice, progress: ScaleProgress): ScaleBeads {
    val (keys, more) = beadKeys(choice)
    val labels = beadLabels(keys, stringArrayResource(R.array.scale_keys).toList())
    return ScaleBeads(keys.mapIndexed { i, key -> Bead(noteColor(key.tonic), labels[i], progress.isLearned(key)) }, more)
}

/**
 * What the beads of [keys] say, from the language's `scale_keys` [labels]: each key's whole label, its sign too (B♭, f♯; Es, fis),
 * since the final review of 2026-12-03 (a first letter alone made E and E♭, A and A♭, f and f♯ one bead, and B♭ read "B").
 */
internal fun beadLabels(keys: List<ScaleKey>, labels: List<String>): List<String> = keys.map { labels[it.ordinal] }

/**
 * The scales game's Pick: "🎒 Pick" over a bead for each chosen key, in the picker's order, up to [MAX_KEY_BEADS] (more than that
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
