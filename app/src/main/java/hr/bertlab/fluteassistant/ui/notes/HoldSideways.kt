// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.ui.common.FingeringDiagram
import hr.bertlab.fluteassistant.ui.common.FingeringGeometry
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysPage
import hr.bertlab.fluteassistant.ui.common.SidewaysWords
import hr.bertlab.fluteassistant.ui.common.Stage
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.quietKeys
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/**
 * Hold on a phone on its side (spec "A phone on its side"; mockup `balloon-sideways.html`): no left panel, the tuner's
 * pattern. The card takes the page from the rail to the [column], padded [CardSide] at its sides and not above or below
 * (the mockup's card: the shared 16 dp would make the balloon a tenth smaller than the user was shown). In it the balloon
 * stands on the left in a box its full size wide, at [HoldGeometry.sidewaysScale] of the card's inside, and on the right
 * the line of words over the fingering chart, [LineToChart] apart and centered as one block; the chart is at most
 * [ChartMost] wide and, by the scale's rule, never under the tuner's least, 205. The line has the tuner's sideways sizes
 * ([SidewaysWords]): two lines at 40 sp where the room is wide, three at 28 where it is narrow.
 */
@Composable
internal fun HoldSideways(hold: HoldUiState, column: @Composable ColumnScope.() -> Unit, modifier: Modifier = Modifier) {
    val round = hold.round
    SidewaysPage(modifier, column = column) { page ->
        Stage(modifier = page.testTag("hold_card"), padding = 0.dp) {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = CardSide + OutlineWidth, vertical = OutlineWidth),
            ) {
                val scale = HoldGeometry.sidewaysScale(maxWidth.value, maxHeight.value)
                val box = (2 * HoldGeometry.RX_FULL * scale + BoxRoom).dp
                val room = maxWidth - box - Gap
                val chart = min(ChartMost, room)
                val words = SidewaysWords.of(room)
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                    HoldStage(
                        round = round,
                        scale = scale,
                        modifier = Modifier
                            .width(box)
                            .fillMaxHeight()
                            .testTag("hold_stage"),
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(LineToChart, Alignment.CenterVertically),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        HoldLineText(
                            hold = hold,
                            modifier = Modifier.width(chart),
                            maxFont = words.font,
                            maxLines = words.lines,
                            height = words.height,
                            style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 1.2.em),
                        )
                        FingeringDiagram(
                            midi = round.midi,
                            color = if (holdFingeringLit(round)) noteColor(round.midi) else quietKeys(FluteTheme.colors),
                            modifier = Modifier.width(chart),
                        )
                    }
                }
            }
        }
    }
}

/** The card's padding at its sides (the mockup's), inside its outline. */
private val CardSide = 10.dp

/** The balloon's box over its full width: room for the outline's stroke and a hair either side. */
private const val BoxRoom = 16f

/** Between the balloon's box and the words and chart. */
private val Gap = 16.dp

/** Between the line and the chart; the scales game keeps it between its line and its scale's name. */
internal val LineToChart = 18.dp

/** The chart at most: its own full width, the tuner's sideways chart. */
private val ChartMost = FingeringGeometry.WIDTH.dp
