// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.SidewaysActionButton
import hr.bertlab.fluteassistant.ui.common.SidewaysPage
import hr.bertlab.fluteassistant.ui.common.TabGap
import hr.bertlab.fluteassistant.ui.metronome.MetronomeStageSideways
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.metronome.TempoWheelState
import hr.bertlab.fluteassistant.ui.theme.ActionGo

/*
 * The flute's speed panel on a phone on its side (spec `2026-11-05-landscape-design.md`, "Flute"). The first screen, a run
 * and writing arrange themselves on its side since stage 5 of the redesign, 2026-12-11 (`FirstScreen`, `WritingScreen`;
 * `FluteRunningSideways`, `FluteWritingSideways` and `TuneAndKeys` until then).
 */

/**
 * The speed panel: the metronome tab's board at rest, with OK in Play's place. The caller owns the
 * [wheel] and puts `closesTempoWheel` on [modifier], as it does upright.
 */
@Composable
internal fun FluteSpeedSideways(
    metronome: MetronomeUiState,
    wheel: TempoWheelState,
    onBpmChange: (Int) -> Unit,
    onTimeSignatureChange: (TimeSignature) -> Unit,
    tick: Boolean,
    onTick: (Boolean) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SidewaysPage(
        modifier = modifier,
        column = {
            // One child, so the column keeps it at its foot: the bell over OK (since 2026-11-27, the user's pick A).
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TabGap)) {
                TickBell(on = tick, onChange = onTick)
                SidewaysActionButton(
                    icon = AppIcons.Done,
                    text = stringResource(R.string.speed_done),
                    color = ActionGo,
                    onClick = onDone,
                )
            }
        },
    ) { card ->
        MetronomeStageSideways(metronome, wheel, onBpmChange, onTimeSignatureChange, card)
    }
}
