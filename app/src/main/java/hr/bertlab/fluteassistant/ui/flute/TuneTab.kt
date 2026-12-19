// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.chunky
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** A tab's width: an instrument tab's, and each half of the tune's tab (the mockup's 160 for both, since stage 6). */
internal val TuneTabWidth = 80.dp

/** How tall the tab stands over the card's top edge; its foot reaches [OutlineWidth] further down, over the card's outline. */
internal val TuneTabHeight = 52.dp

/** Round at the top, square at the foot, where it joins the card. */
private val PageTabShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)

/** The slot's number on the tab ([SlotNumber]'s size: the sweet's, which it replaced), and its ▾; 📂 two dp smaller (the mockup's 28 and 26). */
private val TabNumberSize = 28.dp
private val TabArrowSize = 15.dp
private val TabFolderSize = 26.dp

/** The line between the tune's tab's halves (the mockup's `.div6`): 2 dp wide, 10 dp short of the tab's top and its foot. */
private val TabDividerWidth = 2.dp
private val TabDividerInset = 10.dp

/**
 * A tab on the card's top edge (since stage 5, 2026-12-11, shared by the tune's tab and the instrument tabs, the user: "display
 * instruments as tabs"): [width] ([TuneTabWidth], the tune's tab twice that since stage 6) by [TuneTabHeight] over the edge, round at the top, with the card's own pale outline
 * and no dark ring or shadow, so it reads as part of the page and not as one of the app's round buttons. [joined], it is in
 * the card's fill and its foot covers the card's outline, so tab and card are one shape; not, it is in the screen's
 * background and its foot is the card's outline, so it stands behind the card. [content] stands in its middle, over the
 * foot. Its gesture and its words are the caller's, in [modifier].
 *
 * The caller stands it so its foot lies [OutlineWidth] over the card's top edge, drawn after the card.
 */
@Composable
internal fun PageTab(joined: Boolean, modifier: Modifier = Modifier, width: Dp = TuneTabWidth, content: @Composable () -> Unit) {
    val colors = FluteTheme.colors
    val fill = if (joined) colors.card else colors.page
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width, TuneTabHeight + OutlineWidth)
            // The foot over the card's outline (stage 3's gate found the outline running across the tab's foot).
            .drawWithContent {
                drawContent()
                if (joined) {
                    val line = OutlineWidth.toPx()
                    drawRect(colors.card, topLeft = Offset(line, size.height - line), size = Size(size.width - 2 * line, line))
                }
            }
            // The app's pressable look, in the card's colours: no ink outline and no shadow, as it is part of the page.
            .chunky(PageTabShape, fill, colors.border, depth = 0.dp),
    ) {
        Box(Modifier.padding(bottom = OutlineWidth), contentAlignment = Alignment.Center) { content() }
    }
}

/**
 * The tune's tab (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The first screen (upright)"): a
 * [PageTab] standing on the page's top edge at its right, joined to the card, so it reads as part of the tune. Since stage 6
 * (2026-12-11) it has two halves, each [TuneTabWidth] wide, split by a thin line in the card's border colour: the open
 * [slot]'s number ([SlotNumber]; its sweet until 2026-12-12) with a ▾, a tap on which is [onSlots] (the slot drawer), and 📂,
 * a tap on which is [onLoad] (the Load drawer). Each half takes the tab's whole height to the touch, over its foot too, so each is at least 48 dp each way.
 * While a tune runs it is not there: the run's words stand in its row (since 2026-12-11; it faded in its place from stage
 * 3). A screen reader hears two buttons: "Book 3, tap to choose another" (`flute_slot_button`) and "Bring in a tune"
 * (`flute_load_button`); the number, the ▾ and 📂 are silent.
 */
@Composable
internal fun TuneTab(slot: Int, onSlots: () -> Unit, onLoad: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val slotWords = stringResource(R.string.flute_slot_button, slotName(slot))
    val loadWords = stringResource(R.string.flute_load_button)
    Box(modifier.size(TuneTabWidth * 2, TuneTabHeight + OutlineWidth)) {
        PageTab(joined = true, width = TuneTabWidth * 2, modifier = Modifier.clearAndSetSemantics { }) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.weight(1f),
                ) {
                    // In dp: large text cannot grow them out of the tab.
                    SlotNumber(slot, size = TabNumberSize)
                    // Its line as tall as its size, in dp too: a line height in sp doubled at twice the text and cut it.
                    val arrow = TabArrowSize.asTextSize()
                    Text("▾", fontSize = arrow, lineHeight = arrow, fontWeight = FontWeight.Bold, color = colors.mutedText, maxLines = 1)
                }
                Box(
                    Modifier
                        .padding(vertical = TabDividerInset)
                        .width(TabDividerWidth)
                        .fillMaxHeight()
                        .background(colors.border),
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Emoji(LOAD_EMOJI, size = TabFolderSize)
                }
            }
        }
        // The halves' gestures and words over the whole tab, its foot included, each the half its picture stands in.
        Row(Modifier.matchParentSize()) {
            TabHalf(slotWords, onSlots, Modifier.weight(1f))
            Spacer(Modifier.width(TabDividerWidth))
            TabHalf(loadWords, onLoad, Modifier.weight(1f))
        }
    }
}

/** One half of the tune's tab to the touch and to a screen reader: a button named [words] that does [onClick]. */
@Composable
private fun TabHalf(words: String, onClick: () -> Unit, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .fillMaxHeight()
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = words },
    )
}

/** The Load drawer's sign: the tune's tab's second half (since 2026-12-11), and the drawer's file tile. */
internal const val LOAD_EMOJI = "📂" // open file folder
