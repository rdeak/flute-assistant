// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.chunky
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** The tab's width: the slot's half alone until stage 6 brings 📂 beside it (the mockup's 160 for both halves). */
internal val TuneTabWidth = 80.dp

/** How tall the tab stands over the card's top edge; its foot reaches [OutlineWidth] further down, over the card's outline. */
internal val TuneTabHeight = 52.dp

/** Round at the top, square at the foot, where it joins the card. */
private val PageTabShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)

/** The sweet on the tab, and its ▾. */
private val TabSweetSize = 28.dp
private val TabArrowSize = 15.dp

/**
 * A tab on the card's top edge (since stage 5, 2026-12-11, shared by the tune's tab and the instrument tabs, the user: "display
 * instruments as tabs"): [TuneTabWidth] by [TuneTabHeight] over the edge, round at the top, with the card's own pale outline
 * and no dark ring or shadow, so it reads as part of the page and not as one of the app's round buttons. [joined], it is in
 * the card's fill and its foot covers the card's outline, so tab and card are one shape; not, it is in the screen's
 * background and its foot is the card's outline, so it stands behind the card. [content] stands in its middle, over the
 * foot. Its gesture and its words are the caller's, in [modifier].
 *
 * The caller stands it so its foot lies [OutlineWidth] over the card's top edge, drawn after the card.
 */
@Composable
internal fun PageTab(joined: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = FluteTheme.colors
    val fill = if (joined) colors.card else colors.page
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(TuneTabWidth, TuneTabHeight + OutlineWidth)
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
 * [PageTab] standing on the page's top edge at its right, joined to the card, so it reads as part of the tune. It holds the
 * open slot's [sweet] with a ▾, at least 48 dp each way to the touch; a tap is [onSlots] (the slot drawer). While a tune runs
 * it is not there: the run's words stand in its row (since 2026-12-11; it faded in its place from stage 3). A screen reader
 * hears "Book: Cupcake, tap to choose another" (`flute_slot_button`, the book button's words too until it went, 2026-12-11); the sweet and the ▾ are
 * silent. Stage 6 adds 📂 as its second half.
 */
@Composable
internal fun TuneTab(sweet: Sweet, onSlots: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val description = stringResource(R.string.flute_slot_button, stringResource(sweet.nameRes))
    val source = remember { MutableInteractionSource() }
    PageTab(
        joined = true,
        modifier = modifier
            .clickable(source, indication = null, role = Role.Button, onClick = onSlots)
            .semantics { contentDescription = description },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.clearAndSetSemantics { },
        ) {
            // In dp: large text cannot grow them out of the tab.
            Emoji(sweet.emoji, size = TabSweetSize)
            // Its line as tall as its size, in dp too: a line height in sp doubled at twice the text and cut it.
            val arrow = TabArrowSize.asTextSize()
            Text("▾", fontSize = arrow, lineHeight = arrow, fontWeight = FontWeight.Bold, color = colors.mutedText, maxLines = 1)
        }
    }
}
