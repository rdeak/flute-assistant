// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysActionButton
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.SidewaysPage
import hr.bertlab.fluteassistant.ui.common.Stage
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/*
 * The scales game on a phone on its side (2026-12-03, spec `2026-12-03-notes-scales-game-design.md`, "Sideways"; the notes tab's
 * `NotesSideways` has the other games). The same three screens, in the shape every tab has, which Hold's page ([HoldSideways]) has:
 * the card from the rail to the column, and in the column the round ⬅️ at its head and Pick (the question and the summary) or OK
 * (the picker) low. The numbers are [ScalesSidewaysGeometry]'s.
 */

/**
 * The question: in the card the staff and the words, the line over the scale's name (its fingering after a second miss); under them,
 * across the card's foot, the dots of how far she is (they are 287 dp wide for two octaves, more than a staff beside the words has at
 * 800 or 640). Where the card is 567 dp or more inside (915 and 800 x 360 phones) the staff stands on the left and the words, centred as
 * one block as Hold's chart is, on the right: the line is the tuner's sideways one, two lines at 40 sp where the words have 300 dp and
 * three at 28 where they do not. Under that ([ScalesSidewaysGeometry.stacked]: 640 x 360, where beside the words the staff would have one
 * column of notes) the staff runs the card's width and the words stand under it in one row, the line (two lines at 28 sp) and the name.
 * The column is the ⬅️ ([back]) and Pick ([onChoose]).
 */
@Composable
internal fun ScalesSideways(scales: ScaleUiState, back: @Composable () -> Unit, onChoose: () -> Unit, modifier: Modifier = Modifier) {
    SidewaysPage(
        modifier,
        column = {
            back()
            SidewaysScalePick(scales.choice, scales.progress, onChoose)
        },
    ) { page ->
        Stage(modifier = page.testTag("scales_card"), padding = 0.dp) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(OutlineWidth)) {
                val key = remember(scales.turn) { ScaleNotes.keyFor(scales.turn.scale) }
                val inner = maxWidth.value
                val stacked = ScalesSidewaysGeometry.stacked(inner)
                Column(Modifier.fillMaxSize()) {
                    if (stacked) {
                        ScaleStaff(
                            round = scales.round,
                            key = key,
                            shape = scales.turn.scale.shape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("scales_staff"),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ScalesSidewaysGeometry.ROW_GAP.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = ScalesSidewaysGeometry.ROW_SIDE.dp)
                                .height(ScalesSidewaysGeometry.ROW_HEIGHT.dp),
                        ) {
                            ScalesLine(
                                scales = scales,
                                modifier = Modifier.weight(1f),
                                maxFont = 28.sp,
                                maxLines = 2,
                                height = ScalesSidewaysGeometry.ROW_HEIGHT.dp,
                                style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 1.2.em),
                            )
                            ScaleName(scales, Modifier.width(ScalesSidewaysGeometry.nameWidth(inner).dp))
                        }
                    } else {
                        val text = ScalesSidewaysGeometry.textWidth(inner).dp
                        val staff = ScalesSidewaysGeometry.staffWidth(inner).dp
                        val wide = text.value >= ScalesSidewaysGeometry.WIDE_ROOM
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(ScalesSidewaysGeometry.GAP.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(end = ScalesSidewaysGeometry.SIDE.dp),
                        ) {
                            ScaleStaff(
                                round = scales.round,
                                key = key,
                                shape = scales.turn.scale.shape,
                                modifier = Modifier
                                    .width(staff)
                                    .fillMaxHeight()
                                    .testTag("scales_staff"),
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(LineToName, Alignment.CenterVertically),
                                modifier = Modifier
                                    .width(text)
                                    .fillMaxHeight(),
                            ) {
                                ScalesLine(
                                    scales = scales,
                                    modifier = Modifier.fillMaxWidth(),
                                    maxFont = if (wide) 40.sp else 28.sp,
                                    maxLines = if (wide) 2 else 3,
                                    height = if (wide) 108.dp else 124.dp,
                                    style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 1.2.em),
                                )
                                ScaleName(scales, Modifier.fillMaxWidth())
                            }
                        }
                    }
                    DotsFoot(scales)
                }
            }
        }
    }
}

/** The dots across the card's foot, centred: [ScalesSidewaysGeometry.FOOT] tall. */
@Composable
private fun DotsFoot(scales: ScaleUiState) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(ScalesSidewaysGeometry.FOOT.dp),
    ) {
        ScaleDots(scales.round)
    }
}

/** Between the line and the scale's name or fingering (Hold's: the line and its chart). */
private val LineToName = 18.dp

/**
 * Pick in the column on the question and the summary: [SidewaysPickShell] with a bead for each chosen key, the key's letter on it
 * ([BeadRow], as the upright button's), at the size [SidewaysGeometry.pickDotSize] gives, the plain "…" bead counted. A screen reader
 * hears "Choose scales".
 */
@Composable
internal fun SidewaysScalePick(choice: ScaleChoice, progress: ScaleProgress, onChoose: () -> Unit, modifier: Modifier = Modifier) {
    val beads = scaleBeads(choice, progress)
    SidewaysPickShell(R.string.choose_scales, beads.count, onChoose, modifier) { dot ->
        BeadRow(beads.beads, beads.more, size = dot, gap = SidewaysGeometry.PICK_DOT_GAP.dp)
    }
}

/**
 * Which scales? on its side: the title and the upright picker's rows in the card (the nine majors in a line and the eight minors in
 * one, each key as wide as the room gives, then Play, Minor as and How far), the ⬅️ at the head of the column and OK low
 * ([onChosen] closes the picker, as the ⬅️ does). The rows are one width, the sticker line and [ScalesSidewaysGeometry.ROW_SLACK] (the rule
 * and the chips leave the slack free at their end), moved half the slack right, so that the line stands in the middle of the card.
 */
@Composable
internal fun ScalesPickerSideways(
    scales: ScaleUiState,
    back: @Composable () -> Unit,
    actions: NotesActions,
    onChosen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SidewaysPage(
        modifier,
        column = {
            back()
            SidewaysActionButton(
                icon = AppIcons.Done,
                text = stringResource(R.string.choose_notes_done),
                color = ActionGo,
                onClick = onChosen,
            )
        },
    ) { page ->
        Stage(modifier = page.testTag("scales_picker_card"), padding = 0.dp) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(OutlineWidth), contentAlignment = Alignment.TopCenter) {
                val keys = ScalesSidewaysGeometry.pickerKeys(maxWidth.value, maxHeight.value)
                // The column is ROW_SLACK wider than the sticker line, which the rule and the chips leave free at their end, and is moved half of
                // it right, so that the line, not the column, stands in the middle of the card.
                val slack = ScalesSidewaysGeometry.ROW_SLACK.dp
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .offset(x = slack / 2)
                        .width(ScalesSidewaysGeometry.pickerRowWidth(keys).dp)
                        .fillMaxHeight()
                        .padding(top = ScalesPickerGeometry.TOP_PAD, bottom = ScalesPickerGeometry.BOTTOM_PAD),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.GROUP_GAP)) {
                        PickerTitle(Modifier.padding(end = slack))
                        ScaleStickerRows(keys, scales.choice, scales.progress, actions)
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(end = slack)
                            .height(ScalesPickerGeometry.RULE_HEIGHT)
                            .background(FluteTheme.colors.border)
                            .testTag("scales_picker_rule"),
                    )
                    Box(Modifier.padding(end = slack)) { ScaleChipRows(scales.choice, actions) }
                }
            }
        }
    }
}

/**
 * "🎒 Which scales?" in the card, one line that shrinks to the room the backpack leaves, as the notes picker's title does. [modifier]
 * keeps the column's slack free at its end, as the rule's and the chips' do, so that at twice the text the title does not reach the card's edge.
 */
@Composable
private fun PickerTitle(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(ScalesSidewaysGeometry.TITLE_HEIGHT.dp)
            .testTag("scales_picker_title"),
    ) {
        Emoji(BACKPACK_EMOJI, size = 30.dp)
        Text(
            text = stringResource(R.string.scales_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, lineHeight = 1.2.em),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = PickerTitleFloor.asTextSize(), maxFontSize = 28.sp),
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

/** The least the title shrinks to, in dp (a floor in sp doubles at the largest text). */
private val PickerTitleFloor = 14.dp

/**
 * The end of the round on its side: the trophy beside the headline, as the notes game's, and under the headline the key's
 * sticker (large, its colour rising from where the round began), the dots across the foot as on the question; the ⬅️ at the head of
 * the column, Pick and Again low. The trophy is sized from the card's width, in dp. Nothing scrolls: the headline is measured last
 * and shrinks to the height the sticker leaves.
 */
@Composable
internal fun ScalesSummarySideways(
    scales: ScaleUiState,
    back: @Composable () -> Unit,
    onChoose: () -> Unit,
    onPlayAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val round = scales.round
    SidewaysPage(
        modifier,
        column = {
            back()
            SidewaysScalePick(scales.choice, scales.progress, onChoose)
            SidewaysActionButton(
                icon = AppIcons.Again,
                text = stringResource(R.string.play_again),
                color = ActionGo,
                onClick = onPlayAgain,
            )
        },
    ) { page ->
        Stage(modifier = page.testTag("scales_summary_card"), padding = 0.dp) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(OutlineWidth)) {
                val density = LocalDensity.current
                val trophy = (maxWidth * 0.2f).coerceIn(TrophyMin, TrophyMax)
                val gap = if (maxWidth < 500.dp) 16.dp else 26.dp
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            Trophy(round.score, round.notes.size, fontSize = with(density) { trophy.toSp().value.toInt() })
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(HeadlineToSticker, Alignment.CenterVertically),
                            ) {
                                // Weighted, so it is measured after the sticker and its autoSize fits the height it leaves; as wide as its words, so the
                                // trophy and the column stand together in the middle of the card.
                                Text(
                                    text = stringResource(headlineFor(round.score, round.notes.size)),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 32.sp, lineHeight = 1.2.em),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    autoSize = TextAutoSize.StepBased(minFontSize = HeadlineFloor.asTextSize(), maxFontSize = 32.sp),
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                // The room over the sticker keeps its star off the headline, and the row is as tall as the key and its shadow.
                                Box(Modifier.padding(top = NoteKeyOverhang).height(SummaryStickerSize.height + NoteKeyDepth)) {
                                    ScaleSticker(
                                        key = scales.turn.key,
                                        progress = scales.progress,
                                        width = SummaryStickerSize.width,
                                        height = SummaryStickerSize.height,
                                        modifier = Modifier.testTag("scale_sticker"),
                                        from = scales.startProgress,
                                    )
                                }
                            }
                        }
                    }
                    DotsFoot(scales)
                }
            }
        }
    }
}

private val HeadlineToSticker = 10.dp
