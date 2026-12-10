// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part

/** The flute's corner picture on the first screen, for the tests. */
internal const val FLUTE_CORNER_TAG = "flute_corner_flute"

/** The piano's corner picture on the first screen, for the tests. */
internal const val PIANO_CORNER_TAG = "flute_corner_piano"

/**
 * A part's small flat picture at its top left on the first screen's page, with a piano (since 2026-12-10, spec
 * `2026-12-10-flute-tab-redesign-design.md`, "The page"; plan, call 4): 🪈 over the flute's clef, 🎹 at the left end of the
 * line's band between the halves. [PageGeometry.CORNER_PICTURE] square, the picture fitted in it, taking no column: it
 * stands in room the page already has. Not pressable and silent to a screen reader in stage 1; in Play it becomes the
 * part's nap key (stage 3).
 */
@Composable
internal fun PartCorner(part: Part, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(PageGeometry.CORNER_PICTURE.dp)
            .testTag(if (part == Part.FLUTE) FLUTE_CORNER_TAG else PIANO_CORNER_TAG)
            .clearAndSetSemantics { },
    ) {
        Image(
            painter = painterResource(if (part == Part.FLUTE) R.drawable.ic_part_flute else R.drawable.ic_part_piano),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
