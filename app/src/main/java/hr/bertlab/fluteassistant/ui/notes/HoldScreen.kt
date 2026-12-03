// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.HoldLine
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.ui.common.AnnouncedLine
import hr.bertlab.fluteassistant.ui.common.FingeringDiagram
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.MicrophonePermissionCard
import hr.bertlab.fluteassistant.ui.common.TabPadding
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.bounce
import hr.bertlab.fluteassistant.ui.common.holdLineRes
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.quietKeys
import hr.bertlab.fluteassistant.ui.common.rememberBounce
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/**
 * Hold's own pieces of the notes tab (2026-11-28, spec `docs/superpowers/specs/2026-11-27-notes-hold-balloon-design.md`):
 * its one line, its hero row and the microphone card (shared with the scales game). The tab's back row (whose line it fills, beside the ⬅️), Pick, the
 * picker and the summary are the tab's.
 */

/** The fingering is in the note's colour before she plays and on another note or octave, and quiet while the balloon's note sounds: the tuner's rule. */
internal fun holdFingeringLit(round: HoldState): Boolean = round.phase != HoldPhase.GROWING

/**
 * The tab's one line in Hold, in [FeedbackLine]'s place (the back row's, beside the ⬅️) and sizes: what the round says ([holdLineRes]), or, in the error
 * colour, that the microphone failed, as on the tuner. "That's it!" bounces in. It shrinks to [minFont] before it cuts a
 * word ([WordFloor], the advice line's floor: the longest Croatian line stays whole at twice the text on a 360 dp phone),
 * and a caller short of room breaks it between words ([maxLines]). A screen reader hears each new line by itself, without
 * its emoji ([AnnouncedLine], since 2026-12-02; a polite live region on the text before), and the line as it comes, as
 * the balloon does: Hold listens only while its balloon is on screen, so the line coming is the game starting.
 */
@Composable
internal fun HoldLineText(
    hold: HoldUiState,
    modifier: Modifier = Modifier,
    maxFont: TextUnit = 32.sp,
    minFont: TextUnit = WordFloor.asTextSize(),
    maxLines: Int = 1,
    height: Dp = FeedbackLineHeight,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
) {
    val line = hold.round.line
    val scale = rememberBounce(on = line == HoldLine.DONE && !hold.micFailed)
    val words = stringResource(if (hold.micFailed) R.string.mic_failed else holdLineRes(line))
    AnnouncedLine(text = words, modifier = modifier, sayOnArrival = true) { hidden ->
        Text(
            text = words,
            color = if (hold.micFailed) MaterialTheme.colorScheme.error else Color.Unspecified,
            style = style,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            autoSize = TextAutoSize.StepBased(minFontSize = minFont, maxFontSize = maxFont),
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .then(if (maxLines > 1) Modifier.wrapContentHeight(Alignment.CenterVertically) else Modifier)
                .bounce(scale)
                .then(hidden),
        )
    }
}

/**
 * Hold's hero row, as tall as the tab's: the fingering of the balloon's note in the room left of Pick ([pick]), lit in
 * the note's colour or quiet ([holdFingeringLit]). No flames and no bubble: the balloon names the note.
 */
@Composable
internal fun HoldHeroRow(hold: HoldUiState, pick: @Composable () -> Unit) {
    val round = hold.round
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HoldChartGap),
        modifier = Modifier
            .fillMaxWidth()
            .height(HeroRowHeight),
    ) {
        FingeringDiagram(
            midi = round.midi,
            color = if (holdFingeringLit(round)) noteColor(round.midi) else quietKeys(FluteTheme.colors),
            modifier = Modifier.weight(1f),
        )
        pick()
    }
}

/** Between the fingering and Pick in the hero row. */
private val HoldChartGap = 12.dp

/**
 * Without the microphone, the tuner's card in the tab's place, hosted as the flute hosts it, upright and on its side:
 * Yes, Settings once the phone will not ask again ([micBlocked]), and the quiet Not now, which the phone's Back is too: it goes
 * to the grid, as a game's own Back does, and the game's Back handler stays off while the card is up. The one game screen without
 * the ⬅️. Hold's and the scales game's both (since 2026-12-03): one phone, one word on the microphone, one card.
 */
@Composable
internal fun GameMicrophoneCard(micBlocked: Boolean, actions: NotesActions, modifier: Modifier = Modifier) {
    BackHandler(onBack = actions.onMicrophoneNotNow)
    MicrophonePermissionCard(
        onRequestPermission = actions.onRequestMicrophone,
        onOpenSettings = actions.onOpenSettings.takeIf { micBlocked },
        onDismiss = actions.onMicrophoneNotNow,
        // On its side the card is a page of its own, with the margins of one: it gets the whole tab.
        modifier = if (LocalSideways.current) modifier.fillMaxSize() else modifier.fillMaxSize().padding(TabPadding),
    )
}
