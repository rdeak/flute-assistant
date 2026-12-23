// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.listen.MicAccess
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.tour.TourKind
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.LineLook
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.MicrophonePage
import hr.bertlab.fluteassistant.ui.common.NoteBubble
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SPEAKER_EMOJI
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.Stage
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabGap
import hr.bertlab.fluteassistant.ui.common.TabLine
import hr.bertlab.fluteassistant.ui.common.TabPadding
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.fitOrScroll
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteName
import hr.bertlab.fluteassistant.ui.common.rememberMicrophonePermission
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.common.tintOf
import hr.bertlab.fluteassistant.ui.common.tourTarget
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill

/**
 * Stateful entry point: wires the ViewModel to the stateless [NotesContent] and tells it when the
 * screen goes away, the tab left or the app put away ([NotesViewModel.stopSound]): what sounds stops (the tuner's
 * microphone would hear it), a phrase cut while it played back as an answer's feedback moves on, and one cut while being
 * heard plays again when the screen comes back. [NotesContent] asks for a Hear phrase as it comes on
 * screen, and again as the app comes back (the ViewModel plays each once), so nothing sounds while the tab or the app is
 * away or the picker is open.
 *
 * Hold ([hold], since 2026-11-28) and the scales game ([scales], since 2026-12-03) listen: while one of them is the game
 * the view model learns what the phone says of the microphone as the screen shows and on every start of it (a grant made
 * in Settings meanwhile; one word for both games), and the microphone is open only while the balloon, or the scales
 * staff, is on screen (the view model's own word for each, which [NotesContent] reports) with the permission
 * ([microphone], the phone's one word for both games) and the screen started.
 */
@Composable
fun NotesScreen(
    state: NotesRound,
    hold: HoldUiState,
    scales: ScaleUiState,
    microphone: MicAccess,
    viewModel: NotesViewModel,
    modifier: Modifier = Modifier,
    tourStop: TourStop? = null,
    onTourDone: (TourStop) -> Unit = {},
) {
    // The screen went away: the tab was left, or the app put away (Home, another app over it; since 2026-12-22, when only
    // leaving the tab said so and Hear's phrase played on over the phone's home screen).
    LifecycleStartEffect(Unit) {
        onStopOrDispose { viewModel.stopSound() }
    }
    val mic = rememberMicrophonePermission(viewModel::onHoldPermissionAnswer)
    val listens = state.game.listens
    LifecycleStartEffect(listens) {
        if (listens) viewModel.onHoldPermission(mic.isGranted())
        onStopOrDispose { }
    }
    // One effect for both listening games, keyed on the phone's word alone: a balloon or a scales staff coming on screen
    // opens the microphone in the view model (`onHoldOnScreen`, `onScaleOnScreen`), and an effect keyed on that too would
    // close that microphone and open a second one at once. This one opens it as the app comes back or the phone says yes,
    // and closes it as the app goes away; the view model asks the rest (the game, its picture on screen, the round's end).
    LifecycleStartEffect(microphone.granted) {
        viewModel.startListening()
        onStopOrDispose { viewModel.stopListening() }
    }
    // The microphone card's tap ends the tour. What a stop lights can go by itself too, and the stop with it: a round goes on under
    // its line's and may end there, and the microphone may be allowed in the phone's settings meanwhile.
    val tourDone by rememberUpdatedState(onTourDone)
    val gone = when (tourStop) {
        TourStop.GAME_LINE -> notesTourKind(state, hold, scales, microphone) != TourKind.GAME
        TourStop.LET_ME_HEAR -> microphone.granted
        else -> false
    }
    LaunchedEffect(gone, tourStop) { if (gone && tourStop != null) tourDone(tourStop) }
    val actions = remember(viewModel, mic) {
        NotesActions(
            onNoteTapped = viewModel::onNoteTapped,
            onPlayAgain = viewModel::resetRound,
            onTogglePracticeNote = viewModel::togglePracticeNote,
            onToggleSound = viewModel::toggleSound,
            onOpenGame = { game ->
                // What the phone says first, so a listening game's first frame is its question or the card, not the card for a frame.
                if (game.listens) viewModel.onHoldPermission(mic.isGranted())
                viewModel.openGame(game)
            },
            onCloseGame = viewModel::closeGame,
            onHearAgain = viewModel::hearAgain,
            onPhraseShown = viewModel::onPhraseShown,
            onRequestMicrophone = {
                tourDone(TourStop.LET_ME_HEAR)
                mic.request()
            },
            onOpenSettings = {
                tourDone(TourStop.LET_ME_HEAR)
                mic.openSettings()
            },
            onMicrophoneNotNow = viewModel::onHoldNotNow,
            onHoldOnScreen = viewModel::onHoldOnScreen,
            onScaleOnScreen = viewModel::onScaleOnScreen,
            onOpenScalePage = viewModel::openScalePage,
            onPlayScale = viewModel::playScale,
            onChooseScaleForm = viewModel::chooseScaleForm,
            onScaleBack = viewModel::scaleBack,
            onScaleFurther = viewModel::scaleFurther,
        )
    }
    NotesContent(state = state, actions = actions, modifier = modifier, hold = hold, scales = scales, microphone = microphone, tour = tourStop != null)
}

/**
 * Everything the notes tab can ask for, as one object, so [NotesContent] takes its state and this.
 * Each action defaults to doing nothing, so a test names only the ones it looks at.
 */
class NotesActions(
    /** A place on the staff was tapped: the note there. */
    val onNoteTapped: (Int) -> Unit = {},
    /** Again, on the round's summary. */
    val onPlayAgain: () -> Unit = {},
    /** A note of the picker, and its Sound switch. */
    val onTogglePracticeNote: (Int) -> Unit = {},
    val onToggleSound: () -> Unit = {},
    /**
     * A game was chosen (a tile of the grid) and opens with a fresh round, even the one open before; and the way back
     * to the grid, with `via` for the log: `back_key` (the on-screen ⬅️), `back_button` (the phone's Back) or `not_now`
     * (Hold's microphone card).
     */
    val onOpenGame: (NotesGame) -> Unit = {},
    val onCloseGame: (String) -> Unit = {},
    /** Hear's speaker bubble. */
    val onHearAgain: () -> Unit = {},
    /** A Hear phrase came on screen and wants playing (the view model plays each once). */
    val onPhraseShown: () -> Unit = {},
    /** Hold's microphone card: Yes, Settings (given to the card only once the phone will not ask again) and Not now. */
    val onRequestMicrophone: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onMicrophoneNotNow: () -> Unit = {},
    /** Hold's balloon came on screen (true) or left it, for the picker, the summary, the microphone card or the grid (false). */
    val onHoldOnScreen: (Boolean) -> Unit = {},
    /** The scales game's staff came on screen (true) or left it, for the stickers, the summary, the microphone card or the grid (false). */
    val onScaleOnScreen: (Boolean) -> Unit = {},
    /**
     * The scales game's steps (since 2026-12-22): one of its four pictures was tapped, a sticker (its round starts), a chip of Minor as,
     * and one step back, with `via` for the log as [onCloseGame] has it.
     */
    val onOpenScalePage: (ScaleKind) -> Unit = {},
    val onPlayScale: (ScaleItem) -> Unit = {},
    val onChooseScaleForm: (Mode) -> Unit = {},
    val onScaleBack: (String) -> Unit = {},
    /** The scales game's name button (2026-12-04): the thing of the round one step further, and the round afresh on it. */
    val onScaleFurther: () -> Unit = {},
)

/** Which of the tab's three screens is up. The picker is opened over either of the others and wins. */
internal enum class NotesView { QUESTION, PICKER, SUMMARY }

/**
 * The notes tab: the grid of games ([GameGrid]) while no game is open ([NotesRound.gameOpen], which every visit starts
 * with), and the open game ([OpenGame]) once a tile has opened one. A tile opens a game with a fresh round
 * ([NotesActions.onOpenGame]); the round ⬅️ beside the line and the phone's Back go back to the grid
 * ([NotesActions.onCloseGame]). The pills are gone (2026-12-03): the game has the room they took. [hold] and [scales]
 * are the listening games' own states, beside the tab's round; with no [scales] an open scales game shows Find's question
 * (a test that names no state for it). [microphone] is what the phone says of the microphone, for both listening games:
 * allowed where none is said (a test that names none), and the microphone card in a listening game's place where it is not.
 */
@Composable
fun NotesContent(
    state: NotesRound,
    actions: NotesActions,
    modifier: Modifier = Modifier,
    hold: HoldUiState? = null,
    scales: ScaleUiState? = null,
    microphone: MicAccess = MicAccess(granted = true),
    tour: Boolean = false,
) {
    // The open game's picker: whether it is open (`OpenGame`; the scales game has none, and its step is its state's). Saved, so a
    // screen built anew (the language switch) keeps the picker open; and kept here, above the grid's branch, where a saved
    // value is read as soon as the screen is back. Inside the game (until 2026-12-22) one waited unread while the app came
    // back on the grid, as it does in a new process, whose view model opens no game: the next tile opened its game on the picker.
    val choosingNotes = rememberSaveable { mutableStateOf(false) }
    // The tour is of the game, so the picker closes as it begins, in the same frame.
    if (tour) choosingNotes.value = false
    // The grid replaces the game, which then leaves the composition: its Hold balloon's `onHoldOnScreen(false)` goes with it
    // (`OpenGame`'s DisposableEffect), so the grid never opens the microphone, shows Hold's card or asks for a phrase, and
    // the picker's open state does not outlive the game: the grid closes it.
    if (!state.gameOpen) {
        SideEffect { choosingNotes.value = false }
        GameGrid(games = NotesGame.entries, onOpen = actions.onOpenGame, modifier = modifier)
    } else {
        OpenGame(state, actions, modifier, hold, scales, microphone, choosingNotes)
    }
}

/**
 * An open game, top to bottom: the back row (the round ⬅️ key and, while a note is asked for, the feedback line, [FeedbackLine],
 * or Hold's, in the room beside it), then one hero row (the streak's flames, the note to find in its letter's color or,
 * in Hear, the speaker bubble that plays the phrase again, and the "Pick" button that opens the note picker; the headline
 * once the round is over; "Which notes?" while choosing), then the stage with the staff, or the round summary, or the
 * picker, whose own big OK button closes it (the Pick button hides meanwhile; the ⬅️ and the phone's Back close it too),
 * and at the bottom the round's stars. The ⬅️ stands in the same place on all three screens. No pills (2026-12-03):
 * the grid chooses the game.
 * Choosing notes pauses the question in place; it comes back untouched. [NotesActions.onPhraseShown] asks for
 * Hear's phrase to be played while the staff is on screen: as a new phrase comes, and as the picker
 * closes over one drawn under it.
 *
 * The scales game (2026-12-03, `ScalesScreen.kt`) has three steps since 2026-12-22 (spec `2026-12-22-scales-tap-to-play-design.md`), which
 * its state says ([ScaleUiState]): four pictures straight on the page under the title "🎒 What shall we play?" beside the ⬅️
 * ([ScaleKindTiles]); the stickers of the picture she tapped in the card, under its emoji and word ([ScaleStickers]); and the round of the
 * sticker she tapped, which takes the other games' places: its line beside the ⬅️, the scale's name in the hero row (the wanted note's
 * fingering after a second miss), its running staff as the card and its dots under it, and as the summary the trophy, the thing's sticker
 * and Again. It has no Pick button. The ⬅️ and the phone's Back go one step back ([NotesActions.onScaleBack]). On a phone on its side
 * [NotesSideways] hands the steps to `ScalesSideways.kt`.
 */
@Composable
private fun OpenGame(
    state: NotesRound,
    actions: NotesActions,
    modifier: Modifier,
    hold: HoldUiState?,
    scales: ScaleUiState?,
    microphone: MicAccess,
    picking: MutableState<Boolean>,
) {
    // Hold's round, while Hold is the game: its own state, beside the tab's round, which keeps the notes and the book.
    val holding = hold?.takeIf { state.game == NotesGame.HOLD }
    // The scales game's round, while it is the game: its own state, beside the tab's round, which the summary and the picker's
    // notes (Find's) are none of.
    val scaling = scales?.takeIf { state.game == NotesGame.SCALES }
    // The notes that keep their balloon, on every game's keys: it is one picker and one book.
    val flown = hold?.round?.flown.orEmpty()
    val summary = holding?.round?.summary(state.progress) ?: state.summary(flown)
    // Kept above the branch, so the picker stays open when the phone turns; it is the game's, so it closes with it
    // (`NotesContent` keeps it, and its grid closes it).
    var choosingNotes by picking
    val openPick = { choosingNotes = true }
    val closePick = { choosingNotes = false }
    // The scales game's step: its pictures and its stickers (`page`) stand before a round, in the picker's place.
    val choosingScale = scaling != null && !scaling.playing
    val page = scaling?.page?.takeIf { choosingScale }
    // One step back, from the ⬅️ or the phone's Back: the scales game's own steps, the other games' to the grid.
    val stepBack: (String) -> Unit = if (scaling != null) actions.onScaleBack else actions.onCloseGame
    // Without the microphone the game's card takes the whole tab, upright and on its side: no back row, and its own Back. The scales
    // game asks as a sticker is tapped, not before.
    val cardShown = (holding != null || (scaling != null && !choosingScale)) && !microphone.granted
    // Each of the scales game's steps takes no touch for a double tap's time after it comes up, but on its ⬅️: the pictures and the
    // stickers come up under the finger that opened them, and a sticker's second tap would hit what stands there in the round, the name
    // button among it, which would save another range. A wait is its step's, above both layouts, so a turn, Again and the name button
    // start none.
    val guard = if (scaling != null) key(choosingScale, page) { Modifier.seesNoTouchForADoubleTap() } else Modifier

    // The phone's Back on the picker closes it as its OK does; otherwise it goes one step back, in most games to the grid (never over
    // the microphone card, whose own handler says Not now). The two are never on at once, so the order they were added in decides
    // nothing. On the grid there is no handler: Back is the phone's.
    BackHandler(enabled = choosingNotes) { closePick() }
    BackHandler(enabled = !choosingNotes && !cardShown) { stepBack("back_button") }

    // A phrase plays as it comes on screen, never under the picker: a note switched there draws one the
    // child cannot see, and it plays when OK closes the picker. Above the branch too, so a turn neither asks again nor loses
    // the ask; the ViewModel plays each phrase once, so asking again for one already heard plays nothing. On screen is a
    // started screen (since 2026-12-22): the app coming back asks again, for the phrase that being put away cut, and a
    // phrase that comes while the app is away (the answered one cut there moves the round on) is asked for only then.
    LifecycleStartEffect(state.phraseId, state.game, choosingNotes) {
        if (!choosingNotes) actions.onPhraseShown()
        onStopOrDispose { }
    }

    // Which of the three screens is up, said once for both layouts: the picker wins over the summary.
    val view = when {
        choosingNotes || choosingScale -> NotesView.PICKER
        // The scales summary comes a green second after the last note ([ScaleUiState.summaryUp]): the line says "That's it!" first.
        scaling != null -> if (scaling.summaryUp) NotesView.SUMMARY else NotesView.QUESTION
        holding?.round?.roundOver ?: state.roundOver -> NotesView.SUMMARY
        else -> NotesView.QUESTION
    }

    // A listening game's picture, Hold's balloon or the scales staff, is on screen only as the question, with the microphone
    // allowed: the view model's microphone is open for it and closed under the picker, on the summary, under the card, on the
    // grid and with the tab left. Not under the card, so the phone's yes comes first and the picture after it, and the
    // microphone opens once (a balloon that counted as on screen under the card had it opened, closed and opened again
    // when the yes and the balloon came in one pass). Above the card and the sideways branch, and the same upright and on
    // its side, so a turn neither closes nor opens the microphone: each report is keyed on its boolean alone and `OpenGame`
    // stays in the composition. Leaving the game for the grid disposes them, and the microphone closes with the picture.
    val pictureShown = view == NotesView.QUESTION && !cardShown
    ReportShown(holding != null && pictureShown, actions.onHoldOnScreen)
    ReportShown(scaling != null && pictureShown, actions.onScaleOnScreen)

    if (cardShown) {
        // Without the microphone, the tuner's card in the tab's place, as the flute hosts it, Hold's and the scales game's both: its
        // Not now, which the phone's Back is too, goes to the grid from Hold and to the stickers from the scales game (the game's Back
        // handler stays off while the card is up). The one game screen without the ⬅️.
        MicrophonePage(microphone.blocked, actions.onRequestMicrophone, actions.onOpenSettings, actions.onMicrophoneNotNow, modifier.then(guard))
        return
    }

    // The ⬅️, for both layouts, one key that a screen reader hears named by where it goes: the notes picker's closes it as its OK does,
    // the scales game's goes a step back, elsewhere to the grid.
    val back: @Composable () -> Unit = {
        GameBackKey(
            name = when {
                choosingNotes -> R.string.back_to_game
                scaling?.playing == true -> R.string.back_to_stickers
                page != null -> R.string.back_to_pictures
                else -> R.string.back_to_games
            },
            onBack = if (choosingNotes) closePick else ({ stepBack("back_key") }),
        )
    }

    // A phone on its side has its own layout ([NotesSideways]): the same screens, arranged for the width.
    if (LocalSideways.current) {
        NotesSideways(
            state = state,
            view = view,
            onChoose = openPick,
            onChosen = closePick,
            back = back,
            actions = actions,
            modifier = modifier,
            summary = summary,
            flown = flown,
            hold = holding,
            scales = scaling,
            guard = guard,
        )
        return
    }

    // The place under the child's finger while they slide, before they let go: the staff draws it, the
    // feedback line names it and the speaker bubble waits for it (a finger on the staff is answering).
    var placing by remember { mutableStateOf<Int?>(null) }

    // The staff takes whatever height is left, so the tab fits an ordinary phone without
    // scrolling; only a short screen (or large text) scrolls, keeping the places big enough.
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fitOrScroll(fits = maxHeight >= NotesMinHeight, minHeight = NotesMinHeight)
                .padding(TabPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TabGap),
        ) {
            // What to do, in the room beside the ⬅️, while a note is asked for (since 2026-11-18, the user: "move ... below
            // buttons find and hear"; it stood under the staff): every tab keeps one order, the words first, the buttons
            // under them, the content last. The picker and the summary have no such line, and the ⬅️ stays where it is. The scales game's
            // four pictures have their title there, so the tiles take the hero row's room as well.
            BackRow(back) {
                if (choosingScale && page == null) {
                    val (emoji, words) = emojiAndWords(stringResource(R.string.scales_pick_title))
                    PickerTitle(words, emoji, Modifier.testTag("scales_title"))
                } else if (view == NotesView.QUESTION) {
                    when {
                        scaling != null -> ScalesLine(scaling)
                        holding != null -> HoldLineText(holding)
                        else -> FeedbackLine(state = state, placing = placing)
                    }
                }
            }
            if (choosingScale && page == null) {
                ScaleKindTiles(actions.onOpenScalePage, Modifier.fillMaxWidth().weight(1f).then(guard))
                return@Column
            }
            // The hero row, [HeroRowHeight] tall on all three screens: the picker's title alone while choosing, the headline
            // once the round is over, and the game's own row while a note is asked for. Pick is the notes' button at the row's end;
            // the scales game has none.
            val pick: @Composable () -> Unit = { PickButton(state.practiceNotes, state.progress, openPick) }
            when (view) {
                NotesView.PICKER -> if (page != null) {
                    val (emoji, words) = emojiAndWords(stringResource(scaleKindRes(page)))
                    PickerTitleRow(emoji, words)
                } else {
                    PickerTitleRow(BACKPACK_EMOJI, stringResource(R.string.choose_notes_title))
                }
                NotesView.SUMMARY -> if (scaling != null) {
                    SummaryHeroRow(scaling.round.score, scaling.round.notes.size, pick = null)
                } else {
                    SummaryHeroRow(summary.score, summary.of, pick)
                }
                NotesView.QUESTION -> when {
                    scaling != null -> ScalesHeroRow(scaling, actions.onScaleFurther, guard)
                    holding != null -> HoldHeroRow(holding, pick)
                    else -> QuestionHeroRow(state, placing, actions.onHearAgain, pick)
                }
            }
            Stage(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("notes_stage"),
                // Hold's picture keeps its own room over the balloon and under its knot (the mockups' card), and the scales staff
                // its own margins (10 dp, as the drawing's): the card holding it is padded 0, which is what four notes at 360 dp need.
                // The stickers' page pads itself (its height is counted to the dp).
                padding = if ((scaling != null && view != NotesView.SUMMARY) || (holding != null && view == NotesView.QUESTION)) 0.dp else StagePadding,
            ) {
                // Whatever the card holds takes the card.
                val whole = Modifier.fillMaxWidth().weight(1f)
                when (view) {
                    NotesView.PICKER -> if (scaling != null && page != null) {
                        // In the card's inside, as on its side: the outline takes no room of its own.
                        ScaleStickers(
                            page, scaling.choice.form, scaling.progress, actions.onPlayScale, actions.onChooseScaleForm,
                            whole.padding(OutlineWidth).then(guard),
                        )
                    } else {
                        PracticeNotePicker(
                            selected = state.practiceNotes,
                            onToggle = actions.onTogglePracticeNote,
                            progress = state.progress,
                            soundOn = state.soundOn,
                            onToggleSound = actions.onToggleSound,
                            onDone = closePick,
                            modifier = whole,
                            flown = flown,
                        )
                    }
                    NotesView.SUMMARY -> if (scaling != null) {
                        ScalesSummary(
                            scales = scaling,
                            onPlayAgain = actions.onPlayAgain,
                            modifier = whole,
                        )
                    } else {
                        RoundSummary(
                            state = summary,
                            onPlayAgain = actions.onPlayAgain,
                            modifier = whole,
                        )
                    }
                    NotesView.QUESTION -> if (scaling != null) {
                        ScaleStaff(scaling, whole)
                    } else if (holding != null) {
                        BoxWithConstraints(whole) {
                            HoldStage(
                                round = holding.round,
                                scale = HoldGeometry.uprightScale(maxWidth.value, maxHeight.value),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("hold_stage"),
                            )
                        }
                    } else {
                        Question(
                            state = state,
                            placing = placing,
                            onPlacingChange = { placing = it },
                            onNoteTapped = actions.onNoteTapped,
                        )
                    }
                }
            }
            // The round's stars last, under whatever is on screen: how far the round has come and
            // how many notes are left, read after the answer rather than before it.
            if (scaling != null) {
                // Not under the stickers, whose the room is. Their room is measured where they
                // stand, the column's width in pixels as the layout has it: the screen's width less the padding in dp is not that where
                // a dp is not a whole number of pixels, and a row as wide as that room was past the node it was cut to.
                if (view != NotesView.PICKER) {
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        ScaleDots(scaling.round, room = maxWidth)
                    }
                }
            } else if (holding != null) {
                BalloonRow(flights = holding.round.flights, roundOver = holding.round.roundOver)
            } else {
                RoundProgress(results = state.results, roundOver = state.roundOver)
            }
        }
    }
}

/**
 * Tells [report] whether a game's picture is [shown], as that changes, and that it is not once the game leaves the composition
 * (the grid replaced it): Hold's balloon and the scales staff, whose microphones are open only while they are on screen.
 */
@Composable
private fun ReportShown(shown: Boolean, report: (Boolean) -> Unit) {
    LaunchedEffect(shown) { report(shown) }
    DisposableEffect(Unit) {
        onDispose { report(false) }
    }
}

/**
 * The row at the head of every game screen upright, [BackRowHeight] tall: the round ⬅️ key ([back], a [GameBackKey]) at its start and
 * the one line of words ([words]) in the room beside it, centered on the key's middle, which only a note being asked for has (and the
 * scales game's four pictures, their title).
 * The key never moves between the question, the picker and the summary. In place of the game pills' 64 dp and 5 under them
 * and the line's 40, with the gap between (spec `2026-12-03-notes-game-grid-design.md`).
 */
@Composable
private fun BackRow(back: @Composable () -> Unit, words: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BackRowGap),
        modifier = Modifier
            .fillMaxWidth()
            .height(BackRowHeight),
    ) {
        back()
        // The words' room is the row's whole height, so a line shorter than the key stands level with its middle.
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) { words() }
    }
}

/**
 * The round ⬅️ key of every game screen, [BackKeySize] across (a `ChunkyButton`): upright at the start of the [BackRow], on
 * its side at the head of the right column (`NotesSideways`), so one key in both. What it does is [onBack], and a screen reader hears
 * [name], where that goes: "Back to the games", from the notes picker "Back to the game" and in the scales game (since 2026-12-22) from a
 * round "Back to the stickers" and from the stickers "Back to the pictures".
 */
@Composable
internal fun GameBackKey(@StringRes name: Int, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(name)
    ChunkyButton(
        onClick = onBack,
        shape = CircleShape,
        modifier = modifier
            .size(BackKeySize)
            .semantics { contentDescription = description },
    ) {
        // A picture, in dp as the tab's other emoji.
        Emoji(BACK_EMOJI, size = BackEmojiSize)
    }
}

/** The back row's height, the ⬅️'s size and its air from the line; the emoji is a picture of [BackEmojiSize] dp. */
internal val BackRowHeight = 48.dp
private val BackKeySize = 48.dp
private val BackRowGap = 10.dp
private val BackEmojiSize = 24.dp

private const val BACK_EMOJI = "\u2B05\uFE0F" // left arrow, as an emoji

/**
 * Below this height the tab scrolls, so the staff's places never shrink under a finger's width. Measured from the summary,
 * the tightest of the three screens: with the back row (48 dp) where the pills (64 dp and 5 under them) and the line (40)
 * and the gap between them stood, a game's card is as tall at 602 dp as the summary's was at the old 623 (352 dp inside),
 * on the question and the picker too, so the smallest place at the minimum is more than it was (the old
 * 623 dp followed the 560 before the pills came).
 */
private val NotesMinHeight = 602.dp

internal val HeroRowHeight = 76.dp
private val HeroSideWidth = 116.dp

/** The smallest a picker's title gets, in dp: 14 sp at the normal text size, and not doubled at the largest (`ui/CLAUDE.md`). */
internal val PickerTitleFloor = 14.dp

/**
 * A title written as its emoji, a space and its words ("🎒 What shall we play?", "🪜 Scales"; 2026-12-04): the emoji, which a title row
 * draws as a picture in dp so large text does not grow it, and the words, which a screen reader hears.
 */
internal fun emojiAndWords(title: String): Pair<String, String> = title.substringBefore(' ') to title.substringAfter(' ')

/** The floor of the Pick word, in dp as a floor in sp doubles at the largest text size. */
private val PickWordFloor = 8.dp

/** Pick's room at its sides for the beads, the backpack's and the word's room from the sides, the backpack's size and its gap to the word. */
private val PickSide = 6.dp
private val PickWordSide = 9.dp
private val PickBackpack = 20.dp
private val PickWordGap = 4.dp

/** Pick's backpack: a picture in dp ([PickBackpack]), its text box held to the picture (the box is wider than the picture and stood over its own room). */
@Composable
private fun PickBackpackPicture() =
    Emoji(BACKPACK_EMOJI, size = PickBackpack, modifier = Modifier.testTag("pick_backpack").width(PickBackpack).wrapContentWidth(unbounded = true))

/** The most the Pick word is tall: past it a short word, which has the width to grow, pushes the dots into the outline. */
private val PickWordHeight = 36.dp

/**
 * The least the summary's headline shrinks to, so the longest one stays whole beside Pick at twice the text on a
 * 360 dp phone: "💪 Keep practicing!" needs a font of at most about 22.7 dp in its 204 dp there (18 sp cut it on a 411 dp phone,
 * 16 on a 360 dp one). A cut word is worse than a small one. In dp since 2026-12-03, as a word's floor is (`ui/CLAUDE.md`:
 * a floor in sp doubles at the largest text): 11 dp is 11 sp at the normal text size and the same at every other, where it was
 * 11 sp, 22 dp at twice the text. The headline still takes the largest size that fits, so what shows at twice the text is
 * the 22.7 dp it fits at, and only a word that needs less is smaller than it was.
 */
internal val HeadlineFloor = 11.dp

/**
 * The row above the stage while a note is asked for in Find or Hear, [HeroRowHeight] tall as on every screen: the streak's
 * flames at the start (one per note found first time in a row, up to [MAX_FLAMES], nothing at zero), the note in its
 * letter's color in the middle (the speaker bubble in Hear, which would give the answer away; it waits while a finger is
 * [placing] a note), and the Pick button ([pick]) at the end with a bead for every chosen letter.
 */
@Composable
private fun QuestionHeroRow(state: NotesRound, placing: Int?, onHearAgain: () -> Unit, pick: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .height(HeroRowHeight),
    ) {
        StreakFlames(state.streak)
        QuestionBubble(state, placing, onHearAgain, size = 68.dp, speaker = 34.dp, noteFont = 36.sp)
        pick()
    }
}

/**
 * The row above the stage while choosing, [HeroRowHeight] tall: the picker's [words] alone ("Which notes?", or the scales game's
 * stickers' word, "Scales") beside its [emoji] (the backpack, or the kind's), in the middle,
 * one line that shrinks to fit, so that large text neither wraps nor outgrows the row.
 */
@Composable
private fun PickerTitleRow(emoji: String, words: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(HeroRowHeight)
            .testTag("picker_title_row"),
    ) {
        // The emoji is a picture, in dp like the Pick button's backpack; the title is the row's words.
        Emoji(emoji, size = 32.dp)
        Text(
            text = words,
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp),
            maxLines = 1,
            autoSize = shrinkTo(PickerTitleFloor, 30.sp),
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

/**
 * The hero row of a finished round, [HeroRowHeight] tall: the headline ([score] of [of], [headlineFor]) in the room [pick] leaves,
 * one line that shrinks to [HeadlineFloor] before it is cut, and the Pick button at the end. Find's, Hear's and Hold's summary
 * and the scales game's have it; the scales game's with no [pick] (null), so the headline has the row and stands in
 * its middle (2026-12-08: at the row's start it left the row's end empty). Beside a Pick it stands at the row's start, as it always has.
 */
@Composable
internal fun SummaryHeroRow(score: Int, of: Int, pick: (@Composable () -> Unit)?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .height(HeroRowHeight),
    ) {
        Text(
            text = stringResource(headlineFor(score, of)),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp),
            maxLines = 1,
            autoSize = shrinkTo(HeadlineFloor, 28.sp),
            textAlign = if (pick == null) TextAlign.Center else TextAlign.Unspecified,
            modifier = Modifier.weight(1f),
        )
        pick?.invoke()
    }
}

/**
 * Hear's stand-in for the note in the hero row (and the sideways panel): a round raised button with a speaker, which plays
 * the phrase again (it would give the answer away to show the note). A [size] dp circle with a
 * [speaker], both pictures that keep their size at large text. [enabled] is false while
 * a finger is placing a note, as that is answering and not asking to hear.
 */
@Composable
internal fun HearAgainBubble(size: Dp, speaker: Dp, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.hear_again)
    ChunkyButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = FluteTheme.colors.raised,
        depth = 6.dp,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = description },
    ) {
        Emoji(SPEAKER_EMOJI, size = speaker)
    }
}

/** Flames shown at most, for the streak on the game screen. */
internal const val MAX_FLAMES = 5
private const val FLAME_EMOJI = "🔥" // fire

@Composable
internal fun StreakFlames(streak: Int, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val description = stringResource(R.string.streak_description, streak)
    val density = LocalDensity.current
    Box(contentAlignment = Alignment.Center, modifier = modifier.width(HeroSideWidth)) {
        if (streak > 0) {
            Text(
                text = FLAME_EMOJI.repeat(streak.coerceAtMost(MAX_FLAMES)),
                // In dp: they are pictures, and five at a larger text size would not fit the pill.
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = with(density) { 17.dp.toSp() },
                    letterSpacing = with(density) { (-2).dp.toSp() },
                ),
                maxLines = 1,
                modifier = Modifier
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(colors.card)
                    .border(OutlineWidth, colors.border, CircleShape)
                    .wrapContentHeight()
                    .padding(horizontal = 12.dp)
                    .clearAndSetSemantics { contentDescription = description },
            )
        }
    }
}

/**
 * "🎒 Pick" over a bead with its letter in the color of each letter among the chosen notes ([LetterDots], sized by
 * [uprightBeadSize]), solid for a letter whose chosen notes are all known ([progress]) and pale otherwise. As on the
 * sideways button,
 * the backpack is in dp, as a picture, and the word keeps clear of the rounded ends and shrinks to fit the
 * rest, so large text neither splits "Odaberi" nor pushes the row off the button ([PickShell]).
 */
@Composable
private fun PickButton(practiceNotes: Set<Int>, progress: NoteProgress, onChoose: () -> Unit) =
    PickShell(R.string.choose_notes, onChoose) {
        LetterDots(practiceNotes, progress, size = uprightBeadSize(letterDotColors(practiceNotes, progress).size))
    }

/**
 * The Pick button upright: "🎒 Pick" and, under it, whatever the game puts there ([beads]): the notes' own, [PickButton]'s, Find's,
 * Hear's and Hold's (the scales game has none). A screen reader hears [name].
 *
 * The backpack and the word stand [PickWordSide] in from the button's sides, the backpack's text box held to its 20 dp picture
 * ([PickBackpack]: the box is wider than the picture and stood over its own room) and [PickWordGap] before the word (2026-12-04: the
 * end of "Odaberi" touched the outline's rounded end on a 360 dp phone, at the text's size and at twice it, the word 6 dp from the
 * side where the curve reaches 7 at its letters' tops). At the text's size the word keeps its size; larger text shrinks it into the
 * room, to [PickWordFloor] at the least.
 */
@Composable
internal fun PickShell(@StringRes name: Int, onChoose: () -> Unit, beads: @Composable () -> Unit) {
    val description = stringResource(name)
    val wordStyle = MaterialTheme.typography.titleMedium
    ChunkyButton(
        onClick = onChoose,
        shape = CircleShape,
        modifier = Modifier
            .padding(bottom = 4.dp)
            .size(width = HeroSideWidth, height = 60.dp)
            .semantics { contentDescription = description },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = PickSide),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PickWordGap),
                modifier = Modifier.padding(horizontal = PickWordSide - PickSide),
            ) {
                PickBackpackPicture()
                Text(
                    stringResource(R.string.pick_notes),
                    style = wordStyle,
                    maxLines = 1,
                    autoSize = shrinkTo(PickWordFloor, wordStyle.fontSize),
                    modifier = Modifier.weight(1f, fill = false).heightIn(max = PickWordHeight),
                )
            }
            beads()
        }
    }
}

/**
 * Upright Pick's bead for [letters] letters: 12 dp, 11 for six and 10 for seven, so the end beads stay inside the
 * button's rounded ends at twice the text, where the word grows and pushes the row down into the curve (the final review
 * of 2026-12-01: seven 12 dp beads ran 3 dp into the outline). The sideways button has its own rule
 * (`SidewaysGeometry.pickDotSize`).
 */
internal fun uprightBeadSize(letters: Int): Dp = when {
    letters >= 7 -> 10.dp
    letters == 6 -> 11.dp
    else -> 12.dp
}

/**
 * The color of each letter among [practiceNotes], lowest first: one dot of the Pick button each, with
 * whether the letter is known, which is when every chosen note of it is ([NoteProgress.isKnown]). C4 and
 * C5 are one letter and one dot.
 */
internal fun letterDotColors(practiceNotes: Set<Int>, progress: NoteProgress): List<Pair<Color, Boolean>> =
    practiceNotes.sorted().groupBy { noteColor(it) }.map { (color, notes) -> color to notes.all(progress::isKnown) }

/**
 * A bead of [size] for each letter among [practiceNotes], [gap] apart, lowest first: what the Pick
 * button says about the chosen notes ([BeadRow]). A bead is the letter's color once every chosen note of it is
 * known ([progress]) and its pale tint before, with its letter in the middle (since 2026-12-01, the
 * user's pick A; spec `2026-12-01-letters-on-balloons-and-beads-design.md`: a color-blind child reads
 * the letter where the colors look alike; dots of 10 dp, 3 apart, before).
 */
@Composable
internal fun LetterDots(
    practiceNotes: Set<Int>,
    progress: NoteProgress,
    modifier: Modifier = Modifier,
    size: Dp = 12.dp,
    gap: Dp = 2.dp,
    labelFloor: Dp = BeadLabelFloor,
) {
    val dots = letterDotColors(practiceNotes, progress)
    val names = practiceNotes.sorted().groupBy { noteColor(it) }.map { (_, notes) -> noteName(notes.first()) }
    BeadRow(
        dots.mapIndexed { index, (color, known) -> Bead(color, names[index], known) }, size = size, gap = gap, modifier = modifier,
        labelFloor = labelFloor,
    )
}

/** One bead of Pick's row: the [color] of its letter, solid once [solid] (what it stands for is known) and its pale tint before, and its [label], one letter. */
private data class Bead(val color: Color, val label: String, val solid: Boolean)

/**
 * The beads of the Pick button, [size] across and [gap] apart, one for each of [beads]. A bead is its letter's color when
 * [Bead.solid] and the pale tint of it when not, with its label in the middle: 2/3 of the bead in dp, so large text cannot
 * push it out, ink on a solid bead and on a tint the picker's keys' color ([labelOn]); a picture, so hidden from a screen
 * reader, which hears the button's name. A label wider than its bead leaves inside the outline ("Sol") shrinks
 * to fit, to [BeadLabelFloor] in dp, and only a label that cannot fit at the floor widens its bead into a pill ([fitBeadLabel]).
 * Tagged `pick_dots`, so a test can find the row, as the button's own semantics swallow it. Its user is the notes game's [LetterDots].
 */
@Composable
private fun BeadRow(beads: List<Bead>, size: Dp, gap: Dp, modifier: Modifier = Modifier, labelFloor: Dp = BeadLabelFloor) {
    val letterStyle = beadLetterStyle(size)
    // One measurer for the row's labels.
    val measurer = rememberTextMeasurer()
    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        modifier = modifier.testTag("pick_dots"),
    ) {
        beads.forEach { bead -> PickBead(bead, size, letterStyle, measurer, labelFloor = labelFloor) }
    }
}

/** The label's style on a bead of [size]: 2/3 of the bead in dp, so large text cannot push it out, its line trimmed to the letters. */
@Composable
private fun beadLetterStyle(size: Dp): TextStyle {
    val letterSize = with(LocalDensity.current) { (size * 2 / 3).toSp() }
    return TextStyle(
        fontSize = letterSize,
        lineHeight = letterSize,
        fontWeight = FontWeight.Black,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
}

/**
 * One of [BeadRow]'s beads, [size] across: [bead]'s color when solid and its pale tint before, its label in [letterStyle] fitted
 * ([fitBeadLabel], by the row's one [measurer]) in ink on a solid bead and on a tint the picker's keys' color ([labelOn]).
 */
@Composable
private fun PickBead(
    bead: Bead,
    size: Dp,
    letterStyle: TextStyle,
    measurer: TextMeasurer,
    labelFloor: Dp = BeadLabelFloor,
) {
    val colors = FluteTheme.colors
    val density = LocalDensity.current
    val ground = if (bead.solid) bead.color else tintOf(bead.color)
    val fit = remember(bead.label, size, letterStyle, density, labelFloor) { fitBeadLabel(bead.label, size, letterStyle, measurer, density, labelFloor) }
    BeadFace(ground, bead.label, if (bead.solid) InkOnFill else labelOn(ground, colors.text), size, fit.style, width = fit.width)
}

/** A bead's label as it is drawn: its [style] (its size fitted) and the bead's [width] ([BeadRow]'s size, or more for a pill). */
private class BeadLabelFit(val style: TextStyle, val width: Dp)

/**
 * How [label] stands on a bead of [size] in [style]: as it is when it fits the room inside the outline ([BeadBorder] and [BeadLabelPad]
 * either side); shrunk to fit ([fittedFont]), to [BeadLabelFloor] at the least, when it does not; and at the floor on a bead widened into a pill, as wide
 * as the label and the same room either side, when even the floor does not fit.
 */
private fun fitBeadLabel(
    label: String,
    size: Dp,
    style: TextStyle,
    measurer: TextMeasurer,
    density: Density,
    labelFloor: Dp = BeadLabelFloor,
): BeadLabelFit = with(density) {
    val room = (size - (BeadBorder + BeadLabelPad) * 2).toPx()
    fun widthAt(sized: TextStyle): Float = measurer.measure(label, sized, maxLines = 1, softWrap = false).size.width.toFloat()
    val full = widthAt(style)
    if (full <= room) return BeadLabelFit(style, size)
    val fontPx = style.fontSize.toPx()
    val floorPx = labelFloor.toPx()
    val fitted = fittedFont(fontPx, full, room)
    if (fitted >= floorPx) {
        val font = fitted.toSp()
        return BeadLabelFit(style.copy(fontSize = font, lineHeight = font), size)
    }
    val floor = floorPx.toSp()
    val atFloor = style.copy(fontSize = floor, lineHeight = floor)
    BeadLabelFit(atFloor, maxOf(size, widthAt(atFloor).toDp() + (BeadBorder + BeadLabelPad) * 2))
}

/**
 * A bead's outline, the room between it and the label, and the least a label shrinks to (in dp, so large text cannot shrink it further;
 * 5 dp where seven beads stand in the 100 dp column on its side, [SidewaysGeometry.pickLabelFloor]).
 */
private val BeadBorder = 1.5.dp
private val BeadLabelPad = 0.5.dp
private val BeadLabelFloor = 6.dp

@Composable
private fun BeadFace(
    ground: Color,
    label: String,
    ink: Color,
    size: Dp,
    letterStyle: TextStyle,
    width: Dp,
) {
    // A bead whose label needs more than its circle is a pill as tall as the bead, its ends half circles.
    val shape = if (width > size) RoundedCornerShape(size / 2) else CircleShape
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = width, height = size)
            .clip(shape)
            .background(ground)
            .border(BeadBorder, FluteTheme.colors.outline, shape),
    ) {
        Text(
            label,
            style = letterStyle,
            color = ink,
            maxLines = 1,
            modifier = Modifier.semantics { hideFromAccessibility() },
        )
    }
}

/**
 * The staff, taking all the height the stage has left, with the streak's burst over it every fifth flame
 * ([StreakBurst]); the note above, in the hero row, is the question itself, and the feedback line is over the hero row
 * (since 2026-11-18). The place under the child's finger ([placing]) is kept by the caller, as the hero row's speaker
 * bubble and the feedback line wait on it too.
 */
@Composable
private fun ColumnScope.Question(
    state: NotesRound,
    placing: Int?,
    onPlacingChange: (Int?) -> Unit,
    onNoteTapped: (Int) -> Unit,
) {
    // The place belongs to the question: were it to leave (a second finger on Pick, the round over)
    // with a finger down, no lift would clear it, and it would come back with the next question.
    DisposableEffect(Unit) {
        onDispose { onPlacingChange(null) }
    }
    StaffWithBurst(state, placing, onPlacingChange, onNoteTapped, Modifier.fillMaxWidth().weight(1f))
}

/** The staff with the streak's burst over it: the burst is drawn in the same box and takes no touch, so the slide goes through to the staff. */
@Composable
internal fun StaffWithBurst(
    state: NotesRound,
    placing: Int?,
    onPlacingChange: (Int?) -> Unit,
    onNoteTapped: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        NoteStaff(
            state = state,
            placing = placing,
            onPlacingChange = onPlacingChange,
            onNoteTapped = onNoteTapped,
            modifier = Modifier.fillMaxSize(),
        )
        StreakBurst(state.streak, Modifier.matchParentSize())
    }
}

/**
 * The question itself, [size] across: the note to find in its letter's color, or in Hear the speaker that plays the
 * phrase again, which waits while a finger is [placing] a note (that is answering, not asking to hear).
 */
@Composable
internal fun QuestionBubble(state: NotesRound, placing: Int?, onHearAgain: () -> Unit, size: Dp, speaker: Dp, noteFont: TextUnit) {
    if (state.hearing) {
        HearAgainBubble(size = size, speaker = speaker, enabled = placing == null, onClick = onHearAgain)
    } else {
        NoteBubble(midi = state.currentMidi, size = size, fontSize = noteFont)
    }
}

/**
 * The line beside the back key (in the panel beside the staff, sideways): "That's it!" bounces in, as
 * "Perfect!" does on the tuner, "Slide, let go" while a finger is down, "Try again" after a
 * miss, and "Listen" while Hear's phrase sounds, over a finger's line and a miss's as the staff
 * takes no answer then. "That's it!" goes first: after a phrase's last note the phrase plays back
 * as the answer's feedback, and the line says so rather than "Listen" (a fresh phrase is not solved).
 * Waiting in Hear, after all of those, it asks "Find the next note" (the slot's ❓ is its symbol; the
 * first child test, 2026-11-09, found the staff said nothing of what to do). Waiting in Find it says
 * "Slide, let go" already, how to answer, before the first touch (since 2026-11-10: it was empty there,
 * the same nothing Hear had). It keeps its [height] always, so nothing jumps. The line shrinks to fit down to
 * [floor], [FeedbackFloor] by default so that the prompt keeps to one line at twice the text on a 360 dp
 * phone, and a caller short of room breaks it between words ([maxLines]), with a [style]
 * of relative line height so that the lines follow the font.
 */
@Composable
internal fun FeedbackLine(
    state: NotesRound,
    placing: Int?,
    modifier: Modifier = Modifier,
    maxFont: TextUnit = 32.sp,
    floor: Dp = FeedbackFloor,
    maxLines: Int = 1,
    height: Dp = FeedbackLineHeight,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
) {
    val feedback = stringResource(
        when {
            state.solved -> R.string.notes_correct
            state.phrasePlaying -> R.string.notes_listening
            placing != null -> R.string.notes_placing
            state.wrongTaps.isNotEmpty() -> R.string.notes_wrong
            state.hearing -> R.string.hear_prompt
            else -> R.string.notes_placing
        },
    )
    // "Try again" again for a second miss: answered by a double-tap, with no finger sliding, the line keeps those words.
    TabLine(
        AnnotatedString(feedback), feedback, bounces = state.solved, modifier = modifier.tourTarget(TourTarget.GAME_LINE), sayAgainFor = state.wrongTaps.size,
        look = LineLook(maxFont, floor, maxLines, height, style),
    )
}

/** The feedback line's reserved height: one line of the 32 sp headline. */
internal val FeedbackLineHeight = 40.dp

/**
 * How small the upright feedback line may shrink to keep to its one line. 11 dp is its own number: [HeadlineFloor] is 11 dp
 * too, and the two floors answer different lines and must not follow each other by value. In dp since 2026-12-03, as a word's
 * floor is (`ui/CLAUDE.md`: a floor in sp doubles at the largest text): it was 11 sp, 22 dp at twice the text, where the line
 * fits at a font of up to about 32 dp (16 sp), so nothing shows differently at the normal text size or at twice the text, and
 * only a line that needs less than 22 dp is smaller than it was (none today). At
 * twice the text on a 360 dp phone "❓ Find the next note" fits only from about 16 sp down (it was 18, and the end of
 * the line was cut); a floor only matters where the text would not fit, so a low one costs nothing where it does. A
 * word cut short is worse than a small one.
 */
private val FeedbackFloor = 11.dp

internal const val BACKPACK_EMOJI = "\uD83C\uDF92" // school backpack

