// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysPage
import hr.bertlab.fluteassistant.ui.common.SidewaysWords
import hr.bertlab.fluteassistant.ui.common.Stage

/*
 * The scales game on a phone on its side (2026-12-03, spec `2026-12-03-notes-scales-game-design.md`, "Sideways"; its steps since 2026-12-22,
 * spec `2026-12-22-scales-tap-to-play-design.md`; the notes tab's `NotesSideways` has the other games). The same screens as upright, in the
 * shape every tab has, which Hold's page ([HoldSideways]) has: the thing from the rail to the column, and in the column the round ⬅️ at its
 * head and, on the summary, Again low. The room Pick had in the column until then stays empty. The numbers are [ScalesSidewaysGeometry]'s.
 */

/**
 * The question: in the card the staff and the words, the line over the scale's name (its fingering after a second miss); under them,
 * across the card's foot, the dots of how far she is (460 dp wide for two octaves of a scale at 12 dp a dot, which the 915 and 800 x 360
 * phones' cards hold; at 640 x 360 they stand closer and smaller, as a chromatic scale's 49 do on every phone, [DotsFoot]). Where the card
 * is 573 dp or more inside (915 and 800 x 360 phones) the staff stands on the left and the words, centered as one block as Hold's chart is,
 * on the right: the line is the tuner's sideways one, two lines at 40 sp where the words have 300 dp and three at 28 where they do not.
 * Under that ([ScalesSidewaysGeometry.stacked]: 640 x 360, where beside the words the staff would have one column of notes) the staff runs
 * the card's width and the words stand under it in one row, the line (two lines at 28 sp) and the name. The column is the ⬅️ ([back])
 * alone. The name is a button since 2026-12-04 ([ScaleNameButton]): its tap is [onFurther]. The card takes [guard], the wait for a double
 * tap of the sticker that started the round: the name can stand where the sticker stood.
 */
@Composable
internal fun ScalesSideways(
    scales: ScaleUiState,
    back: @Composable () -> Unit,
    onFurther: () -> Unit,
    modifier: Modifier = Modifier,
    guard: Modifier = Modifier,
) {
    SidewaysPage(modifier, column = { BackAlone(back) }) { page ->
        Stage(modifier = page.then(guard).testTag("scales_card"), padding = 0.dp) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(OutlineWidth)) {
                val inner = maxWidth.value
                val stacked = ScalesSidewaysGeometry.stacked(inner)
                Column(Modifier.fillMaxSize()) {
                    if (stacked) {
                        ScaleStaff(scales, Modifier.fillMaxWidth().weight(1f).testTag("scales_staff"))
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
                            ScaleName(scales, onFurther, Modifier.width(ScalesSidewaysGeometry.nameWidth(inner).dp))
                        }
                    } else {
                        val text = ScalesSidewaysGeometry.textWidth(inner).dp
                        val staff = ScalesSidewaysGeometry.staffWidth(inner).dp
                        val words = SidewaysWords.of(text)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(ScalesSidewaysGeometry.GAP.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(end = ScalesSidewaysGeometry.SIDE.dp),
                        ) {
                            ScaleStaff(scales, Modifier.width(staff).fillMaxHeight().testTag("scales_staff"))
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(LineToChart, Alignment.CenterVertically),
                                modifier = Modifier
                                    .width(text)
                                    .fillMaxHeight(),
                            ) {
                                ScalesLine(
                                    scales = scales,
                                    modifier = Modifier.fillMaxWidth(),
                                    maxFont = words.font,
                                    maxLines = words.lines,
                                    height = words.height,
                                    style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 1.2.em),
                                )
                                ScaleName(scales, onFurther, Modifier.fillMaxWidth())
                            }
                        }
                    }
                    DotsFoot(scales)
                }
            }
        }
    }
}

/**
 * The dots across the card's foot, centered: [ScalesSidewaysGeometry.FOOT] tall, as wide as the card's inside, with
 * [ScalesSidewaysGeometry.FOOT_SIDE] of it kept free either side. The row's room is what that leaves
 * ([ScalesSidewaysGeometry.dotsRoom], worked out from the width measured here): a round of more dots than fit it at 12 dp and 4 apart (over
 * 24 at 640 x 360) fills it, closer and smaller ([ScaleStaffGeometry.dotsLook]), and a round that fits stands at its most.
 */
@Composable
private fun DotsFoot(scales: ScaleUiState) {
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(ScalesSidewaysGeometry.FOOT.dp),
    ) {
        ScaleDots(scales.round, room = ScalesSidewaysGeometry.dotsRoom(maxWidth.value).dp)
    }
}

/** The column with nothing but the ⬅️ ([back]), at its head: a column's lone child would go low ([SidewaysPage]). */
@Composable
private fun ColumnScope.BackAlone(back: @Composable () -> Unit) {
    back()
    Spacer(Modifier.weight(1f))
}

/**
 * The steps before a round on its side (2026-12-22): with no page open the four pictures in one row straight on the page
 * ([ScaleKindTiles]), under "🎒 What shall we play?"; else the stickers of the page's kind in the card ([ScaleStickers]: the nine majors in
 * one line), under its emoji and word. The column has the ⬅️ ([back]) alone. What takes a tap holds [guard], the step's wait for a double tap,
 * which the ⬅️ never does.
 */
@Composable
internal fun ScalesChoosingSideways(
    scales: ScaleUiState,
    back: @Composable () -> Unit,
    actions: NotesActions,
    modifier: Modifier = Modifier,
    guard: Modifier = Modifier,
) {
    val kind = scales.page
    SidewaysPage(modifier, column = { BackAlone(back) }) { page ->
        if (kind == null) {
            Column(page, verticalArrangement = Arrangement.spacedBy(ScalesSidewaysGeometry.TITLE_GAP.dp)) {
                StepTitle(R.string.scales_pick_title, Modifier.testTag("scales_title"))
                ScaleKindTiles(actions.onOpenScalePage, Modifier.fillMaxWidth().weight(1f).then(guard))
            }
        } else {
            Stage(modifier = page.testTag("scales_stickers_card"), padding = 0.dp) {
                Column(Modifier.fillMaxSize().padding(OutlineWidth).padding(top = ScalesSidewaysGeometry.TITLE_GAP.dp)) {
                    StepTitle(scaleKindRes(kind), Modifier.padding(horizontal = ScaleStickersGeometry.SIDE_PAD).testTag("scales_title"))
                    ScaleStickers(
                        kind, scales.choice.form, scales.progress, actions.onPlayScale, actions.onChooseScaleForm,
                        Modifier.fillMaxWidth().weight(1f).then(guard),
                    )
                }
            }
        }
    }
}

/** A step's title on its side, in the notes picker's title's look ([PickerTitle]), one line [ScalesSidewaysGeometry.TITLE_HEIGHT] tall. */
@Composable
private fun StepTitle(@StringRes title: Int, modifier: Modifier) {
    val (emoji, words) = emojiAndWords(stringResource(title))
    PickerTitle(words, emoji, modifier.fillMaxWidth().height(ScalesSidewaysGeometry.TITLE_HEIGHT.dp))
}

/**
 * The end of the round on its side: the trophy beside the headline, as the notes game's, and under the headline the played thing's
 * sticker (large, its color rising from where the round began), the dots across the foot as on the question; the ⬅️ at the head of
 * the column and Again low. The trophy is sized from the card's width, in dp. Nothing scrolls: the
 * headline is measured last and shrinks to the height the sticker leaves.
 */
@Composable
internal fun ScalesSummarySideways(
    scales: ScaleUiState,
    back: @Composable () -> Unit,
    onPlayAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val round = scales.round
    SidewaysPage(
        modifier,
        column = {
            back()
            SidewaysAgain(onPlayAgain)
        },
    ) { page ->
        Stage(modifier = page.testTag("scales_summary_card"), padding = 0.dp) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(OutlineWidth)) {
                val card = maxWidth
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        // The headline's column is as wide as its words, so the trophy and the column stand together in the middle of the card.
                        SidewaysSummary(
                            round.score, round.notes.size, card = card, headlineFloor = HeadlineFloor, fills = false,
                            gap = HeadlineToSticker,
                        ) {
                            SummarySticker(scales)
                        }
                    }
                    DotsFoot(scales)
                }
            }
        }
    }
}

private val HeadlineToSticker = 10.dp
