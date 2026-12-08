// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.SidewaysPage
import hr.bertlab.fluteassistant.ui.common.SidewaysWords
import hr.bertlab.fluteassistant.ui.common.Stage

/*
 * The scales game on a phone on its side (2026-12-03, spec `2026-12-03-notes-scales-game-design.md`, "Sideways"; the notes tab's
 * `NotesSideways` has the other games). The same three screens, in the shape every tab has, which Hold's page ([HoldSideways]) has:
 * the card from the rail to the column, and in the column the round ⬅️ at its head and Pick (the question and the summary) or OK
 * (the picker) low. The numbers are [ScalesSidewaysGeometry]'s.
 */

/**
 * The question: in the card the staff and the words, the line over the scale's name (its fingering after a second miss); under them, across
 * the card's foot, the dots of how far she is (287 dp wide for two octaves of a scale, more than a staff beside the words has at 800 or
 * 640; a longer round's, a chromatic scale's 49, stand closer and smaller, [DotsFoot]). Where the card is 567 dp or more inside (915 and
 * 800 x 360 phones) the staff stands on the left and the words, centred as one block as Hold's chart is, on the right: the line is the
 * tuner's sideways one, two lines at 40 sp where the words have 300 dp and three at 28 where they do not. Under that
 * ([ScalesSidewaysGeometry.stacked]: 640 x 360, where beside the words the staff would have one column of notes) the staff runs the card's
 * width and the words stand under it in one row, the line (two lines at 28 sp) and the name. The column is the ⬅️ ([back]) and Pick
 * ([onChoose]). The name is a button since 2026-12-04 ([ScaleNameButton]): its tap is [onFurther].
 */
@Composable
internal fun ScalesSideways(
    scales: ScaleUiState,
    back: @Composable () -> Unit,
    onChoose: () -> Unit,
    onFurther: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SidewaysPage(
        modifier,
        column = {
            back()
            SidewaysScalePick(scales.choice, scales.progress, onChoose)
        },
    ) { page ->
        Stage(modifier = page.testTag("scales_card"), padding = 0.dp) {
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
 * The dots across the card's foot, centred: [ScalesSidewaysGeometry.FOOT] tall, as wide as the card's inside, with
 * [ScalesSidewaysGeometry.FOOT_SIDE] of it kept free either side. The row's room is what that leaves
 * ([ScalesSidewaysGeometry.dotsRoom], worked out from the width measured here): a round of 49 dots fills it, closer and smaller
 * ([ScaleStaffGeometry.dotsLook]), and a round that fits stands as it did.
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

/**
 * Pick in the column on the question and the summary: [SidewaysPickShell] with a bead for each chosen thing, its letter on it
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
 * Pick on its side (since 2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick"; one card of the scales' rows from
 * 2026-12-03): upright's two levels in the card from the rail to the column, the ⬅️ at the column's head ([back]) and OK low in it.
 * With no [page], the four pictures: their title over the four tiles in one row ([ScalePicturesRow]), a tap on one is [onOpen]. With a
 * page, its title (its tile's emoji and word) and the upright page's pieces ([PageOnItsSide]). OK ([onChosen]) does what upright's OK
 * does: from a page back to the four pictures, from the four pictures out of Pick.
 *
 * Each level takes no touch for a double tap's time after it comes up ([seesNoTouchForADoubleTap]), its card and its OK both, as upright:
 * OK stands in the same place on both levels, so the second tap of a double tap on a page's OK would close Pick. The ⬅️ is not held back.
 */
@Composable
internal fun ScalesPickerSideways(
    scales: ScaleUiState,
    page: ScaleKind?,
    onOpen: (ScaleKind) -> Unit,
    back: @Composable () -> Unit,
    actions: NotesActions,
    onChosen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Each level is a place of its own in the composition, so its wait starts as it comes up, also as a page's OK brings the pictures back.
    key(page) {
        val guard = Modifier.seesNoTouchForADoubleTap()
        SidewaysPage(
            modifier,
            column = {
                back()
                SidewaysOk(onChosen, guard)
            },
        ) { card ->
            Stage(modifier = card.testTag("scales_picker_card"), padding = 0.dp) {
                BoxWithConstraints(Modifier.fillMaxSize().padding(OutlineWidth).then(guard), contentAlignment = Alignment.TopCenter) {
                    if (page == null) {
                        PicturesOnItsSide(scales, onOpen)
                    } else {
                        PageOnItsSide(page, scales, actions, maxWidth.value, maxHeight.value)
                    }
                }
            }
        }
    }
}

/**
 * The four pictures in the card on its side: the title "🎒 What shall we play?" ([PickTitleOnItsSide]) over the four tiles in one row
 * ([ScalePicturesRow]), which take the rest of the card, [ScalesSidewaysGeometry.PICTURES_SIDE] in from its sides.
 */
@Composable
private fun PicturesOnItsSide(scales: ScaleUiState, onOpen: (ScaleKind) -> Unit) {
    val side = ScalesSidewaysGeometry.PICTURES_SIDE.dp
    Column(
        verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.GROUP_GAP),
        modifier = Modifier
            .fillMaxSize()
            .padding(start = side, end = side, top = ScalesPickerGeometry.TOP_PAD, bottom = ScalesPickerGeometry.BOTTOM_PAD),
    ) {
        PickTitleOnItsSide(stringResource(R.string.scales_pick_title))
        ScalePicturesRow(scales.choice, scales.progress, onOpen, Modifier.fillMaxWidth().weight(1f))
    }
}

/**
 * A page of Pick in the card on its side, [kind]'s, in a card [width] x [height] dp inside: its title (its tile's emoji and word) and the
 * upright page's pieces. The scales' and the arpeggios' pages have the nine majors in a line and the eight minors in one, each key as wide
 * as the room gives ([ScalesSidewaysGeometry.pickerKeys]), and the scales' page the row Minor as at the card's foot, as on its side before
 * the pages (2026-12-03); the chromatic scales' and the sevenths' pages have their lines under their labels ([ShortPageLines]), in the
 * middle of the room under the title, their stickers the size of the key pages' (one sticker on every page, as upright). The rows are one
 * width, the sticker line and [ScalesSidewaysGeometry.ROW_SLACK] (the title and the chips leave the slack free at their end), moved half
 * the slack right, so that the line stands in the middle of the card and the title stands in one place on every page.
 */
@Composable
private fun PageOnItsSide(kind: ScaleKind, scales: ScaleUiState, actions: NotesActions, width: Float, height: Float) {
    val keys = ScalesSidewaysGeometry.pickerKeys(width, height)
    // The column is ROW_SLACK wider than the sticker line, which the chips leave free at their end, and is moved half of it
    // right, so that the line, not the column, stands in the middle of the card.
    val slack = ScalesSidewaysGeometry.ROW_SLACK.dp
    val column = ScalesSidewaysGeometry.pickerRowWidth(keys).dp
    Column(
        verticalArrangement = if (kind.isKeyPage) Arrangement.SpaceBetween else Arrangement.spacedBy(ScalesPickerGeometry.GROUP_GAP),
        modifier = Modifier
            .offset(x = slack / 2)
            .width(column)
            .fillMaxHeight()
            .padding(top = ScalesPickerGeometry.TOP_PAD, bottom = ScalesPickerGeometry.BOTTOM_PAD),
    ) {
        // The column's slack is kept free at the title's end, as at the chips', so that at twice the text it does not reach the card's edge.
        val title = stringResource(scaleKindRes(kind))
        if (kind.isKeyPage) {
            // The rows' labels are one size, measured once for the stickers' rows and the chips'.
            val labelSize = rowLabelSize()
            Column(verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.GROUP_GAP)) {
                PickTitleOnItsSide(title, Modifier.padding(end = slack))
                ScaleStickerRows(keys, scales.choice, scales.progress, actions, labelSize, kind)
            }
            if (kind.hasForms) Box(Modifier.padding(end = slack)) { ScaleFormsRow(scales.choice, actions, labelSize) }
        } else {
            PickTitleOnItsSide(title, Modifier.padding(end = slack))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                ShortPageLines(kind, keys, scales.choice, scales.progress, actions, column - slack - ScalesPickerGeometry.SHORT_INDENT)
            }
        }
    }
}

/**
 * A level's title in Pick's card on its side, the four pictures' or a page's: [title] is its emoji and its words ("🎒 What shall we play?",
 * "🪜 Scales"), the emoji a picture of [ScalesSidewaysGeometry.TITLE_EMOJI] dp before the words, which shrink to [PickerTitleFloor] in one
 * line [ScalesSidewaysGeometry.TITLE_HEIGHT] tall. A page's title keeps its column's slack free at its end ([modifier]).
 */
@Composable
private fun PickTitleOnItsSide(title: String, modifier: Modifier = Modifier) {
    val (emoji, words) = emojiAndWords(title)
    SidewaysPickerTitle(
        words, PickerTitleFloor,
        modifier.fillMaxWidth().height(ScalesSidewaysGeometry.TITLE_HEIGHT.dp).testTag("scales_picker_title"),
    ) { Emoji(emoji, size = ScalesSidewaysGeometry.TITLE_EMOJI.dp) }
}

/**
 * The end of the round on its side: the trophy beside the headline, as the notes game's, and under the headline the played thing's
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
