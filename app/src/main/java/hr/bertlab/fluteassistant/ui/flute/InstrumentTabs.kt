// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** The instrument tabs' row, for the tests. */
internal const val INSTRUMENT_TABS_TAG = "flute_instrument_tabs"

/** The writing stage's card, upright and on its side, for the tests. */
internal const val FLUTE_STAGE_TAG = "flute_stage"

/** Between the two tabs. */
private val TabsApart = 4.dp

/** The pictures, as wide as in Play's picture keys. */
private val PictureWidth = 50.dp
private val PictureHeight = 31.dp

/**
 * 🪈 and 🎹 as two tabs on the writing card's top edge (since stage 5 of the redesign, 2026-12-11; the user: "I was thinking you
 * are goin to use same approach in writing and display instruments as tabs"; the 🪈 | 🎹 toggle before): each a [PageTab], the
 * tune's tab's shape, [TabsApart] between them, the [chosen] one joined to the card and the other behind its outline, as a
 * folder's tabs. A tap on the other calls [onPart]; on the chosen one it does nothing. Two pictures, no word; to a screen
 * reader two buttons, "Write the flute" and "Write the piano", the chosen one selected, as the toggle was. The caller stands
 * them on the card, [StageCorner][hr.bertlab.fluteassistant.ui.common.StageCorner] in from its start; there are none while
 * the tune runs, when there is no writing screen.
 */
@Composable
internal fun InstrumentTabs(chosen: Part, onPart: (Part) -> Unit, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(TabsApart),
        verticalAlignment = Alignment.Bottom,
        modifier = modifier.testTag(INSTRUMENT_TABS_TAG),
    ) {
        for (part in Part.entries) {
            val name = stringResource(part.spoken)
            PageTab(
                joined = part == chosen,
                modifier = Modifier
                    .selectable(part == chosen, interactionSource = null, indication = null, role = Role.Button) {
                        if (part != chosen) onPart(part)
                    }
                    .semantics { contentDescription = name },
            ) {
                Image(painter = painterResource(part.pictureOnPage), contentDescription = null, modifier = Modifier.size(PictureWidth, PictureHeight))
            }
        }
    }
}

/**
 * A part's picture on the page or the card, its instrument tab's and its corner's at rest: the flute's in light lines at night
 * (since 2026-12-24, `FluteColors.flute`), where its ink outline could not be seen.
 */
@get:Composable
@get:DrawableRes
internal val Part.pictureOnPage: Int
    get() = if (this == Part.FLUTE) FluteTheme.colors.flute else picture

/** A part's picture on white, by day and at night: its nap key's while it is awake ([PartCorner]). */
@get:DrawableRes
internal val Part.picture: Int
    get() = when (this) {
        Part.FLUTE -> R.drawable.ic_part_flute
        Part.PIANO -> R.drawable.ic_part_piano
    }

private val Part.spoken: Int
    get() = when (this) {
        Part.FLUTE -> R.string.flute_write_flute
        Part.PIANO -> R.string.flute_write_piano
    }
