// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/**
 * What a tab shows on a phone on its side: the thing itself in [card], which fills the room, and
 * what to do in the right [column], the same idea on every tab. The card slot is handed the modifier
 * that sizes it. `column = null` leaves no column. A column's first child sits at the top and its
 * last low on the right, where the main button goes, so a lone child goes low too. Its padding is
 * the mockup's: the 8 below is a big button's shadow, which ends level with the card.
 */
@Composable
fun SidewaysPage(
    modifier: Modifier = Modifier,
    column: (@Composable ColumnScope.() -> Unit)? = null,
    card: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val margin = SidewaysGeometry.MARGIN.dp
        val columnWidth = SidewaysGeometry.columnWidth(maxHeight.value).dp
        Row(
            horizontalArrangement = Arrangement.spacedBy(margin),
            modifier = Modifier
                .fillMaxSize()
                .padding(margin),
        ) {
            card(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            if (column != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = TopAndBottom,
                    modifier = Modifier
                        .width(columnWidth)
                        .fillMaxHeight()
                        .padding(top = 6.dp, bottom = 8.dp),
                    content = column,
                )
            }
        }
    }
}

/** [Arrangement.SpaceBetween], which alone would send a lone child to the top. */
private object TopAndBottom : Arrangement.Vertical {
    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        val arrangement = if (sizes.size == 1) Arrangement.Bottom else Arrangement.SpaceBetween
        with(arrangement) { arrange(totalSize, sizes, outPositions) }
    }
}

/**
 * A column's main button: a stacked [BigActionButton], as wide as the column, [height] tall (104 dp unless the column
 * shares its height out, as the flute's Play and Listen to me do), its word at [wordSize] where buttons share one.
 */
@Composable
fun SidewaysActionButton(
    icon: ImageVector,
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 104.dp,
    wordSize: TextUnit? = null,
) {
    BigActionButton(
        icon = icon,
        text = text,
        color = color,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        stacked = true,
        height = height,
        shape = RoundedCornerShape(34.dp),
        wordSize = wordSize,
    )
}

/**
 * The one line of words beside or over a fingering on a phone on its side, the tuner's sizes, which the notes tab's Hold and
 * scales game keep: [Wide], up to two lines at 40 sp in a box 108 dp tall (the mockup's), and [Narrow], up to three at 28 sp
 * in 124 dp. That is the room the tuner's status line and the advice line under it had together until 2026-11-18, so a
 * fingering beside or under the words stands where it stood, whatever the line says.
 */
class SidewaysWords private constructor(val font: TextUnit, val lines: Int, val height: Dp) {
    companion object {
        val Wide = SidewaysWords(40.sp, 2, 108.dp)
        val Narrow = SidewaysWords(28.sp, 3, 124.dp)

        /** The line for words with [room] across: the wide one from [SidewaysGeometry.WORDS_WIDE_FROM] on. */
        fun of(room: Dp): SidewaysWords = if (room.value >= SidewaysGeometry.WORDS_WIDE_FROM) Wide else Narrow
    }
}

/**
 * A column's quieter button: an emoji over a word on the plain raised color, as wide as the column.
 * Pass [selected] for one option of a group, the chosen color (`FluteColors.chosen`, since 2026-12-01; yellow before) when chosen. A [big] one has the bigger
 * emoji and word the mockup gives the tuner's 92 dp modes. The microphone card's "Not now" has no emoji, and a button
 * without one is its word alone, centered. The word shrinks to fit down to 12 dp, a floor in dp as
 * the Pick buttons' are: one in sp doubles at the largest text, and 12 sp cut "👂 Slušaj" there,
 * and a cut word is worse than a small one.
 */
@Composable
fun SidewaysPlainButton(
    emoji: String?,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    enabled: Boolean = true,
    height: Dp = 84.dp,
    big: Boolean = false,
) {
    ChunkyButton(
        onClick = onClick,
        shape = RoundedCornerShape(30.dp),
        color = if (selected == true) FluteTheme.colors.chosen else FluteTheme.colors.raised,
        depth = 5.dp,
        enabled = enabled,
        selected = selected,
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (emoji != null) Emoji(emoji, size = if (big) 30.dp else 26.dp)
            Text(
                text,
                // Relative, as before Android 14 large text would leave a short button no room for a full line.
                style = MaterialTheme.typography.titleMedium.copy(lineHeight = 1.25.em),
                maxLines = 1,
                autoSize = shrinkTo(WordFloor, if (big) 21.sp else 19.sp),
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}
