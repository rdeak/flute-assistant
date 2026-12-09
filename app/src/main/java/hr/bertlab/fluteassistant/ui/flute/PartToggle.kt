// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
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
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.chunky
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** The toggle's outline, for the tests. */
internal const val PART_TOGGLE_TAG = "flute_part_toggle"

/** The writing stage's card, upright and on its side, for the tests. */
internal const val FLUTE_STAGE_TAG = "flute_stage"

/** A picture's cell, inside the outline. */
private const val CELL_WIDTH = 62f
private const val CELL_HEIGHT = 34f

/** What a picture's cell takes of height to the finger, over and under its outline. */
private const val CELL_TOUCH = 48f

private const val TOGGLE_RADIUS = 24f
private const val TOGGLE_DEPTH = 4f

/** The pictures, as wide as in Play's picture keys. */
private const val PICTURE_WIDTH = 50f
private const val PICTURE_HEIGHT = 31f

/**
 * The 🪈 | 🎹 toggle over the writing staff (since stage 2 of the piano, spec `2026-12-08-flute-piano-design.md`, "Writing
 * it (stage 2)"; the user: "on enter put it as togle same as was on very first design so user can see there is piano section
 * also"): the flute's picture and the piano's side by side in one outline with a shadow, the [chosen] one's cell in the
 * chosen colour and the other raised, as every pressable thing: white and sky by day, as drawn, navy and light at night,
 * where the chosen colour is near white. A tap on the other calls [onPart]; on the chosen one it does nothing. Each cell takes
 * [CELL_TOUCH] of height to the finger. A screen reader hears two buttons, "Write the flute" and "Write the piano", the chosen
 * one selected. Its place, 10 dp over the staff's box and 6 dp in from its right, is the caller's (`StaffGeometry.TOGGLE_TOP`).
 */
@Composable
internal fun PartToggle(chosen: Part, onPart: (Part) -> Unit, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    Box(modifier) {
        Row(
            Modifier
                .testTag(PART_TOGGLE_TAG)
                .chunky(RoundedCornerShape(TOGGLE_RADIUS.dp), colors.raised, colors.outline, TOGGLE_DEPTH.dp)
                .padding(OutlineWidth),
        ) {
            for (part in Part.entries) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(CELL_WIDTH.dp, CELL_HEIGHT.dp)
                        .background(if (part == chosen) colors.chosen else colors.raised),
                ) {
                    Image(
                        painter = painterResource(part.picture),
                        contentDescription = null,
                        modifier = Modifier.size(PICTURE_WIDTH.dp, PICTURE_HEIGHT.dp),
                    )
                }
            }
        }
        // The fingers' cells: half the toggle each, taller than its outline.
        Row(Modifier.align(Alignment.Center).requiredHeight(CELL_TOUCH.dp)) {
            for (part in Part.entries) {
                val name = stringResource(part.spoken)
                Box(
                    Modifier
                        .width((CELL_WIDTH + OutlineWidth.value).dp)
                        .fillMaxHeight()
                        .selectable(part == chosen, interactionSource = null, indication = null, role = Role.Button) { if (part != chosen) onPart(part) }
                        .semantics { contentDescription = name },
                )
            }
        }
    }
}

@get:DrawableRes
private val Part.picture: Int
    get() = when (this) {
        Part.FLUTE -> R.drawable.ic_part_flute
        Part.PIANO -> R.drawable.ic_part_piano
    }

private val Part.spoken: Int
    get() = when (this) {
        Part.FLUTE -> R.string.flute_write_flute
        Part.PIANO -> R.string.flute_write_piano
    }
