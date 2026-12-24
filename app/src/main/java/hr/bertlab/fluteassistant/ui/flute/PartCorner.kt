// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.OFF_CONTENT_ALPHA
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.tourTarget
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** The flute's corner picture or key on the first screen, for the tests. */
internal const val FLUTE_CORNER_TAG = "flute_corner_flute"

/** The piano's corner picture or key on the first screen, for the tests. */
internal const val PIANO_CORNER_TAG = "flute_corner_piano"

/** The 💤 on an asleep part's corner, for the tests. */
internal const val CORNER_SLEEP_TAG = "flute_corner_sleep"

/** The nap key's drawn size: 48 dp to the touch, as Compose stretches a smaller target's (spec, "Play (upright)"). */
internal const val CORNER_KEY = 40f

/** The picture inside the nap key, and its corners (the drawing's `nap_key`). */
private val KeyPicture = 28.dp
private val KeyShape = RoundedCornerShape(12.dp)

/** The 💤 over an asleep part's top right, standing [SleepOut] past its right edge and [SleepUp] over its top. */
private val SleepSize = 16.dp
private val SleepOut = 4.dp
private val SleepUp = 8.dp

/**
 * A part's corner on the first screen's page, with a piano (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`,
 * "The page" and "Play (upright)"; plan, calls 4 and 10): 🪈 over the flute's clef, 🎹 at the left end of the band
 * between the halves, taking no column: it stands in room the page already has.
 *
 * At rest ([onNap] null) a flat [PageGeometry.CORNER_PICTURE] picture, silent to a screen reader, and always awake: the first
 * screen never shows a part asleep (since 2026-12-12, the user: "first view can't show disabled state"; a nap of Play's
 * showed there with its 💤 from stage 3). While the tune runs it is the part's nap key (since stage 3 upright, and on its
 * side since stage 5, in place of Play's picture keys over Stop): a white key [CORNER_KEY] dp drawn, the picture in it, a
 * tap [onNap] putting the part to sleep or waking it; to a screen reader a switch called "Flute" or "Piano", on while
 * [awake]. It stands still: no ring, no hop (the user, 2026-12-09). Asleep the key is gray ([FluteTheme]'s track), the
 * picture as faint as an off key's ([OFF_CONTENT_ALPHA]) with a 💤 at its top right.
 */
@Composable
internal fun PartCorner(part: Part, modifier: Modifier = Modifier, awake: Boolean = true, onNap: ((Part) -> Unit)? = null) {
    // Only the awake key is white at night too; at rest the picture is on the card, and an asleep key is dark.
    val picture = painterResource(if (onNap != null && awake) part.picture else part.pictureOnPage)
    val tag = if (part == Part.FLUTE) FLUTE_CORNER_TAG else PIANO_CORNER_TAG
    if (onNap == null) {
        Box(contentAlignment = Alignment.Center, modifier = modifier.size(PageGeometry.CORNER_PICTURE.dp).testTag(tag)) {
            Image(
                painter = picture,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().clearAndSetSemantics { },
            )
        }
        return
    }
    val alpha = if (awake) 1f else OFF_CONTENT_ALPHA
    val name = stringResource(if (part == Part.FLUTE) R.string.flute_part_flute else R.string.flute_part_piano)
    Box(modifier.size(CORNER_KEY.dp).tourTarget(if (part == Part.FLUTE) TourTarget.NAP_FLUTE else TourTarget.NAP_PIANO).testTag(tag)) {
        ChunkyButton(
            onClick = { onNap(part) },
            shape = KeyShape,
            color = if (awake) Color.White else FluteTheme.colors.track,
            checked = awake,
            role = Role.Switch,
            modifier = Modifier
                .matchParentSize()
                .semantics { contentDescription = name },
        ) {
            Image(
                painter = picture,
                contentDescription = null,
                alpha = alpha,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(KeyPicture),
            )
        }
        if (!awake) Sleep(Modifier.align(Alignment.TopEnd))
    }
}

/** The 💤 of an asleep part, over its nap key's top right; silent, as the switch says it is off. */
@Composable
private fun Sleep(modifier: Modifier) {
    Emoji(
        SLEEP_EMOJI,
        size = SleepSize,
        modifier = modifier
            .offset(x = SleepOut, y = -SleepUp)
            .testTag(CORNER_SLEEP_TAG)
            .clearAndSetSemantics { },
    )
}
