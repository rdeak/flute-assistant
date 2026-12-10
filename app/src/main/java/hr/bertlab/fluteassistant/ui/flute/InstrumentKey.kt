// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** A picture key's size upright (since 2026-12-08): 56 by 70 dp; on its side the two share the column's width. */
internal const val INSTRUMENT_KEY_WIDTH = 56f
internal const val INSTRUMENT_KEY_HEIGHT = 70f

/** The gap between the two keys on a phone on its side. */
internal const val INSTRUMENT_KEYS_GAP = 8f

private const val KEY_RADIUS = 18f
/** How strong an asleep part's picture is drawn, on its key and on its corner. */
internal const val ASLEEP_ALPHA = 0.45f

/**
 * One part's key in Play of a tune with a piano (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`, "Seeing it in
 * Play"; the drawing's `.fr`): the part's [picture] on a white key in both themes, standing still (the user, 2026-12-09,
 * after Play on the phone: "maybe animation of instruments is distracting"; stage 1 ringed the sounding part's and hopped it
 * on the beat). A tap ([onClick]) puts it to sleep, and asleep ([awake] false) it is a grey key, the picture at 0.45 and a
 * 💤 at its top right: it changes only then. To a screen reader a switch called [name], on while awake.
 */
@Composable
fun InstrumentKey(
    @DrawableRes picture: Int,
    name: String,
    awake: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluteTheme.colors
    val shape = RoundedCornerShape(KEY_RADIUS.dp)
    Box(modifier = modifier) {
        ChunkyButton(
            onClick = onClick,
            shape = shape,
            color = if (awake) Color.White else colors.track,
            checked = awake,
            role = Role.Switch,
            modifier = Modifier
                .matchParentSize()
                .semantics { contentDescription = name },
        ) {
            Image(
                painter = painterResource(picture),
                contentDescription = null,
                alpha = if (awake) 1f else ASLEEP_ALPHA,
                modifier = Modifier.size(50.dp, 31.dp),
            )
        }
        if (!awake) {
            Emoji(
                SLEEP_EMOJI,
                size = 24.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-12).dp)
                    .clearAndSetSemantics { },
            )
        }
    }
}
