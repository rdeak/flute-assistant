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
import hr.bertlab.fluteassistant.ui.common.fadedUnless
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** The tab's width: the slot's half alone until stage 6 brings 📂 beside it (the mockup's 160 for both halves). */
internal val TuneTabWidth = 80.dp

/** How tall the tab stands over the card's top edge; its foot reaches [OutlineWidth] further down, over the card's outline. */
internal val TuneTabHeight = 52.dp

/** Round at the top, square at the foot, where it joins the card. */
private val TuneTabShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)

/** The sweet on the tab, and its ▾. */
private val TabSweetSize = 28.dp
private val TabArrowSize = 15.dp

/**
 * The tune's tab (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The first screen (upright)"): a tab
 * standing on the page's top edge at its right, white with the card's own pale outline and no dark ring or shadow, its foot
 * joined to the card, so it reads as part of the tune and not as one of the app's round buttons. It holds the open slot's
 * [sweet] with a ▾, in [TuneTabWidth] by [TuneTabHeight], at least 48 dp each way to the touch; a tap is [onSlots] (the slot
 * drawer). While a tune is [running] it fades and does nothing, as the knob does. A screen reader hears "Book: Cupcake, tap
 * to choose another" (`flute_slot_button`, the book button's words too); the sweet and the ▾ are silent. Stage 6 adds 📂 as its second half.
 *
 * The caller stands it so its foot lies [OutlineWidth] over the card's top edge, drawn after the card: the foot covers the
 * card's outline there and its own, so tab and card are one shape, faded too (the foot is drawn outside the fade).
 */
@Composable
internal fun TuneTab(sweet: Sweet, running: Boolean, onSlots: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val description = stringResource(R.string.flute_slot_button, stringResource(sweet.nameRes))
    val source = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(TuneTabWidth, TuneTabHeight + OutlineWidth)
            // The foot over the card's outline, drawn over the faded layer at full strength: faded, it let the outline run
            // across the tab while the tune runs (stage 3's gate).
            .drawWithContent {
                drawContent()
                val line = OutlineWidth.toPx()
                drawRect(colors.card, topLeft = Offset(line, size.height - line), size = Size(size.width - 2 * line, line))
            }
            .fadedUnless(!running, 0.dp)
            // The app's pressable look, in the card's colours: no ink outline and no shadow, as it is part of the page.
            .chunky(TuneTabShape, colors.card, colors.border, depth = 0.dp)
            .clickable(source, indication = null, enabled = !running, role = Role.Button, onClick = onSlots)
            .semantics { contentDescription = description },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .padding(bottom = OutlineWidth)
                .clearAndSetSemantics { },
        ) {
            // In dp: large text cannot grow them out of the tab.
            Emoji(sweet.emoji, size = TabSweetSize)
            // Its line as tall as its size, in dp too: a line height in sp doubled at twice the text and cut it.
            val arrow = TabArrowSize.asTextSize()
            Text("▾", fontSize = arrow, lineHeight = arrow, fontWeight = FontWeight.Bold, color = colors.mutedText, maxLines = 1)
        }
    }
}
