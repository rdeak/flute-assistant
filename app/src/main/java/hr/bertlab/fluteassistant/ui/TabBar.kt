// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.FLUTE_PICTURE_ASPECT
import hr.bertlab.fluteassistant.ui.common.FlutePicture
import hr.bertlab.fluteassistant.ui.common.HopDistance
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.drawnIn
import hr.bertlab.fluteassistant.ui.common.hopOnBeat
import hr.bertlab.fluteassistant.ui.common.rememberBeatFlash
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.common.tourTarget
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import kotlin.math.roundToInt

/**
 * The bottom bar: one [TabItem] per tab. It draws its own background under the system navigation
 * bar. While the metronome's drum beats ([drumBeating]) the metronome tab's 🥁 hops on every
 * [beatPulse], on every tab, the same hop as the ring's animal.
 *
 * Since 2026-11-17 it holds five tabs, 73 dp each on a 412 dp phone and 62 on a 360 dp one, and its sizes are in dp
 * as the rail's are ([BarLook], [TabLook]). With a floor in sp "Metronome" was cut on a 360 dp phone at normal text
 * and on any phone at a little larger text (`TabBarTest`).
 */
@Composable
internal fun TabBar(selected: AppTab, onSelect: (AppTab) -> Unit, drumBeating: Boolean, beatPulse: Long) {
    val colors = FluteTheme.colors
    val drumFlash = rememberBeatFlash(beatPulse, drumBeating)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.card)
            .drawBehind { drawRect(colors.border, size = Size(size.width, OutlineWidth.toPx())) }
            .navigationBarsPadding()
            .selectableGroup()
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp)
            .height(66.dp),
    ) {
        AppTab.entries.forEach { tab ->
            TabItem(
                tab = tab,
                selected = tab == selected,
                onSelect = onSelect,
                drumBeating = drumBeating,
                drumFlash = drumFlash,
                look = BarLook,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

/**
 * How a tab looks on the bar or the rail, every size in dp: the [emoji] at the most (a short cell draws it smaller,
 * [TabItem]); the [word] at normal text, the least it shrinks to ([wordFloor]) and the most it grows with the text
 * size, as a share of its size at normal text ([wordGrowth]); the room either side of the word; the [pill] the emoji
 * stands in, in the chosen color (`FluteColors.chosen`, yellow until 2026-12-01) and outlined on the open tab, fully rounded ([pillShape]) at any size a short cell draws it; how
 * far the metronome's drum [hop]s on a beat.
 * In dp and not sp, so that large text does not grow the emoji out of its cell, and as a floor in sp doubles at the
 * largest text and cut "Metronome".
 */
@Immutable
internal data class TabLook(
    val emoji: Dp,
    val word: Dp,
    val wordFloor: Dp,
    val wordGrowth: Float,
    val wordPadding: Dp,
    val pill: DpSize,
    val hop: Dp,
) {
    val pillShape: Shape = RoundedCornerShape(percent = 50)
}

/**
 * The bottom bar's tabs, in its 66 dp (the rail's two are `SideRail`'s): a 26 dp emoji in a 60 x 40 dp pill, the word
 * 14 dp under it. Since 2026-11-25 the open tab's fill (the chosen color since 2026-12-01) and outline stand around its emoji only (the user's pick B from
 * true-size renders, "go with b"): until then they were the whole cell, the word stood low in it where the 22 dp
 * corners curve in, and "Metronom" ran into them on a 412 dp phone (the user: "metronom in croatian looks different when
 * selected than all other tabs"). A first fix that day gave the word 10 dp either side and a floor of 8, which cleared
 * the corners but drew Metronom smaller than the other words ("I don't like how metronom look now"); with no outline
 * round a word, the word has 2 dp either side, from its neighbors, and its floor is 9 again: on a 412 dp phone the
 * five Croatian words are one size (`TabBarTest`), English "Metronome" a tenth smaller, and a 360 dp phone shrinks both
 * long words.
 */
internal val BarLook = TabLook(emoji = 26.dp, word = 14.dp, wordFloor = 9.dp, wordGrowth = 1.3f, wordPadding = 2.dp, pill = DpSize(60.dp, 40.dp), hop = HopDistance)

/** A tab's word's line height: relative, as one in sp grows past the cell at large text. */
private val TabWordLineHeight = 1.25.em

/**
 * What [TabItem] measures the line every tab's word stands on with, at the word's full size: one text for every tab, so
 * the five cells measure one line, and in the words' own font, which has these letters, so no other font's taller line
 * comes into it.
 */
private const val TAB_WORD_LINE = "Hg"

/** Between a tab's pill and its word. */
private val TabPillGap = 3.dp

/** What a tab's emoji keeps clear of its pill's edges, above and below, where the pill is short for it. */
private val TabPillMargin = 1.dp

/**
 * The drawn flute's width on its tab, as a share of the other tabs' emoji size (since 2026-12-24): 46 dp of the bar's 60 dp pill, as
 * drawn for the user. It is wide and low where an emoji is square.
 */
private const val FLUTE_TO_EMOJI = 1.77f

/** The test tag of [tab]'s pill, which the tests measure the emoji and the word against. */
internal fun tabPillTag(tab: AppTab): String = "tabPill:${tab.name}"

/**
 * One tab, on the bottom bar or the rail: an emoji in a pill over a word, the open tab's pill the chosen color with an ink outline
 * (since 2026-11-25; the whole cell was the pill before, `BarLook`). Every tab lays its pill out, open or not, so
 * opening one moves nothing; the whole cell is the button, and its press shows on the pill, from the pill's center
 * ([showPressesOnPill]). While the drum beats the metronome's 🥁 hops on [drumFlash], over its still pill and not cut
 * by it, and a screen reader hears that tab as "Playing". The bar and the rail each pass their own [look], in dp, which
 * this turns into the word's sizes: there is no default, as a floor in sp cut "Metronome".
 *
 * The tab measures its own cell (since 2026-11-17; the rail used to work the cell's height out by hand from its
 * paddings and guess the lines' heights). The word is measured first and keeps its size. Under the pill stands the line
 * a word takes at its full size, measured ([TAB_WORD_LINE]) and the same in every cell, and each word stands on that
 * line's baseline, so a word drawn smaller where its cell is narrow stands on its neighbors' line and its picture where
 * theirs are (since 2026-11-28: each cell centered its own picture and word, and "Metronome", drawn smaller, stood higher
 * and its drum lower; `assertTabsStandAlike`). The pill, at [TabLook.pill], takes what that line and the gap leave, and
 * is laid out smaller, down to [TAB_EMOJI_FLOOR] of its size, where that is less than it needs: a cut word is worse
 * than a small picture. It is laid out at the size it is drawn, so its outline
 * stays [OutlineWidth] (a layer that scaled it thinned the outline on a short window), and no wider than its cell. The
 * emoji, at [TabLook.emoji], is drawn to fit its pill ([drawnToFit]): smaller with it, and smaller still on a phone
 * whose emoji stand taller than the pill (the JVM's do; a pill that sized its emoji squeezed and cut it). So the word
 * stands clear of the pill at any height, text size and number of tabs, with no number to search again. The flute's picture is
 * the drawn concert flute and no emoji (since 2026-12-24, [FlutePicture]), fitted the same way.
 */
@Composable
internal fun TabItem(
    tab: AppTab,
    selected: Boolean,
    onSelect: (AppTab) -> Unit,
    drumBeating: Boolean,
    drumFlash: () -> Float,
    look: TabLook,
    modifier: Modifier = Modifier,
) {
    val colors = FluteTheme.colors
    val drumPlaying = stringResource(R.string.tab_metronome_playing)
    val shape = look.pillShape
    val wordSize = (look.word * minOf(LocalDensity.current.fontScale, look.wordGrowth)).asTextSize()
    val wordStyle = MaterialTheme.typography.labelMedium.copy(lineHeight = TabWordLineHeight)
    val lines = rememberTextMeasurer()
    val presses = remember { MutableInteractionSource() }
    val pillPresses = remember { MutableInteractionSource() }
    val pillCenter = remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(presses, pillPresses) { showPressesOnPill(presses, pillPresses) { pillCenter.value } }
    Layout(
        content = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .testTag(tabPillTag(tab))
                    .onSizeChanged { pillCenter.value = Offset(it.width / 2f, it.height / 2f) },
            ) {
                // The fill, the outline and the press under the emoji, which is not clipped: the drum's hop lifts it
                // over the pill's top, and a clip cut its sticks off.
                Box(
                    Modifier
                        .matchParentSize()
                        .clip(shape)
                        .background(if (selected) colors.chosen else Color.Transparent)
                        .border(OutlineWidth, if (selected) colors.outline else Color.Transparent, shape)
                        .indication(pillPresses, LocalIndication.current),
                )
                if (tab == AppTab.FLUTE) {
                    val width = look.emoji * FLUTE_TO_EMOJI
                    FlutePicture(
                        Modifier.drawnToFit(TabPillMargin).size(width, width / FLUTE_PICTURE_ASPECT),
                        // The open tab's pill is light at night too, so the flute on it is the day's.
                        drawing = if (selected) R.drawable.ic_part_flute else colors.flute,
                    )
                } else {
                    Emoji(
                        tab.emoji,
                        size = look.emoji,
                        modifier = Modifier
                            .drawnToFit(TabPillMargin)
                            // A black emoji off the pill, white at night (on the pill, light then too, it keeps its black).
                            .then(if (tab.drawnBlack && !selected && colors.blackEmoji.isSpecified) Modifier.drawnIn(colors.blackEmoji) else Modifier)
                            .then(if (tab == AppTab.METRONOME) Modifier.hopOnBeat(drumFlash, look.hop) else Modifier),
                    )
                }
            }
            Text(
                text = stringResource(tab.labelRes),
                style = wordStyle,
                color = colors.text,
                maxLines = 1,
                autoSize = shrinkTo(look.wordFloor, wordSize),
                modifier = Modifier.padding(horizontal = look.wordPadding),
            )
        },
        modifier = modifier
            .tourTarget(TourTarget.OTHER_TABS.takeUnless { selected })
            .selectable(selected = selected, interactionSource = presses, indication = null, role = Role.Tab, onClick = { onSelect(tab) })
            .semantics {
                if (tab == AppTab.METRONOME && drumBeating) stateDescription = drumPlaying
            },
    ) { (pillBox, wordBox), constraints ->
        val fullWidth = look.pill.width.roundToPx()
        val fullHeight = look.pill.height.roundToPx()
        val gap = TabPillGap.roundToPx()
        // What the cell has: all of it (no outline round the cell since 2026-11-25), where the cell has a height of its own.
        val inside = if (constraints.hasBoundedHeight) constraints.maxHeight else Constraints.Infinity
        val wordRoom = if (inside == Constraints.Infinity) inside else (inside - (fullHeight * TAB_EMOJI_FLOOR).roundToInt() - gap).coerceAtLeast(0)
        val word = wordBox.measure(Constraints(maxWidth = constraints.maxWidth, maxHeight = wordRoom))
        // The line every tab's word stands on, measured at the word's full size and not at the size this word was drawn
        // at: a word that gave way to its cell is shorter, and the cell laid out round it stood its picture lower and its
        // word higher than its neighbors' (2026-11-28).
        val line = lines.measure(TAB_WORD_LINE, wordStyle.copy(fontSize = wordSize), softWrap = false, maxLines = 1, density = this, layoutDirection = layoutDirection)
        val slot = minOf(line.size.height, wordRoom)
        val scale = if (inside == Constraints.Infinity) 1f else ((inside - slot - gap).toFloat() / fullHeight).coerceIn(TAB_EMOJI_FLOOR, 1f)
        val cellWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Constraints.Infinity
        val pill = pillBox.measure(Constraints.fixed(minOf((fullWidth * scale).roundToInt(), cellWidth), (fullHeight * scale).roundToInt()))
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else maxOf(pill.width, word.width, constraints.minWidth)
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else maxOf(pill.height + gap + maxOf(slot, word.height), constraints.minHeight)
        layout(width, height) {
            val top = (height - pill.height - gap - slot) / 2
            pill.place((width - pill.width) / 2, top)
            val slotTop = top + pill.height + gap
            // The line's baseline stands as far above the slot's foot as it does at full size; never over the pill.
            val baseline = slotTop + slot - (line.size.height - line.firstBaseline.roundToInt())
            val wordBaseline = word[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: word.height
            word.place((width - word.width) / 2, maxOf(slotTop, baseline - wordBaseline))
        }
    }
}

/**
 * Draws this at its own size, or smaller, about its center, where the room it is given (less [margin] above and below)
 * is shorter than it: a tab's emoji in its pill. It is never squeezed, which cut an emoji whose line stood taller than
 * its pill (the review of 2026-11-25).
 */
private fun Modifier.drawnToFit(margin: Dp): Modifier = layout { measurable, constraints ->
    val emoji = measurable.measure(Constraints())
    val room = if (constraints.hasBoundedHeight) (constraints.maxHeight - margin.roundToPx() * 2).coerceAtLeast(1) else emoji.height
    val scale = if (emoji.height == 0) 1f else minOf(1f, room.toFloat() / emoji.height)
    layout(emoji.width, emoji.height) {
        emoji.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
        }
    }
}

/**
 * Shows the presses on a tab's cell ([cell]) on its pill ([pill]), each from the pill's [center]: a press's place is the
 * cell's, which started the pill's ripple off to one side, or under the pill for a press on the word (the review of
 * 2026-11-25). Focus and hover pass as they are; a release or a cancel lets go of the press the pill shows.
 */
internal suspend fun showPressesOnPill(cell: InteractionSource, pill: MutableInteractionSource, center: () -> Offset) {
    val shown = mutableMapOf<PressInteraction.Press, PressInteraction.Press>()
    cell.interactions.collect { interaction ->
        when (interaction) {
            is PressInteraction.Press -> PressInteraction.Press(center()).also {
                shown[interaction] = it
                pill.emit(it)
            }
            is PressInteraction.Release -> shown.remove(interaction.press)?.let { pill.emit(PressInteraction.Release(it)) }
            is PressInteraction.Cancel -> shown.remove(interaction.press)?.let { pill.emit(PressInteraction.Cancel(it)) }
            else -> pill.emit(interaction)
        }
    }
}

/** The least a tab's pill and emoji are drawn at, as a share of their size: 12 dp of the short rail's 20, on a very short window. */
private const val TAB_EMOJI_FLOOR = 0.6f
