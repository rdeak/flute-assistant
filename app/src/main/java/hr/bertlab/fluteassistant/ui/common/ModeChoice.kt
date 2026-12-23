// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/**
 * Chunky pills on top of a tab, side by side and as wide as each other, one per entry: an
 * emoji and a word, the chosen one in the chosen color (`FluteColors.chosen`, since 2026-12-01; yellow before). The
 * tuner's two modes are its one user: the notes tab's games shared it from 2026-11-07 until 2026-12-03, when its grid of
 * tiles took their place (`ui/notes/GameGrid.kt`). A screen reader hears the group as
 * [groupLabel] and each pill as a selectable choice.
 *
 * [emojiOf] gives an entry's picture and [labelResOf] its word as a string resource (`@StringRes` does not apply to a
 * function, and lint says so).
 */
@Composable
fun <T> ModeChoice(
    entries: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    groupLabel: String,
    emojiOf: (T) -> String,
    labelResOf: (T) -> Int,
    modifier: Modifier = Modifier,
    targetOf: (T) -> TourTarget? = { null },
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 5.dp)
            .selectableGroup()
            .semantics { contentDescription = groupLabel },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // The word shrinks rather than be cut short at large text ("👂 Slušaj" lost its end at twice the text on a
        // 360 dp phone): a cut word is worse than a small one. The floor is in dp, as one in sp doubles at the largest text.
        // The picture is a size in dp too (since 2026-12-04; 26 sp before): at twice the text it doubled and took the
        // word's room, and "🎯 Ugodi" ran into its pill's edge on a 360 dp phone.
        val wordStyle = MaterialTheme.typography.titleLarge
        entries.forEach { entry ->
            val isSelected = entry == selected
            ChunkyButton(
                onClick = { onSelect(entry) },
                selected = isSelected,
                color = if (isSelected) FluteTheme.colors.chosen else FluteTheme.colors.raised,
                depth = 5.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .tourTarget(targetOf(entry)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    // Room at the pill's round ends: the word shrinks to what is left, and without it the picture and the
                    // word stood on the outline at twice the text (since 2026-12-04; at the normal size nothing moves).
                    modifier = Modifier.padding(horizontal = PillSideRoom),
                ) {
                    Emoji(emojiOf(entry), size = 26.dp)
                    Text(
                        text = stringResource(labelResOf(entry)),
                        style = wordStyle,
                        maxLines = 1,
                        autoSize = shrinkTo(WordFloor, wordStyle.fontSize),
                    )
                }
            }
        }
    }
}

/** Between a pill's outline and its picture and word, each side. */
private val PillSideRoom = 12.dp

/**
 * [ModeChoice] on a phone on its side: the same choices stacked in the page's column, each a [SidewaysPlainButton]
 * [height] tall with [gap] between them, the chosen one in the chosen color. The tuner gives its own sizes (tall
 * and [big], and lower on a short phone).
 */
@Composable
fun <T> SidewaysModeChoice(
    entries: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    groupLabel: String,
    emojiOf: (T) -> String,
    labelResOf: (T) -> Int,
    height: Dp,
    gap: Dp,
    big: Boolean,
    modifier: Modifier = Modifier,
    targetOf: (T) -> TourTarget? = { null },
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(gap),
        modifier = modifier
            .selectableGroup()
            .semantics { contentDescription = groupLabel },
    ) {
        entries.forEach { entry ->
            SidewaysPlainButton(
                emoji = emojiOf(entry),
                text = stringResource(labelResOf(entry)),
                onClick = { onSelect(entry) },
                modifier = Modifier.tourTarget(targetOf(entry)),
                selected = entry == selected,
                height = height,
                big = big,
            )
        }
    }
}
