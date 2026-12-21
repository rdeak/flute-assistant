// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.annotation.StringRes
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.SidewaysActionButton
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.SidewaysPage
import hr.bertlab.fluteassistant.ui.common.Stage
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.theme.ActionGo

/*
 * The notes game on a phone on its side (spec `2026-11-05-landscape-design.md`, "Notes game";
 * mockups `hand.html` and `more.html`; the two games and the keys, spec
 * `2026-11-07-notes-hear-and-sticker-book-design.md`, "Sideways"). The phone is in the hand here,
 * not on a stand. Three screens, each in the shape every tab has: where am I on the left, the thing
 * itself in the middle, what to do in the right column, which the round ⬅️ heads on all three (and on Hold's):
 * the question (the bubble in a panel, the staff, the places under the ⬅️ and over Pick), the picker (Sound, OK low)
 * and the summary (the trophy, stars, tiles and keys; Pick, Again low). The games themselves are the grid's
 * (`GameGrid`), and the ⬅️ takes the place the three game pills had at the column's head (2026-12-03, spec
 * `2026-12-03-notes-game-grid-design.md`, "Sideways game screens"). `NoteStaff` is the same one
 * upright draws, phrase and all, and takes the card's full height; a place is the staff's height over
 * the visible places plus two, which the spec's table gives (26 dp at 411 tall with the usual notes,
 * 23 at 360), and this tab never scrolls at 360 tall or more, as scrolling would fight the slide.
 */

/** The panel left of the staff: the bubble, the streak and the feedback line (the mockup's 124). */
private val PanelWidth = 124.dp

/**
 * The round's places in the column: 28 dp and 7 apart on every phone (since 2026-12-03). Until Hold's third pill
 * (2026-11-28) they were 28 and 7 on every phone; the three pills took 102 dp of the column and shrank them to 23 and 4
 * under 400 dp tall, and the ⬅️, 48 dp where the pills were 102, gives the room back: at 360 dp tall the column is 330 dp
 * inside, and the ⬅️ (48), the places' 14 dp under it and their 168, and Pick (84) leave 16 dp spare. Find's and Hear's ten
 * are in two columns, Hold's five in one.
 */
private val ColumnPlace = 28.dp
private val ColumnPlaceGap = 7.dp

/** Between the ⬅️ and the places under it (the drawing's), the two being the column's first block and Pick its last. */
private val KeyToPlaces = 14.dp

/** The streak's slot, as tall as the pill, so the bubble does not move when the first flame comes. */
private val StreakSlotHeight = 52.dp

/** The feedback line's room in the panel: two lines of its 22 sp, so that nothing moves when it comes and goes. */
private val FeedbackHeight = 64.dp

/**
 * How small the panel's feedback line may shrink in its two lines (it was 12 sp). At twice the text the 124 dp panel
 * holds "❓ Find the next note" from about 11 sp down and "❓ Nađi sljedeću notu" from about 10, where the words
 * broke inside themselves or ran past the second line; 9 is the least that is still a legible floor, and a floor only
 * matters where the text would not fit. In dp since 2026-12-03, as a word's floor is (`ui/CLAUDE.md`: a floor in sp doubles
 * at the largest text): 9 dp is what 9 sp is at the normal text size, and at twice the text the line may shrink as far
 * as at the normal one, where the words need it.
 */
internal val PanelFeedbackFloor = 9.dp

/** The staff's card is padded 10 dp, less than the 16 of the others: the staff needs every dp of height. */
private val StaffCardPadding = 10.dp

/**
 * The whole game sideways: the picker, the summary or the question, as [view] says (`NotesContent` keeps
 * that, so the picker stays open when the phone turns). The round ⬅️ heads the right column of all of them, the same
 * key as upright's, and does what `OpenGame` says once for both layouts ([onBack]): on the picker it closes the picker as OK
 * does, elsewhere it goes back to the grid. The scales game's Pick has the page open on it ([scalePage], null for its four
 * pictures, since 2026-12-04), which a tile opens ([onOpenScalePage]); on a page the ⬅️ goes back to the four pictures and says
 * so, as upright, and OK ([onChosen]) is `OpenGame`'s for the level that is up.
 */
@Composable
internal fun NotesSideways(
    state: NotesRound,
    view: NotesView,
    onChoose: () -> Unit,
    onChosen: () -> Unit,
    onBack: () -> Unit,
    actions: NotesActions,
    modifier: Modifier = Modifier,
    summary: SummaryOf = state.summary(emptySet()),
    flown: Set<Int> = emptySet(),
    hold: HoldUiState? = null,
    scales: ScaleUiState? = null,
    scalePage: ScaleKind? = null,
    onOpenScalePage: (ScaleKind) -> Unit = {},
) {
    val back: @Composable () -> Unit = { GameBackKey(picker = view == NotesView.PICKER, onBack = onBack, page = scalePage != null) }
    Box(modifier.fillMaxSize()) {
        when (view) {
            NotesView.PICKER -> if (scales != null) {
                ScalesPickerSideways(scales, scalePage, onOpenScalePage, back, actions, onChosen)
            } else {
                PickerSideways(state, back, actions.onTogglePracticeNote, actions.onToggleSound, onChosen, flown)
            }
            NotesView.SUMMARY -> if (scales != null) {
                ScalesSummarySideways(scales, back, onChoose, actions.onPlayAgain)
            } else {
                SummarySideways(state, summary, back, onChoose, actions.onPlayAgain)
            }
            NotesView.QUESTION -> if (scales != null) {
                ScalesSideways(scales, back, onChoose, actions.onScaleFurther)
            } else if (hold != null) {
                HoldSideways(
                    hold = hold,
                    column = {
                        BackAndPlaces(back) {
                            BalloonRow(hold.round.flights, hold.round.roundOver, column = true, place = ColumnPlace, gap = ColumnPlaceGap)
                        }
                        SidewaysPickButton(state.practiceNotes, state.progress, onChoose)
                    },
                )
            } else {
                QuestionSideways(state, back, onChoose, actions.onNoteTapped, actions.onHearAgain)
            }
        }
    }
}

/**
 * The first block of a question's column: the ⬅️ with the round's [places] [KeyToPlaces] under it, both in the column's
 * middle. Pick is the column's other child, so the page's arrangement puts it low (the drawing, `side_find_back`).
 */
@Composable
private fun BackAndPlaces(back: @Composable () -> Unit, places: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(KeyToPlaces)) {
        back()
        places()
    }
}

/**
 * The panel, the staff's card and the column: the bubble on the left, where a right hand will not
 * cover it, the staff in the middle with its note column (or the phrase's columns) in the center and
 * room on the right for the sliding finger, and the ⬅️ over the ten places over Pick on the right.
 */
@Composable
private fun QuestionSideways(
    state: NotesRound,
    back: @Composable () -> Unit,
    onChoose: () -> Unit,
    onNoteTapped: (Int) -> Unit,
    onHearAgain: () -> Unit,
) {
    // The place under the child's finger while they slide, before they let go; the speaker waits for it.
    var placing by remember { mutableStateOf<Int?>(null) }
    SidewaysPage(
        column = {
            BackAndPlaces(back) {
                RoundProgress(results = state.results, roundOver = state.roundOver, twoColumns = true, place = ColumnPlace, gap = ColumnPlaceGap)
            }
            SidewaysPickButton(state.practiceNotes, state.progress, onChoose)
        },
    ) { page ->
        Row(modifier = page, horizontalArrangement = Arrangement.spacedBy(SidewaysGeometry.MARGIN.dp)) {
            QuestionPanel(state, placing, onHearAgain, Modifier.width(PanelWidth).fillMaxHeight())
            Stage(modifier = Modifier.weight(1f).fillMaxHeight(), padding = StaffCardPadding) {
                StaffWithBurst(state, placing, { placing = it }, onNoteTapped, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

/**
 * On the page, not in a card: the 108 dp bubble, the streak and the feedback line. The bubble is the
 * note in Find and, in Hear, the speaker that plays the phrase again, which waits while a finger is
 * [placing] a note, as that is answering.
 */
@Composable
private fun QuestionPanel(state: NotesRound, placing: Int?, onHearAgain: () -> Unit, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        modifier = modifier,
    ) {
        QuestionBubble(state, placing, onHearAgain, size = 108.dp, speaker = 52.dp, noteFont = 56.sp)
        StreakFlames(state.streak, Modifier.height(StreakSlotHeight))
        FeedbackLine(
            state = state,
            placing = placing,
            maxFont = 22.sp,
            floor = PanelFeedbackFloor,
            maxLines = 2,
            height = FeedbackHeight,
            style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 1.2.em),
        )
    }
}

/**
 * Pick in the column: the backpack and the word over a bead with its letter for each chosen letter, as upright's
 * Pick button but 116 wide and 84 tall like the other plain buttons ([SidewaysPickShell]).
 */
@Composable
private fun SidewaysPickButton(
    practiceNotes: Set<Int>,
    progress: NoteProgress,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SidewaysPickShell(R.string.choose_notes, letterDotColors(practiceNotes, progress).size, onChoose, modifier) { dot, labelFloor ->
        LetterDots(practiceNotes, progress, size = dot, gap = SidewaysGeometry.PICK_DOT_GAP.dp, labelFloor = labelFloor)
    }
}

/**
 * The Pick button in the column, whatever the game puts under its word: the backpack and "Pick" over [beads] beads, which the
 * game draws in [content] at the size the button gives them (the notes' [SidewaysPickButton]; a screen reader hears [name]; the scales
 * game's button grows with what is chosen and has its own, [SidewaysScaleCorner], since 2026-12-08). The backpack is sized in dp
 * so large text leaves the word its room. The beads are 12 dp (11 until 2026-12-01), or fewer dp where seven of them would
 * come within [SidewaysGeometry.pickDotSize]'s 9 dp of the outline (all fifteen notes on the 100 dp
 * column), sized from the button's own width, which is the column's. The word keeps 6 dp from the
 * outline and shrinks to fit the rest.
 */
@Composable
internal fun SidewaysPickShell(
    @StringRes name: Int,
    beads: Int,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (dot: Dp, labelFloor: Dp) -> Unit,
) {
    val description = stringResource(name)
    // The word's floor is in dp, as a floor in sp doubles with the text and the 100 dp column then has no room for "Odaberi" at the largest size.
    ChunkyButton(
        onClick = onChoose,
        shape = RoundedCornerShape(SidewaysGeometry.PICK_ROUND.dp),
        depth = SidewaysGeometry.PICK_DEPTH.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(SidewaysGeometry.PICK_FACE.dp)
            .semantics { contentDescription = description },
    ) {
        BoxWithConstraints {
            val dot = SidewaysGeometry.pickDotSize(maxWidth.value, beads).dp
            val labelFloor = SidewaysGeometry.pickLabelFloor(maxWidth.value).dp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SidewaysGeometry.PICK_WORD_GAP.dp),
                modifier = Modifier.padding(horizontal = SidewaysGeometry.PICK_WORD_SIDE.dp),
            ) {
                SidewaysPickWord()
                content(dot, labelFloor)
            }
        }
    }
}

/**
 * The backpack and the word of the Pick button in the column, in a row: the backpack a picture of 24 dp, the word 22 sp that shrinks to
 * the room, to [ColumnWordFloor] at the least, 4 dp from it. The notes games' button ([SidewaysPickShell]) and the scales game's
 * ([SidewaysScaleCorner]) have this row. [modifier] is the row's: the scales game's holds it to its own height
 * ([ScalePickTrayGeometry.CORNER_WORD], the backpack's text box), so larger text takes none of its rows' room. With [hidden] the word is hidden
 * from a screen reader, which hears the button's name. The backpack is tagged "pick_word_backpack", for the tests that read both buttons' rows.
 */
@Composable
internal fun SidewaysPickWord(modifier: Modifier = Modifier, hidden: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier) {
        Emoji(BACKPACK_EMOJI, size = 24.dp, modifier = Modifier.testTag("pick_word_backpack"))
        Text(
            text = stringResource(R.string.pick_notes),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 22.sp, lineHeight = 1.25.em),
            maxLines = 1,
            autoSize = shrinkTo(ColumnWordFloor, 22.sp),
            modifier = Modifier.weight(1f, fill = false).then(if (hidden) Modifier.semantics { hideFromAccessibility() } else Modifier),
        )
    }
}

/**
 * The title and the same rows as upright in the card, with bigger keys that narrow to fit the card
 * on the smaller phones; the ⬅️ at the top of the column, Sound under it and OK low. The ten
 * places hide: there is nothing to count while choosing.
 */
@Composable
private fun PickerSideways(
    state: NotesRound,
    back: @Composable () -> Unit,
    onTogglePracticeNote: (Int) -> Unit,
    onToggleSound: () -> Unit,
    onChosen: () -> Unit,
    flown: Set<Int>,
) {
    SidewaysPage(
        column = {
            back()
            SoundTile(soundOn = state.soundOn, onToggleSound = onToggleSound)
            SidewaysOk(onChosen)
        },
    ) { page ->
        Stage(modifier = page, verticalArrangement = Arrangement.Center) {
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                val keyWidth = minOf(SidewaysKeyWidth, (maxWidth - SidewaysKeyGap * 6) / 7)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SidewaysPickerTitle(stringResource(R.string.choose_notes_title), BACKPACK_EMOJI)
                    NoteRows(
                        selected = state.practiceNotes,
                        onToggle = onTogglePracticeNote,
                        progress = state.progress,
                        keyWidth = keyWidth,
                        keyHeight = SidewaysKeyHeight,
                        gap = SidewaysKeyGap,
                        flown = flown,
                    )
                }
            }
        }
    }
}

/** The picker's keys on a phone on its side: bigger than upright's, and narrower where the card is. */
private val SidewaysKeyWidth = 78.dp
private val SidewaysKeyHeight = 62.dp
private val SidewaysKeyGap = 10.dp

/**
 * The trophy beside the headline, and under the headline the keys of the notes asked, large, all in the
 * card and still no numbers; the ⬅️ over Pick over Again in the column. The trophy is sized from the
 * card's width, so the narrowest phone still holds it, and from dp, so large text does not grow it out of
 * the card; the keys take the size the room beside the trophy gives them ([summaryKeySize]). Nothing
 * scrolls: the headline is measured last and shrinks to the height the keys leave, and two rows of keys
 * close the gaps. Since 2026-11-10 the card holds no row of stars and no tiles, as upright ([RoundSummary]).
 */
@Composable
private fun SummarySideways(state: NotesRound, summary: SummaryOf, back: @Composable () -> Unit, onChoose: () -> Unit, onPlayAgain: () -> Unit) {
    SidewaysPage(
        column = {
            back()
            SidewaysPickButton(state.practiceNotes, state.progress, onChoose)
            SidewaysAgain(onPlayAgain)
        },
    ) { page ->
        Stage(modifier = page, verticalArrangement = Arrangement.Center) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                // The keys take the room beside the trophy, so the headline's column fills it.
                SidewaysSummary(
                    summary.score, summary.of, card = maxWidth, headlineFloor = WordFloor, fills = true,
                    gap = if (summaryRows(summary.asked) > 1) SummaryGapTwoRows else SummaryGap,
                ) {
                    SummaryKeys(summary, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/**
 * The middle of a summary's card on a phone on its side, the notes games' and the scales game's: the trophy beside the
 * headline, and under the headline the round's [reward] (the keys of the notes asked; the key's sticker), [gap] apart. The
 * trophy is sized from the [card]'s width, so the narrowest phone still holds it, and in dp, so large text does not grow it
 * out of the card; a perfect round hops higher, as upright (the sparkles beside it are upright's alone). The headline is
 * weighted, so it is measured after the reward and its autoSize fits the height that leaves, down to [headlineFloor], a size in dp. Where
 * the column [fills], it takes the room beside the trophy (the keys need it); where not, it is as wide as its words, so the
 * trophy and the column stand together in the middle of the card.
 */
@Composable
internal fun SidewaysSummary(
    score: Int,
    of: Int,
    card: Dp,
    headlineFloor: Dp,
    fills: Boolean,
    gap: Dp,
    reward: @Composable () -> Unit,
) {
    val trophy = (card * 0.2f).coerceIn(TrophyMin, TrophyMax)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (card < 500.dp) 16.dp else 26.dp),
    ) {
        Trophy(score, of, fontSize = with(LocalDensity.current) { trophy.toSp().value.toInt() })
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
            modifier = if (fills) Modifier.weight(1f) else Modifier,
        ) {
            Text(
                text = stringResource(headlineFor(score, of)),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 32.sp, lineHeight = 1.2.em),
                textAlign = TextAlign.Center,
                maxLines = 2,
                autoSize = shrinkTo(headlineFloor, 32.sp),
                modifier = (if (fills) Modifier.fillMaxWidth() else Modifier).weight(1f, fill = false),
            )
            reward()
        }
    }
}

/**
 * OK low in a picker's column ([onChosen]): it closes the notes' picker, and on the scales game's Pick goes from a page to the four
 * pictures and from them out of Pick. The scales game's hands it the [modifier] that holds its level's touches back for a double tap's time.
 */
@Composable
internal fun SidewaysOk(onChosen: () -> Unit, modifier: Modifier = Modifier) =
    SidewaysActionButton(icon = AppIcons.Done, text = stringResource(R.string.choose_notes_done), color = ActionGo, onClick = onChosen, modifier = modifier)

/** Again low in a summary's column, the notes games' and the scales game's. */
@Composable
internal fun SidewaysAgain(onPlayAgain: () -> Unit) =
    SidewaysActionButton(icon = AppIcons.Again, text = stringResource(R.string.play_again), color = ActionGo, onClick = onPlayAgain)

/**
 * A picker's title in its card on a phone on its side, the notes' and the scales' alike (one look since 2026-12-19: the notes'
 * backpack was 32 sp and its words' floor `WordFloor` until then): its [emoji], a picture of [PickerTitleEmoji] in dp, so large
 * text does not grow it, and the [title]'s words in one line that shrinks to the room the picture leaves, to [PickerTitleFloor]
 * at the least, so that at the largest text it does not wrap and take the rows' height.
 */
@Composable
internal fun SidewaysPickerTitle(title: String, emoji: String, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Emoji(emoji, size = PickerTitleEmoji, modifier = Modifier.testTag(PICKER_TITLE_EMOJI_TAG))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, lineHeight = 1.2.em),
            maxLines = 1,
            autoSize = shrinkTo(PickerTitleFloor, 28.sp),
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

/** The picture before a picker's title on its side (the notes' 🎒, the scales' 🎒 or a page's own), and its tag for the tests. */
private val PickerTitleEmoji = 30.dp
internal const val PICKER_TITLE_EMOJI_TAG = "picker_title_emoji"

private val TrophyMin = 72.dp
private val TrophyMax = 130.dp
/** The room between the headline and the keys; two rows of keys bring it to 10, so the headline keeps more of a 360 dp tall card. */
private val SummaryGap = 16.dp
private val SummaryGapTwoRows = 10.dp
