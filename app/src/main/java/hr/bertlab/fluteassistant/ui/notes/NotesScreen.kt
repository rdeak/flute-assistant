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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.ui.common.AnnouncedLine
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.NoteBubble
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SPEAKER_EMOJI
import hr.bertlab.fluteassistant.ui.common.Stage
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabGap
import hr.bertlab.fluteassistant.ui.common.TabPadding
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.bounce
import hr.bertlab.fluteassistant.ui.common.fitOrScroll
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteName
import hr.bertlab.fluteassistant.ui.common.rememberBounce
import hr.bertlab.fluteassistant.ui.common.rememberMicrophonePermission
import hr.bertlab.fluteassistant.ui.common.tintOf
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill

/**
 * Stateful entry point: wires the ViewModel to the stateless [NotesContent] and tells it when the
 * screen goes away ([NotesViewModel.stopSound]): what sounds stops (the tuner's microphone would hear
 * it), a phrase cut while it played back as an answer's feedback moves on, and one cut while being
 * heard plays again when the screen comes back. [NotesContent] asks for a Hear phrase as it comes on
 * screen (the ViewModel plays each once), so nothing sounds while the tab is away or the picker is open.
 *
 * Hold ([hold], since 2026-11-28) and the scales game ([scales], since 2026-12-03) listen: while one of them is the game
 * the view model learns what the phone says of the microphone as the screen shows and on every start of it (a grant made
 * in Settings meanwhile; one word for both games), and the microphone is open only while the balloon, or the scales
 * staff, is on screen ([HoldUiState.onScreen], [ScaleUiState.onScreen], which [NotesContent] reports) with the permission
 * and the screen started.
 */
@Composable
fun NotesScreen(
    state: NotesRound,
    hold: HoldUiState,
    scales: ScaleUiState,
    viewModel: NotesViewModel,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(Unit) {
        onDispose { viewModel.stopSound() }
    }
    val mic = rememberMicrophonePermission(viewModel::onHoldPermissionAnswer)
    val holding = state.game == NotesGame.HOLD
    val scaling = state.game == NotesGame.SCALES
    LifecycleStartEffect(holding || scaling) {
        if (holding || scaling) viewModel.onHoldPermission(mic.isGranted())
        onStopOrDispose { }
    }
    LifecycleStartEffect(hold.onScreen, hold.permissionGranted) {
        if (hold.onScreen && hold.permissionGranted) viewModel.startHolding()
        onStopOrDispose { viewModel.stopHolding() }
    }
    // Keyed on the phone's word alone: the staff coming on screen opens the microphone in the view model
    // (`onScaleOnScreen`), and an effect keyed on it too would close that microphone and open a second one at once.
    // This one opens it as the app comes back, and the view model asks the rest (the game, the staff, the round's end).
    LifecycleStartEffect(scales.permissionGranted) {
        viewModel.startScaleListening()
        onStopOrDispose { viewModel.stopScaleListening() }
    }
    val actions = remember(viewModel, mic) {
        NotesActions(
            onNoteTapped = viewModel::onNoteTapped,
            onPlayAgain = viewModel::resetRound,
            onTogglePracticeNote = viewModel::togglePracticeNote,
            onToggleSound = viewModel::toggleSound,
            onOpenGame = { game ->
                // What the phone says first, so a listening game's first frame is its question or the card, not the card for a frame.
                if (game == NotesGame.HOLD || game == NotesGame.SCALES) viewModel.onHoldPermission(mic.isGranted())
                viewModel.openGame(game)
            },
            onCloseGame = viewModel::closeGame,
            onHearAgain = viewModel::hearAgain,
            onPhraseShown = viewModel::onPhraseShown,
            onRequestMicrophone = mic.request,
            onOpenSettings = mic.openSettings,
            onMicrophoneNotNow = viewModel::onHoldNotNow,
            onHoldOnScreen = viewModel::onHoldOnScreen,
            onScaleOnScreen = viewModel::onScaleOnScreen,
            onToggleScaleKey = viewModel::toggleScaleKey,
            onToggleScalePlay = viewModel::toggleScalePlay,
            onToggleScaleForm = viewModel::toggleScaleForm,
            onChooseScaleSpan = viewModel::chooseScaleSpan,
        )
    }
    NotesContent(state = state, actions = actions, modifier = modifier, hold = hold, scales = scales)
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
    /** Hold's balloon came on screen (true) or left it, for the picker, the summary or the grid (false). */
    val onHoldOnScreen: (Boolean) -> Unit = {},
    /** The scales game's staff came on screen (true) or left it, for the picker, the summary or the grid (false). */
    val onScaleOnScreen: (Boolean) -> Unit = {},
    /** The scales game's Pick: a key, a scale or an arpeggio, a form of the minor switched on or off, and how far. */
    val onToggleScaleKey: (ScaleKey) -> Unit = {},
    val onToggleScalePlay: (Shape) -> Unit = {},
    val onToggleScaleForm: (Mode) -> Unit = {},
    val onChooseScaleSpan: (Span) -> Unit = {},
)

/** Which of the tab's three screens is up. The picker is opened over either of the others and wins. */
internal enum class NotesView { QUESTION, PICKER, SUMMARY }

/**
 * The notes tab: the grid of games ([GameGrid]) while no game is open ([NotesRound.gameOpen], which every visit starts
 * with), and the open game ([OpenGame]) once a tile has opened one. A tile opens a game with a fresh round
 * ([NotesActions.onOpenGame]); the round ⬅️ beside the line and the phone's Back go back to the grid
 * ([NotesActions.onCloseGame]). The pills are gone (2026-12-03): the game has the room they took. [hold] and [scales]
 * are the listening games' own states, beside the tab's round; with no [scales] an open scales game shows Find's question
 * (a test that names no state for it).
 */
@Composable
fun NotesContent(
    state: NotesRound,
    actions: NotesActions,
    modifier: Modifier = Modifier,
    hold: HoldUiState? = null,
    scales: ScaleUiState? = null,
) {
    // The grid replaces the game, which then leaves the composition: its Hold balloon's `onHoldOnScreen(false)` goes with it
    // (`OpenGame`'s DisposableEffect), so the grid never opens the microphone, shows Hold's card or asks for a phrase, and
    // the picker's open state, kept inside the game, does not outlive it.
    if (!state.gameOpen) {
        GameGrid(games = NotesGame.entries, onOpen = actions.onOpenGame, modifier = modifier)
    } else {
        OpenGame(state, actions, modifier, hold, scales)
    }
}

/**
 * An open game, top to bottom: the back row (the round ⬅️ key and, while a note is asked for, the feedback line, [FeedbackLine],
 * or Hold's, in the room beside it), then one hero row (the streak's flames, the note to find in its letter's colour or,
 * in Hear, the speaker bubble that plays the phrase again, and the "Pick" button that opens the note picker; the headline
 * once the round is over; "Which notes?" while choosing), then the stage with the staff, or the round summary, or the
 * picker, whose own big OK button closes it (the Pick button hides meanwhile; the ⬅️ and the phone's Back close it too),
 * and at the bottom the round's stars. The ⬅️ stands in the same place on all three screens. No pills (2026-12-03):
 * the grid chooses the game.
 * Choosing notes pauses the question in place; it comes back untouched. [NotesActions.onPhraseShown] asks for
 * Hear's phrase to be played while the staff is on screen: as a new phrase comes, and as the picker
 * closes over one drawn under it.
 *
 * The scales game (2026-12-03, `ScalesScreen.kt`) takes the same places: its line beside the ⬅️, the scale's name beside Pick
 * (the wanted note's fingering after a second miss), its running staff as the card and its dots under it, and as the summary
 * the trophy, the key's sticker and Again. Its Pick ([ScalePickButton], the chosen keys as beads with their letters) opens
 * [ScalesPicker] in the card, under the title "Which scales?", with no dots under it (the approved drawing has none); OK, the ⬅️
 * and the phone's Back close it as they do the notes picker. On a phone on its side [NotesSideways] hands the scales game's three
 * screens to [ScalesSideways], [ScalesPickerSideways] and [ScalesSummarySideways] (`ScalesSideways.kt`).
 */
@Composable
private fun OpenGame(
    state: NotesRound,
    actions: NotesActions,
    modifier: Modifier,
    hold: HoldUiState?,
    scales: ScaleUiState?,
) {
    // Hold's round, while Hold is the game: its own state, beside the tab's round, which keeps the notes and the book.
    val holding = hold?.takeIf { state.game == NotesGame.HOLD }
    // The scales game's round, while it is the game: its own state, beside the tab's round, which the summary and the picker's
    // notes (Find's) are none of.
    val scaling = scales?.takeIf { state.game == NotesGame.SCALES }
    // The notes that keep their balloon, on every game's keys: it is one picker and one book.
    val flown = hold?.round?.flown.orEmpty()
    val summary = holding?.round?.summary(state.progress) ?: state.summary(flown)
    // Kept above the branch, so the picker stays open when the phone turns; it is the game's, so it closes with it.
    var choosingNotes by rememberSaveable { mutableStateOf(false) }
    // Without the microphone the game's card takes the whole tab, upright and on its side: no back row, and its own Back.
    val cardShown = (holding != null && !holding.permissionGranted) || (scaling != null && !scaling.permissionGranted)

    // The phone's Back closes the picker as its OK does; otherwise, in a game it goes to the grid (never over Hold's card,
    // whose own handler says Not now, which goes to the grid too). The two are never both on, so the order they were
    // added in decides nothing. On the grid there is no handler: Back is the phone's.
    BackHandler(enabled = choosingNotes) { choosingNotes = false }
    BackHandler(enabled = !choosingNotes && !cardShown) { actions.onCloseGame("back_button") }

    // A phrase plays as it comes on screen, never under the picker: a note switched there draws one the
    // child cannot see, and it plays when OK closes the picker. Above the branch too, so a turn neither asks again nor loses
    // the ask; the ViewModel plays each phrase once, so asking again for one already heard plays nothing.
    LaunchedEffect(state.phraseId, state.game, choosingNotes) {
        if (!choosingNotes) actions.onPhraseShown()
    }

    // Which of the three screens is up, said once for both layouts: the picker wins over the summary.
    val view = when {
        choosingNotes -> NotesView.PICKER
        // The scales summary comes a green second after the last note ([ScaleUiState.summaryUp]): the line says "That's it!" first.
        scaling != null -> if (scaling.summaryUp) NotesView.SUMMARY else NotesView.QUESTION
        holding?.round?.roundOver ?: state.roundOver -> NotesView.SUMMARY
        else -> NotesView.QUESTION
    }

    // Hold's balloon is on screen only as the question: the view model's microphone is open for it and closed under the
    // picker, on the summary and on the grid. Above the sideways branch too, so a turn neither closes nor opens it.
    // Leaving the game for the grid disposes this, and the microphone closes as the balloon leaves the screen.
    val balloonShown = holding != null && view == NotesView.QUESTION
    LaunchedEffect(balloonShown) { actions.onHoldOnScreen(balloonShown) }
    DisposableEffect(Unit) {
        onDispose { actions.onHoldOnScreen(false) }
    }

    // The scales staff is on screen only as the question, with the microphone allowed: the view model's microphone is open for it
    // and closed under the picker, on the summary, under the card, on the grid and with the tab left. Above the card and the
    // sideways branch, and the same upright and on its side (the sideways page draws the staff since 2026-12-03), so a turn
    // neither closes nor opens the microphone: the effect is keyed on the boolean alone and `OpenGame` stays in the composition.
    val staffShown = scaling != null && view == NotesView.QUESTION && !cardShown
    LaunchedEffect(staffShown) { actions.onScaleOnScreen(staffShown) }
    DisposableEffect(Unit) {
        onDispose { actions.onScaleOnScreen(false) }
    }

    if (cardShown) {
        GameMicrophoneCard(micBlocked = holding?.micBlocked ?: scaling?.micBlocked ?: false, actions = actions, modifier = modifier)
        return
    }

    // A phone on its side has its own layout ([NotesSideways]): the same screens, arranged for the width.
    val sideways = LocalSideways.current
    if (sideways) {
        NotesSideways(
            state = state,
            view = view,
            onChoose = { choosingNotes = true },
            onChosen = { choosingNotes = false },
            actions = actions,
            modifier = modifier,
            summary = summary,
            flown = flown,
            hold = holding,
            scales = scaling,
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
            // under them, the content last. The picker and the summary have no such line, and the ⬅️ stays where it is.
            BackRow(
                picker = view == NotesView.PICKER,
                onBack = if (view == NotesView.PICKER) ({ choosingNotes = false }) else ({ actions.onCloseGame("back_key") }),
            ) {
                if (view == NotesView.QUESTION) {
                    when {
                        scaling != null -> ScalesLine(scaling)
                        holding != null -> HoldLineText(holding)
                        else -> FeedbackLine(state = state, placing = placing)
                    }
                }
            }
            if (scaling != null && view == NotesView.QUESTION) {
                ScalesHeroRow(scaling) { ScalePickButton(scaling.choice, scaling.progress) { choosingNotes = true } }
            } else if (scaling != null && view == NotesView.SUMMARY) {
                SummaryHeroRow(scaling.round.score, scaling.round.notes.size) { ScalePickButton(scaling.choice, scaling.progress) { choosingNotes = true } }
            } else if (holding != null && view == NotesView.QUESTION) {
                HoldHeroRow(holding) { PickButton(state.practiceNotes, state.progress) { choosingNotes = true } }
            } else {
                HeroRow(
                    state = state,
                    summary = summary,
                    view = view,
                    placing = placing,
                    onChoose = { choosingNotes = true },
                    onHearAgain = actions.onHearAgain,
                    pickerTitle = if (scaling != null) R.string.scales_title else R.string.choose_notes_title,
                )
            }
            Stage(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("notes_stage"),
                // Hold's picture keeps its own room over the balloon and under its knot (the mockups' card), and the scales staff
                // its own margins (10 dp, as the drawing's): the card holding it is padded 0, which is what four notes at 360 dp need.
                // The scales picker pads itself (its stars hang over the card's edge room, and its height is counted to the dp).
                padding = if ((scaling != null && view != NotesView.SUMMARY) || (holding != null && view == NotesView.QUESTION)) 0.dp else StagePadding,
            ) {
                when (view) {
                    NotesView.PICKER -> if (scaling != null) {
                        ScalesPicker(
                            choice = scaling.choice,
                            progress = scaling.progress,
                            actions = actions,
                            onDone = { choosingNotes = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    } else {
                        PracticeNotePicker(
                            selected = state.practiceNotes,
                            onToggle = actions.onTogglePracticeNote,
                            progress = state.progress,
                            soundOn = state.soundOn,
                            onToggleSound = actions.onToggleSound,
                            onDone = { choosingNotes = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            flown = flown,
                        )
                    }
                    NotesView.SUMMARY -> if (scaling != null) {
                        ScalesSummary(
                            scales = scaling,
                            onPlayAgain = actions.onPlayAgain,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    } else {
                        RoundSummary(
                            state = summary,
                            onPlayAgain = actions.onPlayAgain,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    }
                    NotesView.QUESTION -> if (scaling != null) {
                        val key = remember(scaling.turn) { ScaleNotes.keyFor(scaling.turn.scale) }
                        ScaleStaff(
                            round = scaling.round,
                            key = key,
                            shape = scaling.turn.scale.shape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    } else if (holding != null) {
                        BoxWithConstraints(
                            Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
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
                // Not under the picker: the drawing has no dots there, and their room is the picker's.
                if (view != NotesView.PICKER) ScaleDots(scaling.round)
            } else if (holding != null) {
                BalloonRow(flights = holding.round.flights, roundOver = holding.round.roundOver)
            } else {
                RoundProgress(results = state.results, roundOver = state.roundOver)
            }
        }
    }
}

/**
 * The row at the head of every game screen upright, [BackRowHeight] tall: the round ⬅️ key ([GameBackKey]) at its start and
 * the one line of words ([words]) in the room beside it, centred on the key's middle, which only a note being asked for has.
 * The key never moves between the question, the picker and the summary. In place of the game pills' 64 dp and 5 under them
 * and the line's 40, with the gap between (spec `2026-12-03-notes-game-grid-design.md`).
 */
@Composable
private fun BackRow(picker: Boolean, onBack: () -> Unit, words: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BackRowGap),
        modifier = Modifier
            .fillMaxWidth()
            .height(BackRowHeight),
    ) {
        GameBackKey(picker, onBack)
        // The words' room is the row's whole height, so a line shorter than the key stands level with its middle.
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) { words() }
    }
}

/**
 * The round ⬅️ key of every game screen, [BackKeySize] across (a `ChunkyButton`): upright at the start of the [BackRow], on
 * its side at the head of the right column (`NotesSideways`), so one key and one name in both. On the [picker] [onBack]
 * closes the picker as its OK does and a screen reader hears "Back to the game"; elsewhere it goes back to the grid and is
 * "Back to the games".
 */
@Composable
internal fun GameBackKey(picker: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(if (picker) R.string.back_to_game else R.string.back_to_games)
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

/** The smallest the picker's title gets, in dp: 14 sp at the normal text size, and not doubled at the largest (`ui/CLAUDE.md`). */
private val PickerTitleFloor = 14.dp

/** The floor of the Pick word, in dp as a floor in sp doubles at the largest text size. */
private val PickWordFloor = 8.dp

/** The most the Pick word is tall: past it a short word, which has the width to grow, pushes the dots into the outline. */
private val PickWordHeight = 36.dp

/**
 * The least the summary's headline shrinks to, so the longest one stays whole beside Pick at twice the text on a
 * 360 dp phone: "💪 Keep practising!" needs a font of at most about 22.7 dp in its 204 dp there (18 sp cut it on a 411 dp phone,
 * 16 on a 360 dp one). A cut word is worse than a small one. In dp since 2026-12-03, as a word's floor is (`ui/CLAUDE.md`:
 * a floor in sp doubles at the largest text): 11 dp is 11 sp at the normal text size and the same at every other, where it was
 * 11 sp, 22 dp at twice the text. The headline still takes the largest size that fits, so what shows at twice the text is
 * the 22.7 dp it fits at, and only a word that needs less is smaller than it was.
 */
internal val HeadlineFloor = 11.dp

/**
 * The row above the stage, [HeroRowHeight] tall on all three screens. While asking: the
 * streak's flames at the start (one per note found first time in a row, up to [MAX_FLAMES],
 * nothing at zero), the note in its letter's colour in the middle (the speaker bubble in Hear,
 * which would give the answer away; it waits while a finger is [placing] a note), and the Pick
 * button at the end with a dot in the colour of every chosen letter. Once the round is over the
 * headline replaces the flames and the note; while choosing the row is the picker's title alone.
 * Both words shrink to fit one line, so that large text neither wraps nor outgrows the row.
 */
@Composable
private fun HeroRow(
    state: NotesRound,
    summary: SummaryOf,
    view: NotesView,
    placing: Int?,
    onChoose: () -> Unit,
    onHearAgain: () -> Unit,
    @StringRes pickerTitle: Int,
) {
    if (view == NotesView.SUMMARY) {
        SummaryHeroRow(summary.score, summary.of) { PickButton(state.practiceNotes, state.progress, onChoose) }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (view == NotesView.PICKER) Arrangement.Center else Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .height(HeroRowHeight),
    ) {
        when (view) {
            NotesView.PICKER -> {
                // The backpack is a picture, in dp like the Pick button's; the title is the row's words.
                Emoji(BACKPACK_EMOJI, size = 32.dp)
                Text(
                    text = stringResource(pickerTitle),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = PickerTitleFloor.asTextSize(), maxFontSize = 30.sp),
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            // The summary's row is [SummaryHeroRow], returned above.
            NotesView.SUMMARY -> Unit
            NotesView.QUESTION -> {
                StreakFlames(state.streak)
                QuestionBubble(state, placing, onHearAgain, size = 68.dp, speaker = 34.dp, noteFont = 36.sp)
                PickButton(state.practiceNotes, state.progress, onChoose)
            }
        }
    }
}

/**
 * The hero row of a finished round, [HeroRowHeight] tall: the headline ([score] of [of], [headlineFor]) in the room [pick] leaves,
 * one line that shrinks to [HeadlineFloor] before it is cut, and the Pick button at the end. Find's, Hear's and Hold's summary
 * and the scales game's have it.
 */
@Composable
internal fun SummaryHeroRow(score: Int, of: Int, pick: @Composable () -> Unit) {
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
            autoSize = TextAutoSize.StepBased(minFontSize = HeadlineFloor.asTextSize(), maxFontSize = 28.sp),
            modifier = Modifier.weight(1f),
        )
        pick()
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
 * "🎒 Pick" over a bead with its letter in the colour of each letter among the chosen notes ([LetterDots], sized by
 * [uprightBeadSize]), solid for a letter whose chosen notes are all known ([progress]) and pale otherwise. As on the
 * sideways button,
 * the backpack is in dp, as a picture, and the word keeps 6 dp from the outline and shrinks to fit the
 * rest, so large text neither splits "Odaberi" nor pushes the row off the button.
 */
@Composable
private fun PickButton(practiceNotes: Set<Int>, progress: NoteProgress, onChoose: () -> Unit) =
    PickShell(R.string.choose_notes, onChoose) {
        LetterDots(practiceNotes, progress, size = uprightBeadSize(letterDotColors(practiceNotes, progress).size))
    }

/**
 * The Pick button upright: "🎒 Pick" and, under it, whatever the game puts there ([beads]); the notes' own are [PickButton]'s and
 * the scales game's [ScalePickButton]'s. A screen reader hears [name], which tells the games' buttons apart.
 */
@Composable
internal fun PickShell(@StringRes name: Int, onChoose: () -> Unit, beads: @Composable () -> Unit) {
    val description = stringResource(name)
    val wordStyle = MaterialTheme.typography.titleMedium
    val wordFloor = PickWordFloor.asTextSize()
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
            modifier = Modifier.padding(horizontal = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Emoji(BACKPACK_EMOJI, size = 20.dp, modifier = Modifier.testTag("pick_backpack"))
                Text(
                    stringResource(R.string.pick_notes),
                    style = wordStyle,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = wordFloor, maxFontSize = wordStyle.fontSize),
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
 * The colour of each letter among [practiceNotes], lowest first: one dot of the Pick button each, with
 * whether the letter is known, which is when every chosen note of it is ([NoteProgress.isKnown]). C4 and
 * C5 are one letter and one dot.
 */
internal fun letterDotColors(practiceNotes: Set<Int>, progress: NoteProgress): List<Pair<Color, Boolean>> =
    practiceNotes.sorted().groupBy { noteColor(it) }.map { (color, notes) -> color to notes.all(progress::isKnown) }

/**
 * A bead of [size] for each letter among [practiceNotes], [gap] apart, lowest first: what the Pick
 * button says about the chosen notes ([BeadRow]). A bead is the letter's colour once every chosen note of it is
 * known ([progress]) and its pale tint before, with its letter in the middle (since 2026-12-01, the
 * user's pick A; spec `2026-12-01-letters-on-balloons-and-beads-design.md`: a colour-blind child reads
 * the letter where the colours look alike; dots of 10 dp, 3 apart, before).
 */
@Composable
internal fun LetterDots(
    practiceNotes: Set<Int>,
    progress: NoteProgress,
    modifier: Modifier = Modifier,
    size: Dp = 12.dp,
    gap: Dp = 2.dp,
) {
    val dots = letterDotColors(practiceNotes, progress)
    val names = practiceNotes.sorted().groupBy { noteColor(it) }.map { (_, notes) -> noteName(notes.first()) }
    BeadRow(dots.mapIndexed { index, (color, known) -> Bead(color, names[index], known) }, more = false, size = size, gap = gap, modifier = modifier)
}

/** One bead of Pick's row: the [color] of its letter, solid once [solid] (what it stands for is known) and its pale tint before, and its [label], one letter. */
internal data class Bead(val color: Color, val label: String, val solid: Boolean)

/**
 * The beads of the Pick button, [size] across and [gap] apart, one for each of [beads] and, with [more], one plain bead after
 * them that says "…" (the chosen are more than fit: no figure, the tab shows no number). A bead is its letter's colour when
 * [Bead.solid] and the pale tint of it when not, with its label in the middle: 2/3 of the bead in dp, so large text cannot
 * push it out, ink on a solid bead and on a tint the picker's keys' colour ([labelOn]); a picture, so hidden from a screen
 * reader, which hears the button's name. A label wider than its bead leaves inside the outline (a scales key's "B♭", "fis") shrinks
 * to fit, to [BeadLabelFloor] in dp, and only a label that cannot fit at the floor widens its bead into a pill ([fitBeadLabel]).
 * Tagged `pick_dots`, so a test can find the row, as the button's own semantics swallow it. The notes game's [LetterDots] and the
 * scales game's [ScalePickButton] are the two users.
 */
@Composable
internal fun BeadRow(beads: List<Bead>, more: Boolean, size: Dp, gap: Dp, modifier: Modifier = Modifier) {
    val letterSize = (size * 2 / 3).asTextSize()
    val letterStyle = TextStyle(
        fontSize = letterSize,
        lineHeight = letterSize,
        fontWeight = FontWeight.Black,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
    val colors = FluteTheme.colors
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        modifier = modifier.testTag("pick_dots"),
    ) {
        beads.forEach { bead ->
            val ground = if (bead.solid) bead.color else tintOf(bead.color)
            val fit = remember(bead.label, size, letterStyle, density) { fitBeadLabel(bead.label, size, letterStyle, measurer, density) }
            BeadFace(ground, bead.label, if (bead.solid) InkOnFill else labelOn(ground, colors.text), size, fit.style, width = fit.width)
        }
        // The dots of the plain bead sit low in their line box (the line is centred, the glyph rests on the baseline): lifted an eighth of the bead.
        if (more) BeadFace(colors.track, MORE_BEAD, colors.text, size, letterStyle, lift = size / 8)
    }
}

/** A bead's label as it is drawn: its [style] (its size fitted) and the bead's [width] ([BeadRow]'s size, or more for a pill). */
private class BeadLabelFit(val style: TextStyle, val width: Dp)

/**
 * How [label] stands on a bead of [size] in [style]: as it is when it fits the room inside the outline ([BeadBorder] and [BeadLabelPad]
 * either side); shrunk to fit, to [BeadLabelFloor] at the least, when it does not; and at the floor on a bead widened into a pill, as wide
 * as the label and the same room either side, when even the floor does not fit.
 */
private fun fitBeadLabel(label: String, size: Dp, style: TextStyle, measurer: TextMeasurer, density: Density): BeadLabelFit = with(density) {
    val room = (size - (BeadBorder + BeadLabelPad) * 2).toPx()
    fun widthAt(sized: TextStyle): Float = measurer.measure(label, sized, maxLines = 1, softWrap = false).size.width.toFloat()
    val full = widthAt(style)
    if (full <= room) return BeadLabelFit(style, size)
    val fontPx = style.fontSize.toPx()
    val floorPx = BeadLabelFloor.toPx()
    val fitted = fontPx * room / full * BEAD_FIT_MARGIN
    if (fitted >= floorPx) {
        val font = fitted.toSp()
        return BeadLabelFit(style.copy(fontSize = font, lineHeight = font), size)
    }
    val floor = floorPx.toSp()
    val atFloor = style.copy(fontSize = floor, lineHeight = floor)
    BeadLabelFit(atFloor, maxOf(size, widthAt(atFloor).toDp() + (BeadBorder + BeadLabelPad) * 2))
}

/** A bead's outline, the room between it and the label, and the least a label shrinks to (in dp, so large text cannot shrink it further). */
private val BeadBorder = 1.5.dp
private val BeadLabelPad = 0.5.dp
private val BeadLabelFloor = 6.dp

/** A shrunk label a little under the measure, so rounding in the text never costs it its last pixel. */
private const val BEAD_FIT_MARGIN = 0.97f

/** The plain bead after the keys that fit. */
internal const val MORE_BEAD = "…"

@Composable
private fun BeadFace(ground: Color, label: String, ink: Color, size: Dp, letterStyle: TextStyle, lift: Dp = 0.dp, width: Dp = size) {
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
            modifier = Modifier.offset(y = -lift).semantics { hideFromAccessibility() },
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
 * The question itself, [size] across: the note to find in its letter's colour, or in Hear the speaker that plays the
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
 * [minFont], [FeedbackFloor] by default so that the prompt keeps to one line at twice the text on a 360 dp
 * phone, and a caller short of room breaks it between words ([maxLines]), with a [style]
 * of relative line height so that the lines follow the font.
 */
@Composable
internal fun FeedbackLine(
    state: NotesRound,
    placing: Int?,
    modifier: Modifier = Modifier,
    maxFont: TextUnit = 32.sp,
    minFont: TextUnit = FeedbackFloor.asTextSize(),
    maxLines: Int = 1,
    height: Dp = FeedbackLineHeight,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
) {
    val scale = rememberBounce(on = state.solved)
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
    // A screen reader hears each new line by itself, without its emoji (since 2026-12-02), and "Try again" again for
    // a second miss: answered by a double-tap, with no finger sliding, the line keeps those words.
    AnnouncedLine(text = feedback, modifier = modifier, sayAgainFor = state.wrongTaps.size) { hidden ->
        Text(
            text = feedback,
            style = style,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            autoSize = TextAutoSize.StepBased(minFontSize = minFont, maxFontSize = maxFont),
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                // Two lines sit in the middle of their box, as one line would at the top of it.
                .then(if (maxLines > 1) Modifier.wrapContentHeight(Alignment.CenterVertically) else Modifier)
                .bounce(scale)
                .then(hidden),
        )
    }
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

