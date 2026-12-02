// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.ui.common.AnnouncedLine
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.ModeChoice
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
import hr.bertlab.fluteassistant.ui.common.labelRes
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
 * Hold ([hold], since 2026-11-28) listens: while it is the game the view model learns what the phone says of the
 * microphone as the screen shows and on every start of it (a grant made in Settings meanwhile), and the microphone is
 * open only while the balloon is on screen ([HoldUiState.onScreen], which [NotesContent] reports) with the permission
 * and the screen started.
 */
@Composable
fun NotesScreen(
    state: NotesRound,
    hold: HoldUiState,
    viewModel: NotesViewModel,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(Unit) {
        onDispose { viewModel.stopSound() }
    }
    val mic = rememberMicrophonePermission(viewModel::onHoldPermissionAnswer)
    val holding = state.game == NotesGame.HOLD
    LifecycleStartEffect(holding) {
        if (holding) viewModel.onHoldPermission(mic.isGranted())
        onStopOrDispose { }
    }
    LifecycleStartEffect(hold.onScreen, hold.permissionGranted) {
        if (hold.onScreen && hold.permissionGranted) viewModel.startHolding()
        onStopOrDispose { viewModel.stopHolding() }
    }
    val actions = remember(viewModel, mic) {
        NotesActions(
            onNoteTapped = viewModel::onNoteTapped,
            onPlayAgain = viewModel::resetRound,
            onTogglePracticeNote = viewModel::togglePracticeNote,
            onToggleSound = viewModel::toggleSound,
            onSetGame = { game ->
                // What the phone says first, so Hold's first frame is the balloon or the card, not the card for a frame.
                if (game == NotesGame.HOLD) viewModel.onHoldPermission(mic.isGranted())
                viewModel.setGame(game)
            },
            onHearAgain = viewModel::hearAgain,
            onPhraseShown = viewModel::onPhraseShown,
            onRequestMicrophone = mic.request,
            onOpenSettings = mic.openSettings,
            onMicrophoneNotNow = viewModel::onHoldNotNow,
            onHoldOnScreen = viewModel::onHoldOnScreen,
        )
    }
    NotesContent(state = state, actions = actions, modifier = modifier, hold = hold)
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
    /** One of the three game pills. */
    val onSetGame: (NotesGame) -> Unit = {},
    /** Hear's speaker bubble. */
    val onHearAgain: () -> Unit = {},
    /** A Hear phrase came on screen and wants playing (the view model plays each once). */
    val onPhraseShown: () -> Unit = {},
    /** Hold's microphone card: Yes, Settings (given to the card only once the phone will not ask again) and Not now. */
    val onRequestMicrophone: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onMicrophoneNotNow: () -> Unit = {},
    /** Hold's balloon came on screen (true) or left it, for the picker, the summary or another game (false). */
    val onHoldOnScreen: (Boolean) -> Unit = {},
)

/** Which of the tab's three screens is up. The picker is opened over either of the others and wins. */
internal enum class NotesView { QUESTION, PICKER, SUMMARY }

/**
 * The whole game, top to bottom: the two game pills, then, while a note is asked for, the feedback line ([FeedbackLine],
 * under the pills since 2026-11-18: it stood under the staff), then one hero row (the streak's flames,
 * the note to find in its letter's colour or, in Hear, the speaker bubble that plays the phrase
 * again, and the "Pick" button that opens the note picker; the headline once the round is over;
 * "Which notes?" while choosing), then the stage with the staff, or the round summary, or the picker, whose own
 * big OK button closes it (the Pick button hides meanwhile, so there is one way out on screen; the phone's Back
 * closes it too), and at the bottom the round's stars. The pills stay on all three screens.
 * Choosing notes pauses the question in place; it comes back untouched. [NotesActions.onPhraseShown] asks for
 * Hear's phrase to be played while the staff is on screen: as a new phrase comes, and as the picker
 * closes over one drawn under it.
 */
@Composable
fun NotesContent(
    state: NotesRound,
    actions: NotesActions,
    modifier: Modifier = Modifier,
    hold: HoldUiState? = null,
) {
    // Hold's round, while Hold is the game: its own state, beside the tab's round, which keeps the notes and the book.
    val holding = hold?.takeIf { state.game == NotesGame.HOLD }
    // The notes that keep their balloon, on every game's keys: it is one picker and one book.
    val flown = hold?.round?.flown.orEmpty()
    val summary = holding?.round?.summary(state.progress) ?: state.summary(flown)
    // Kept above the branch, so the picker stays open when the phone turns.
    var choosingNotes by rememberSaveable { mutableStateOf(false) }

    // The phone's Back closes the picker as its OK does; with the staff or the summary on screen it is the phone's.
    BackHandler(enabled = choosingNotes) { choosingNotes = false }

    // A phrase plays as it comes on screen, never under the picker: a note switched there, or the Hear pill, draws one the
    // child cannot see, and it plays when OK closes the picker. Above the branch too, so a turn neither asks again nor loses
    // the ask; the ViewModel plays each phrase once, so asking again for one already heard plays nothing.
    LaunchedEffect(state.phraseId, state.game, choosingNotes) {
        if (!choosingNotes) actions.onPhraseShown()
    }

    // Which of the three screens is up, said once for both layouts: the picker wins over the summary.
    val view = when {
        choosingNotes -> NotesView.PICKER
        holding?.round?.roundOver ?: state.roundOver -> NotesView.SUMMARY
        else -> NotesView.QUESTION
    }

    // Hold's balloon is on screen only as the question: the view model's microphone is open for it and closed under the
    // picker, on the summary and in another game. Above the sideways branch too, so a turn neither closes nor opens it.
    val balloonShown = holding != null && view == NotesView.QUESTION
    LaunchedEffect(balloonShown) { actions.onHoldOnScreen(balloonShown) }
    DisposableEffect(Unit) {
        onDispose { actions.onHoldOnScreen(false) }
    }

    // Without the microphone Hold's card takes the whole tab, upright and on its side, as the flute's does: no pills.
    if (holding != null && !holding.permissionGranted) {
        HoldMicrophoneCard(holding, actions, modifier)
        return
    }

    // A phone on its side has its own layout ([NotesSideways]): the same screens, arranged for the width.
    if (LocalSideways.current) {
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
            GamePills(game = state.game, onSetGame = actions.onSetGame)
            // What to do, right under the game pills and over the buttons, while a note is asked for (since 2026-11-18, the
            // user: "move ... below buttons find and hear"; it stood under the staff): every tab keeps one order, the words
            // first, the buttons under them, the content last. The picker and the summary have no such line.
            if (view == NotesView.QUESTION) {
                if (holding != null) HoldLineText(holding) else FeedbackLine(state = state, placing = placing)
            }
            if (holding != null && view == NotesView.QUESTION) {
                HoldHeroRow(holding) { PickButton(state.practiceNotes, state.progress) { choosingNotes = true } }
            } else {
                HeroRow(
                    state = state,
                    summary = summary,
                    view = view,
                    placing = placing,
                    onChoose = { choosingNotes = true },
                    onHearAgain = actions.onHearAgain,
                )
            }
            Stage(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                // Hold's picture keeps its own room over the balloon and under its knot (the mockups' card).
                padding = if (holding != null && view == NotesView.QUESTION) 0.dp else StagePadding,
            ) {
                when (view) {
                    NotesView.PICKER -> PracticeNotePicker(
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
                    NotesView.SUMMARY -> RoundSummary(
                        state = summary,
                        onPlayAgain = actions.onPlayAgain,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                    NotesView.QUESTION -> if (holding != null) {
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
            if (holding != null) {
                BalloonRow(flights = holding.round.flights, roundOver = holding.round.roundOver)
            } else {
                RoundProgress(results = state.results, roundOver = state.roundOver)
            }
        }
    }
}

/**
 * Below this height the tab scrolls, so the staff's places never shrink under a finger's width.
 * The game pills (64 dp and 5 under them) and the column's gap (14) came on top of the old 560,
 * and the shorter hero row took 20 off.
 */
private val NotesMinHeight = 623.dp

internal val HeroRowHeight = 76.dp
private val HeroSideWidth = 116.dp

/** The floor of the Pick word, in dp as a floor in sp doubles at the largest text size. */
private val PickWordFloor = 8.dp

/** The most the Pick word is tall: past it a short word, which has the width to grow, pushes the dots into the outline. */
private val PickWordHeight = 36.dp

/**
 * The least the summary's headline shrinks to, so the longest one stays whole beside Pick at twice the text on a
 * 360 dp phone: "💪 Keep practising!" needs a font of at most about 22.7 dp in its 204 dp there, and 11 sp is 22 dp at
 * twice the text (18 cut it on a 411 dp phone, 16 on a 360 dp one). A cut word is worse than a small one.
 */
private val HeadlineFloor = 11.sp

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
) {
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
                    text = stringResource(R.string.choose_notes_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 30.sp),
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            NotesView.SUMMARY -> {
                Text(
                    text = stringResource(headlineFor(summary.score, summary.of)),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = HeadlineFloor, maxFontSize = 28.sp),
                    modifier = Modifier.weight(1f),
                )
                PickButton(state.practiceNotes, state.progress, onChoose)
            }
            NotesView.QUESTION -> {
                StreakFlames(state.streak)
                QuestionBubble(state, placing, onHearAgain, size = 68.dp, speaker = 34.dp, noteFont = 36.sp)
                PickButton(state.practiceNotes, state.progress, onChoose)
            }
        }
    }
}

/**
 * The three games as the tuner's two modes are shown, pills on top of the tab ([ModeChoice]), the
 * chosen one in the chosen colour (`FluteColors.chosen`). The emoji is in each word (`find_note`, `hear_game`, `hold_game`), so none is drawn apart.
 */
@Composable
private fun GamePills(game: NotesGame, onSetGame: (NotesGame) -> Unit) {
    ModeChoice(
        entries = NotesGame.entries,
        selected = game,
        onSelect = onSetGame,
        groupLabel = stringResource(R.string.notes_game),
        emojiOf = { "" },
        labelResOf = { it.labelRes() },
    )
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
private fun PickButton(practiceNotes: Set<Int>, progress: NoteProgress, onChoose: () -> Unit) {
    val description = stringResource(R.string.choose_notes)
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
            LetterDots(practiceNotes, progress, size = uprightBeadSize(letterDotColors(practiceNotes, progress).size))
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
 * button says about the chosen notes. A bead is the letter's colour once every chosen note of it is
 * known ([progress]) and its pale tint before, with its letter in the middle (since 2026-12-01, the
 * user's pick A; spec `2026-12-01-letters-on-balloons-and-beads-design.md`: a colour-blind child reads
 * the letter where the colours look alike; dots of 10 dp, 3 apart, before). The letter is 2/3 of the
 * bead in dp, so large text cannot push it out, ink on a solid bead and on a tint the picker's keys'
 * colour ([labelOn]); a picture, so hidden from a screen reader, which hears the button's name. Tagged
 * so a test can find it, as the button's own semantics swallow it.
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
    val letterSize = (size * 2 / 3).asTextSize()
    val letterStyle = TextStyle(
        fontSize = letterSize,
        lineHeight = letterSize,
        fontWeight = FontWeight.Black,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
    val text = FluteTheme.colors.text
    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        modifier = modifier.testTag("pick_dots"),
    ) {
        dots.forEachIndexed { index, (color, known) ->
            val ground = if (known) color else tintOf(color)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(ground)
                    .border(1.5.dp, FluteTheme.colors.outline, CircleShape),
            ) {
                Text(
                    names[index],
                    style = letterStyle,
                    color = if (known) InkOnFill else labelOn(ground, text),
                    maxLines = 1,
                    modifier = Modifier.semantics { hideFromAccessibility() },
                )
            }
        }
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
 * The line under the game pills (in the panel beside the staff, sideways): "That's it!" bounces in, as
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
    minFont: TextUnit = FeedbackFloor,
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
 * How small the upright feedback line may shrink to keep to its one line. 11 sp is its own number: it equals
 * [HeadlineFloor] today, but the two floors answer different lines and must not follow each other by value. At
 * twice the text on a 360 dp phone "❓ Find the next note" fits only from about 16 sp down (it was 18, and the end of
 * the line was cut); a floor only matters where the text would not fit, so a low one costs nothing where it does. A
 * word cut short is worse than a small one.
 */
private val FeedbackFloor = 11.sp

internal const val BACKPACK_EMOJI = "\uD83C\uDF92" // school backpack

