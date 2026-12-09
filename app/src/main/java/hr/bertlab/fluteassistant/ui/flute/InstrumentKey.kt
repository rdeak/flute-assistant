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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.hopOnBeat
import hr.bertlab.fluteassistant.ui.common.rememberBeatFlash
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.Sun

/** A picture key's size upright (since 2026-12-08): 56 by 70 dp; on its side the two share the column's width. */
internal const val INSTRUMENT_KEY_WIDTH = 56f
internal const val INSTRUMENT_KEY_HEIGHT = 70f

/** The gap between the two keys on a phone on its side. */
internal const val INSTRUMENT_KEYS_GAP = 8f

private const val KEY_RADIUS = 18f
private const val RING_WIDTH = 5f
private const val ASLEEP_ALPHA = 0.45f

/**
 * One part's key in Play of a tune with a piano (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`, "Seeing it in
 * Play"; the drawing's `.fr`): the part's [picture] on a white key in both themes. While its part [sounds] a yellow ring
 * stands round it and the picture hops on each of the beat's [pulse]s; a tap ([onClick]) puts it to sleep, and asleep
 * ([awake] false) it is a grey key, the picture at 0.45 and a 💤 at its top right. To a screen reader a switch called
 * [name], on while awake.
 */
@Composable
fun InstrumentKey(
    @DrawableRes picture: Int,
    name: String,
    awake: Boolean,
    sounds: Boolean,
    pulse: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluteTheme.colors
    val flash = rememberBeatFlash(pulse, sounds)
    val shape = RoundedCornerShape(KEY_RADIUS.dp)
    Box(
        modifier = modifier.drawBehind {
            if (sounds) {
                val out = RING_WIDTH.dp.toPx() / 2 + 2.dp.toPx()
                drawRoundRect(
                    color = Sun,
                    topLeft = Offset(-out, -out),
                    size = Size(size.width + 2 * out, size.height + 2 * out),
                    cornerRadius = CornerRadius((KEY_RADIUS + 4f).dp.toPx()),
                    style = Stroke(RING_WIDTH.dp.toPx()),
                )
            }
        },
    ) {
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
                modifier = Modifier
                    .size(50.dp, 31.dp)
                    .hopOnBeat(flash),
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
