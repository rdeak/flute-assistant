// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.LocalTabZoom
import hr.bertlab.fluteassistant.ui.common.SidewaysActionButton
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.SidewaysPage
import hr.bertlab.fluteassistant.ui.common.Stage
import hr.bertlab.fluteassistant.ui.common.TabGap
import hr.bertlab.fluteassistant.ui.common.TabletGeometry
import hr.bertlab.fluteassistant.ui.common.fitOrScroll
import hr.bertlab.fluteassistant.ui.metronome.MetronomeStageSideways
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.metronome.TempoWheelState
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.ActionStop

/*
 * The flute on a phone on its side (spec `2026-11-05-landscape-design.md`, "Flute"; mockups
 * `fit-v2.html` for writing and `frame.html`, option A, for a tune running). `FluteContent` builds
 * the pieces, the same ones upright shows, and these only say where they stand.
 */

/** Between the keys and the two big buttons, as `SidewaysGeometry.keyHeight` counts it. */
private val KeysToButtons = SidewaysGeometry.MARGIN.dp

/** The keys' column's own least height: the page's least, less the margins above and below it. */
private val KeysColumnMinHeight = (SidewaysGeometry.WRITING_MIN_HEIGHT - 2 * SidewaysGeometry.MARGIN).dp

/** A notice's room in the keys' column, over the buttons: two lines of words at their least. */
private val NoticeHeight = 40.dp

/**
 * Writing a tune: the staff's card, which takes all the width the keys leave, and the keys with Play
 * and Listen to me under them. There is no right column here: beside the keys it left the staff about
 * three beats at 800 dp wide (`fit-v2.html`), so the two buttons went under the keys, in upright's
 * order, leaving a child nothing to relearn. [keys] is handed its modifier, the keys' sizes
 * ([WritingKeysGeometry.sideways]: the pills 40, every key the height's, the tools in three groups) and the gap between the
 * keys, from the window's size; the staff stays at rest scale. Below
 * [SidewaysGeometry.WRITING_MIN_HEIGHT], shorter than any phone it was drawn for, the keys would
 * overflow onto Play, so the column of keys and buttons scrolls instead, as upright's tab does.
 *
 * A [notice] (since 2026-12-10: a refused file's line, [RefusalLine]) stands in the column over the buttons, [NoticeHeight]
 * tall, while it shows: the keys give it their room, as if the window were that much shorter (at 360 dp tall a key is 61
 * dp tall then, over its least, 58, where it is 85), and take it back when it goes.
 */
@Composable
internal fun FluteWritingSideways(
    tune: @Composable (Modifier) -> Unit,
    toggle: @Composable (Modifier) -> Unit,
    keys: @Composable (Modifier, WritingKeysGeometry.Sizes, Dp) -> Unit,
    buttons: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    stageModifier: Modifier = Modifier,
    notice: (@Composable (Modifier) -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val margin = SidewaysGeometry.MARGIN.dp
        val contentWidth = maxWidth.value
        // The room the keys have: the window's, less the notice and its gap while one shows.
        val noticeRoom = if (notice != null) NoticeHeight + KeysToButtons else 0.dp
        val keysRoom = maxHeight.value - noticeRoom.value
        val keyHeight = SidewaysGeometry.keyHeight(keysRoom)
        val keysFit = keysRoom >= SidewaysGeometry.WRITING_MIN_HEIGHT
        // A tablet gives the staff more of the room: a zoomed tab has height to spare, and a tune wants the width.
        val zoom = LocalTabZoom.current
        val keysWidth = if (zoom > 1f) TabletGeometry.sidewaysKeys(zoom) else SidewaysGeometry.keysWidth(contentWidth)
        val keyGap = SidewaysGeometry.keyGap(contentWidth)
        Row(
            horizontalArrangement = Arrangement.spacedBy(margin),
            modifier = Modifier
                .fillMaxSize()
                .padding(margin),
        ) {
            Stage(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag(FLUTE_STAGE_TAG)
                    .then(stageModifier),
            ) {
                // The staff in the card's middle, the toggle at its top right (since stage 2 of the piano).
                Box(Modifier.fillMaxSize()) {
                    tune(Modifier.align(Alignment.Center))
                    toggle(Modifier.align(Alignment.TopEnd))
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(KeysToButtons),
                modifier = Modifier
                    .width(keysWidth.dp)
                    .fitOrScroll(fits = keysFit, minHeight = KeysColumnMinHeight + noticeRoom),
            ) {
                keys(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    WritingKeysGeometry.sideways(keyHeight, keysWidth, keyGap),
                    keyGap.dp,
                )
                notice?.invoke(
                    Modifier
                        .fillMaxWidth()
                        .height(NoticeHeight),
                )
                buttons(Modifier)
            }
        }
    }
}

/**
 * A tune running, Play or Your turn, the screen a child reads from a music stand: the keys and the
 * two buttons are gone, the card widens to the right column, and the column holds the advice at its
 * top and Stop low on the right, in Listen to me's corner, under the thumb that started the run.
 * [tune] comes drawn at `SidewaysGeometry.runningStaffScale`. [line] is the one line of words, the advice or
 * "Get ready: B4" through the count-in of a "Your turn", which the caller builds for both layouts; [pictures], in Play of a tune
 * with a piano, the two parts' keys, over Stop (the piano has no card here). No fingering shows here, nor upright since
 * 2026-12-11 (the column is 116 dp wide and the diagram would be about 23 dp tall); a wrong note's line, "Check your
 * fingers", is one of the advices and does.
 */
@Composable
internal fun FluteRunningSideways(
    tune: @Composable (Modifier) -> Unit,
    line: @Composable () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    pictures: (@Composable () -> Unit)? = null,
) {
    val stop: @Composable () -> Unit = {
        SidewaysActionButton(
            icon = AppIcons.Stop,
            text = stringResource(R.string.stop),
            color = ActionStop,
            onClick = onStop,
        )
    }
    SidewaysPage(
        modifier = modifier,
        column = {
            line()
            if (pictures == null) {
                stop()
            } else {
                // Play of a tune with a piano (since 2026-12-08): the two parts' pictures over Stop.
                Column(verticalArrangement = Arrangement.spacedBy(TabGap)) {
                    pictures()
                    stop()
                }
            }
        },
    ) { card ->
        Stage(verticalArrangement = Arrangement.Center, modifier = card) {
            tune(Modifier)
        }
    }
}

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
