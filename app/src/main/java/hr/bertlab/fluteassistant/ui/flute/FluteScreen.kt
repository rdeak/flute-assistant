// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.Sticker
import hr.bertlab.fluteassistant.domain.edit.StickerGroup
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.metronome.tempoBand
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch
import hr.bertlab.fluteassistant.ui.common.AdviceLine
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_DEPTH
import hr.bertlab.fluteassistant.ui.common.BigActionButton
import hr.bertlab.fluteassistant.ui.common.BigActionHeight
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.FingeringDiagram
import hr.bertlab.fluteassistant.ui.common.KeyGap
import hr.bertlab.fluteassistant.ui.common.KeyHeight
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.LocalTabZoom
import hr.bertlab.fluteassistant.ui.common.MicrophonePage
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.Stage
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabGap
import hr.bertlab.fluteassistant.ui.common.TabPadding
import hr.bertlab.fluteassistant.ui.common.TabPaddingHeight
import hr.bertlab.fluteassistant.ui.common.TabletGeometry
import hr.bertlab.fluteassistant.ui.common.fitOrScroll
import hr.bertlab.fluteassistant.ui.common.labelRes
import hr.bertlab.fluteassistant.ui.common.noteInWords
import hr.bertlab.fluteassistant.ui.common.rememberBeatFlash
import hr.bertlab.fluteassistant.ui.common.rememberMicrophonePermission
import hr.bertlab.fluteassistant.ui.metronome.MetronomeStage
import hr.bertlab.fluteassistant.ui.metronome.MetronomeStageColumn
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.metronome.closesTempoWheel
import hr.bertlab.fluteassistant.ui.metronome.rememberTempoWheelState
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.ActionListen
import hr.bertlab.fluteassistant.ui.theme.ActionStop

/**
 * Stateful entry point: opens the flute's sound while the screen is started (visible) and
 * closes it when it stops, the way the tuner holds the microphone, then renders the stateless
 * [FluteContent]. The [metronome] state is the metronome tab's own, for the speed knob on the
 * staff, the staff's time signature and the panel the knob opens; what that panel sets, and the
 * speed and beat a picked book brings, go through [FluteViewModel] to the one place the tempo and
 * the beat are kept, so this screen needs nothing else of the metronome's. "Your turn" needs the
 * microphone: a tap with RECORD_AUDIO granted starts listening at once, without it the tap asks
 * the phone and the answer goes to [FluteViewModel.onMicResult] (a yes listens, a no shows the
 * microphone card, whose "Yes" asks again and which offers "Settings", the app's page, only once
 * the phone will not ask again). The tab never asks for the microphone on its own; only the button does.
 */
@Composable
fun FluteScreen(
    state: FluteUiState,
    viewModel: FluteViewModel,
    metronome: MetronomeUiState,
    modifier: Modifier = Modifier,
) {
    val mic = rememberMicrophonePermission(viewModel::onMicResult)
    LifecycleStartEffect(Unit) {
        viewModel.enterTab()
        onStopOrDispose { viewModel.leaveTab() }
    }
    val actions = remember(viewModel, mic) {
        FluteActions(
            onKeyPressed = viewModel::onKeyPressed,
            onKeyReleased = viewModel::onKeyReleased,
            onKeyActivated = viewModel::onKeyActivated,
            onRestPressed = viewModel::onRestPressed,
            onRestReleased = viewModel::onRestReleased,
            onRestActivated = viewModel::onRestActivated,
            onBreath = viewModel::onBreath,
            onJoin = viewModel::onJoin,
            onSign = viewModel::onSign,
            onStickers = viewModel::onStickers,
            onStickerGroup = viewModel::onStickerGroup,
            onSticker = viewModel::onSticker,
            onOctave = viewModel::onOctave,
            onEraseLast = { viewModel.eraseLast(it) },
            onStepTapped = viewModel::onStepTapped,
            onStageTapped = viewModel::onStageTapped,
            onTogglePlayback = viewModel::togglePlayback,
            onFluteNap = viewModel::onFluteNap,
            onPianoNap = viewModel::onPianoNap,
            onPart = viewModel::onPart,
            onPianoStepTapped = viewModel::onPianoStepTapped,
            onYourTurn = { if (mic.isGranted()) viewModel.startListening() else mic.request() },
            onStop = viewModel::stopRun,
            onBpmChange = viewModel::setBpm,
            onTimeSignatureChange = viewModel::setTimeSignature,
            onSpeedOpen = viewModel::openSpeed,
            onSpeedDone = viewModel::closeSpeed,
            onTick = viewModel::setTick,
            onShelfOpen = viewModel::openShelf,
            onBookChosen = viewModel::openBook,
            onPlace = viewModel::placeIncoming,
            onDropIncoming = viewModel::dropIncoming,
            onRequestMic = mic.request,
            onOpenSettings = mic.openSettings,
            onMicDismiss = viewModel::dismissMic,
        )
    }
    FluteContent(state = state, metronome = metronome, actions = actions, modifier = modifier)
}

/**
 * Everything the flute tab can ask for, as one object, so [FluteContent] takes its state and this
 * rather than a callback for every key and button. Each action defaults to doing nothing, so a
 * test names only the ones it looks at.
 */
class FluteActions(
    val onKeyPressed: (Int) -> Unit = {},
    val onKeyReleased: (Int) -> Unit = {},
    val onKeyActivated: (Int) -> Unit = {},
    val onRestPressed: () -> Unit = {},
    val onRestReleased: () -> Unit = {},
    val onRestActivated: () -> Unit = {},
    val onBreath: () -> Unit = {},
    /** The ⌒ key: the next note is joined to the last one (since 2026-11-16). */
    val onJoin: () -> Unit = {},
    /** The ♯♭ key: the next note key pressed writes its letter's sharp or flat (since 2026-11-17). */
    val onSign: () -> Unit = {},
    /** An octave pill, 1 to 4: the letter keys write in that octave (since 2026-11-18). */
    val onOctave: (Int) -> Unit = {},
    /**
     * The sticker key, its group pills and its stickers (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`,
     * "The keys"): the face opens or closes, shows a group, or puts a sticker on the step it names.
     */
    val onStickers: () -> Unit = {},
    val onStickerGroup: (StickerGroup) -> Unit = {},
    val onSticker: (Sticker) -> Unit = {},
    /**
     * 🧽, with the part its hold began under (since stage 2 of the piano): a hold carried over the toggle erases nothing.
     * Answers whether the hold may go on: false when the press only dropped a waiting ⌒, ♯♭ or the sticker face.
     */
    val onEraseLast: (Part) -> Boolean = { true },
    /** A tap on a step of the writing staff, its index: it is chosen for the keys to change, or let go (since 2026-11-24). */
    val onStepTapped: (Int) -> Unit = {},
    /** A tap on the stage beside the notes: the chosen step is let go (since 2026-11-24). */
    val onStageTapped: () -> Unit = {},
    /** A picture of the 🪈 | 🎹 toggle over the writing staff: the keys write that part (since stage 2 of the piano). */
    val onPart: (Part) -> Unit = {},
    /** A tap on a step of the piano's part, with 🎹 chosen, its index: it sounds and is chosen for the keys to change, or let go. */
    val onPianoStepTapped: (Int) -> Unit = {},
    /** Play. */
    val onTogglePlayback: () -> Unit = {},
    /** Play's flute picture tapped: it falls asleep or wakes (since 2026-12-08). */
    val onFluteNap: () -> Unit = {},
    /** Play's piano picture tapped: it falls asleep or wakes. */
    val onPianoNap: () -> Unit = {},
    /** "Your turn"; the stateful entry asks for the microphone first if need be. */
    val onYourTurn: () -> Unit = {},
    /** The one wide Stop while the tune runs. */
    val onStop: () -> Unit = {},
    /** The speed panel's ring and beat buttons: they set the metronome's tempo and beat. */
    val onBpmChange: (Int) -> Unit = {},
    val onTimeSignatureChange: (TimeSignature) -> Unit = {},
    /** The speed knob was tapped, and OK on the panel it opens. */
    val onSpeedOpen: () -> Unit = {},
    val onSpeedDone: () -> Unit = {},
    /** The speed panel's bell (since 2026-11-27): the tick on or off, Listen to me's and the count-in's before Play. */
    val onTick: (Boolean) -> Unit = {},
    /** The book button was tapped, and a book of the shelf picked (its index). */
    val onShelfOpen: () -> Unit = {},
    val onBookChosen: (Int) -> Unit = {},
    /**
     * Something from a file waits on the shelf (since stage 2): a tap on a book (its index), which takes a waiting tune
     * and after a refusal only opens, and Back, which gives it up.
     */
    val onPlace: (Int) -> Unit = {},
    val onDropIncoming: () -> Unit = {},
    /** The microphone card, while [FluteUiState.micDenied]: Yes, Settings and Not now. */
    val onRequestMic: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onMicDismiss: () -> Unit = {},
)

/** The Play row's shadow, under the buttons. */
private val PlayShadow = BIG_ACTION_DEPTH.dp

/**
 * Everything below this height cannot hold the keys: the column's own padding (4 dp over, 16 under),
 * the stage (the staff with the names under it, in the stage's 16 dp padding, which holds its
 * border), the octave pills and two key rows and the Play row with its shadow, and the two gaps between them. It is
 * 618 dp since 2026-11-19, what the column measures (642 with three key rows until 2026-11-18), and what a tab has over it goes
 * to the staff's box first, up to the 63 dp c⁴ needs. Until 2026-11-10 it counted 22 dp more, so a phone that leaves
 * the tab between the two (a Galaxy A55 with three navigation buttons: 652) was laid out as one too
 * short, its spare height under the Play row and Stop far over Play's place. (628 from 2026-11-16, when
 * the black keys scrolled in rows of their own, until 2026-11-17.)
 */
private val FitsHeight = TabPaddingHeight + (StagePadding * 2 + TuneStaffHeight) +
    TabGap + FluteKeysMinHeight + TabGap + BigActionHeight + PlayShadow

/**
 * The whole flute tab, top to bottom: a stage with the child's tune on a staff ([TuneStaff]: the
 * playing step, or the held one, ringed in yellow, the held one growing in a yellow band over its
 * notes and its names) with every note's name in a pill right under it, in the same room, so
 * notes and names line up and scroll together, under the names the row of what each note earned
 * in the last "Your turn", and over the staff's top left the [SpeedKnob], the
 * metronome's animal for the tempo in [metronome], where printed music writes the tempo, and under
 * the clef, beside the names, the [BookButton], the sweet of the open book ([FluteUiState.openBook]),
 * whose tap is [FluteActions.onShelfOpen]; then [FluteKeys]: the octave pills, the seven letter keys and the tools'
 * row with the erase key ([FluteActions.onEraseLast], off, a grey key, while the tune is empty) at its end, taking the height
 * left, and the Play row: two big buttons sharing its width, each stacking its icon over its
 * word, "Play" (green, [FluteActions.onTogglePlayback], faded while the tune is empty) and "Your turn" (blue,
 * [FluteActions.onYourTurn], faded while the tune holds no note). On an ordinary phone held
 * upright nothing scrolls; when the height is short of [FitsHeight] the keys keep their minimum
 * and the whole screen scrolls.
 *
 * While the tune runs ([FluteUiState.isRunning]: Play, or Your turn with the microphone open, or a
 * Your turn that ended with its one line, the microphone closed, until Stop) the
 * keys and the sponge go away and the staff is drawn a third bigger ([RunningStaffScale]; a tune above c³ a little
 * less, [StaffGeometry.runningScale], with only the room its highest note needs), so it
 * reads from a music stand at arm's length, with the knob's animal walking the staff at the knob's
 * height ([StaffAnimal]: over the playing step, or in Your turn where the run's tick put it, hopping on to each beat's
 * place on each click), the knob itself empty and inert, and the book button faded and inert,
 * still showing its sweet, which does not walk the staff; between the stage and the bottom
 * row the tuner's advice line speaks only while the sound stays unclear, and the bottom row is one
 * wide red Stop ([FluteActions.onStop]) where Play was, so the thumb finds it. The marks stay when the run
 * ends. The microphone's permission is the stateful entry's business ([FluteActions.onRequestMic],
 * [FluteActions.onOpenSettings], [FluteActions.onMicDismiss] serve the microphone card while [FluteUiState.micDenied]).
 *
 * A tap on the knob ([FluteActions.onSpeedOpen]) swaps all of that, in place, for the metronome tab's own
 * [MetronomeStage] (the beat bubbles with their − and +, the tempo ring with its wheel, set
 * through [FluteActions.onTimeSignatureChange] and [FluteActions.onBpmChange]) and one big green OK. OK ([FluteActions.onSpeedDone])
 * is the way back, as on the notes tab's picker; the choice survives rotation. The panel
 * lays out as the metronome tab does, shrinking its ring to a short screen and scrolling only
 * below the metronome's own least height ([MetronomeStageColumn]).
 *
 * A tap on the book button ([FluteActions.onShelfOpen]) swaps the stage, the keys and the Play row, in place,
 * for the [TuneShelf]: the six books ([FluteUiState.shelf]), the open one's cover in the chosen colour (`FluteColors.chosen`). One tap
 * on a book closes the shelf and is [FluteActions.onBookChosen] with its index, the open book's too (which
 * changes nothing). Unlike the speed panel there is no OK. An open shelf survives rotation as the panel does. Its three rows share the height and scroll only
 * below [ShelfMinHeight]; on its side the six books stand in one row, which never scrolls.
 *
 * What came in from a file opened with the app ([FluteUiState.incoming], since stage 2) takes the tab before all of
 * that: the [TuneShelf] with a line over the books. A tap on a book is [FluteActions.onPlace] and Back
 * [FluteActions.onDropIncoming], whatever waits: with a tune, every book takes it and Back gives it up; after a refusal
 * a tap opens that book as always and Back closes the shelf, both letting the refusal go. The panels open under it close.
 *
 * On a phone on its side ([LocalSideways]) the same pieces stand side by side: [FluteWritingSideways],
 * [FluteRunningSideways] and [FluteSpeedSideways]. Both choices are kept above the branch, so a panel
 * stays open while the phone turns.
 *
 * The phone's Back is each of these screens' own way back: OK on the speed panel (an open tempo wheel
 * closes first), a tap on the open book on the shelf, Not now on the microphone card, Stop while the
 * tune runs. While the child writes it is the phone's, and leaves the app.
 */
@Composable
fun FluteContent(
    state: FluteUiState,
    metronome: MetronomeUiState,
    actions: FluteActions,
    modifier: Modifier = Modifier,
) {
    // Kept here, above the four screens and the turn, so a panel stays open when the phone turns.
    var choosingSpeed by rememberSaveable { mutableStateOf(false) }
    var choosingBook by rememberSaveable { mutableStateOf(false) }
    val incoming = state.incoming
    // What came in takes the shelf's place over any panel; once it is dealt with, the tune and the keys come back.
    LaunchedEffect(incoming != null) {
        if (incoming != null) {
            choosingSpeed = false
            choosingBook = false
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        when {
            incoming != null -> ShelfPanel(
                state = state,
                tabHeight = maxHeight,
                line = when (incoming) {
                    is Opened.Tune -> stringResource(R.string.flute_file_waiting)
                    is Opened.Refused -> stringResource(incoming.reason.labelRes())
                },
                onBack = actions.onDropIncoming,
                onChoose = actions.onPlace,
            )
            // The phone said no to the microphone: the tuner's card in the tab's place, with its quiet "Not now" as the way back.
            state.micDenied -> MicrophonePage(state.micBlocked, actions.onRequestMic, actions.onOpenSettings, actions.onMicDismiss)
            choosingSpeed -> SpeedPanel(
                metronome = metronome,
                tick = state.tick,
                actions = actions,
                tabHeight = maxHeight,
                onDone = {
                    choosingSpeed = false
                    actions.onSpeedDone()
                },
            )
            choosingBook -> ShelfPanel(
                state = state,
                tabHeight = maxHeight,
                onChoose = { index ->
                    choosingBook = false
                    actions.onBookChosen(index)
                },
            )
            else -> TuneAndKeys(
                state = state,
                metronome = metronome,
                actions = actions,
                tabHeight = maxHeight,
                onSpeed = {
                    actions.onSpeedOpen()
                    choosingSpeed = true
                },
                onShelf = {
                    actions.onShelfOpen()
                    choosingBook = true
                },
            )
        }
    }
}

/**
 * The metronome's own stage in the tab's place, with one big OK ([onDone]) as the way back, and beside it (on its side,
 * over it) the bell that turns the tick on and off, Listen to me's and since 2026-11-28 the count-in's before Play
 * ([tick], [FluteActions.onTick]; since 2026-11-27, the
 * user's pick A at Gate 1): the button row is the flute panel's own, and the stage the metronome tab shares is as it was.
 */
@Composable
private fun SpeedPanel(metronome: MetronomeUiState, tick: Boolean, actions: FluteActions, tabHeight: Dp, onDone: () -> Unit) {
    val wheel = rememberTempoWheelState()
    // Back is OK; an open wheel closes first (the later handler is asked first).
    BackHandler(onBack = onDone)
    BackHandler(enabled = wheel.editing) { wheel.editing = false }
    if (LocalSideways.current) {
        FluteSpeedSideways(
            metronome = metronome,
            wheel = wheel,
            onBpmChange = actions.onBpmChange,
            onTimeSignatureChange = actions.onTimeSignatureChange,
            tick = tick,
            onTick = actions.onTick,
            onDone = onDone,
            modifier = Modifier.closesTempoWheel(wheel),
        )
    } else {
        MetronomeStageColumn(metronome, wheel, tabHeight, actions.onBpmChange, actions.onTimeSignatureChange) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(TabGap),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                TickBell(on = tick, onChange = actions.onTick)
                BigActionButton(
                    icon = AppIcons.Done,
                    text = stringResource(R.string.speed_done),
                    color = ActionGo,
                    onClick = onDone,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * The six books in the tab's place; a tap on one ([onChoose]) is the way back, the open one changing nothing. With a
 * [line] (a file opened with the app, since stage 2) it stands over the books, and Back is [onBack].
 */
@Composable
private fun ShelfPanel(
    state: FluteUiState,
    tabHeight: Dp,
    onChoose: (Int) -> Unit,
    line: String? = null,
    // Back is a tap on the open book: the shelf closes and nothing changes.
    onBack: () -> Unit = { onChoose(state.openBook) },
) {
    BackHandler(onBack = onBack)
    val lineGap = if (tabHeight < ShelfLineTightTab) ShelfLineGapTight else ShelfLineGap
    val minHeight = if (line == null) ShelfMinHeight else shelfWithLineMinHeight(lineGap)
    TuneShelf(
        books = state.shelf,
        openBook = state.openBook,
        onChoose = onChoose,
        line = line,
        lineGap = lineGap,
        modifier = if (LocalSideways.current) {
            // One row of six in the whole window less the margins: nothing scrolls, and there is no column.
            Modifier.fillMaxSize().padding(SidewaysGeometry.MARGIN.dp)
        } else {
            Modifier.fitOrScroll(fits = tabHeight >= minHeight, minHeight = minHeight).padding(TabPadding)
        },
    )
}

/**
 * The tab itself: the tune on its staff, and under it the keys and the Play row while the child writes, or the
 * listening room and one wide Stop while the tune runs. [onSpeed] and [onShelf] are the knob's and the book
 * button's taps.
 */
@Composable
private fun TuneAndKeys(
    state: FluteUiState,
    metronome: MetronomeUiState,
    actions: FluteActions,
    tabHeight: Dp,
    onSpeed: () -> Unit,
    onShelf: () -> Unit,
) {
    val sideways = LocalSideways.current
    val zoom = LocalTabZoom.current
    // Play of a tune with a piano, upright (since 2026-12-08): the flute's card, the piano's under it, the line and Stop.
    val duet = state.isDuet && !sideways
    // What the tab's height has over its least goes to the staff's box first, up to the room c⁴ needs (since
    // 2026-11-18), then to the keys: on a zoomed tab into their height, else round them.
    val spare = (tabHeight - FitsHeight).value
    val uprightStaffBox = StaffGeometry.uprightBox(spare)
    val staffSpare = uprightStaffBox - StaffGeometry.TOTAL_HEIGHT
    val uprightKeyHeight = if (zoom > 1f) TabletGeometry.uprightKeyHeight(spare - staffSpare).dp else KeyHeight
    val running = state.isRunning
    // Back is Stop while the tune runs; while the child writes it is the phone's, and leaves the app.
    BackHandler(enabled = running, onBack = actions.onStop)
    // The staff's place stays here, above the shapes: a phone on its side lays Play and a run
    // out in places of their own, and a staff made anew at each swap would scroll in from its start.
    val staffPlace = rememberLazyListState()
    // The piano's writing row's place (since stage 2 of the piano), its own: the flute's row keeps its scroll beside it.
    val pianoPlace = rememberLazyListState()
    // With 🎹 chosen the stage shows the piano's writing stage in the flute's box, so no key moves.
    val pianoStage = state.writing == Part.PIANO && !running
    // The room a tune that goes above c³ needs over the staff (since 2026-11-18), worked out once per tune: while
    // listening the state changes on every microphone frame.
    val needed = remember(state.shownScore) { StaffGeometry.roomOver(state.tune) }
    // Its highest note's place: the writing staff keeps it clear of the toggle (since stage 2 of the piano).
    val top = remember(state.shownScore) { StaffGeometry.highestPlace(state.tune) }
    // The room its marks need under the staff, and its highest fermata's top (since 2026-12-09): none without marks.
    val under = remember(state.shownScore) { MarkGeometry.under(state.tune) }
    val fermataTop = remember(state.shownScore) { MarkGeometry.highestFermata(state.tune) }
    val staff = if (duet) {
        StaffGeometry.Fit(StaffGeometry.duetScale(needed, (tabHeight - DuetRestHeight).value, under), needed, under = under)
    } else {
        StaffGeometry.fit(running, sideways, zoom, tabHeight.value, needed, uprightStaffBox, top, under, fermataTop)
    }
    // In a duet the staff takes what the tab leaves it: a hundredth of a dp under it is float rounding, not a staff too tall.
    val fits = if (duet) tabHeight + 0.01.dp >= DuetRestHeight + tuneStaffHeight(staff.scale, staff.room, staff.under) else tabHeight >= FitsHeight
    // The walking animal's hop: it hops only on the staff, so only while the tune runs.
    val flash = rememberBeatFlash(state.beatPulse, running)
    val animal = if (running) {
        state.animalIndex?.let {
            StaffAnimal(it, tempoBand(metronome.config.bpm).emoji, flash, at = state.animalAt, stone = state.animalStone)
        }
    } else {
        null
    }
    // The pieces both shapes show, so upright and sideways can only differ in where they stand.
    val tune: @Composable (Modifier) -> Unit = { tuneModifier ->
        if (pianoStage) {
            // Upright the flute's box, on its side the card's inside: the block stands under the toggle in either.
            val stageModifier = if (sideways) tuneModifier.fillMaxSize() else tuneModifier.fillMaxWidth().height(tuneStaffHeight(staff.scale, staff.room, staff.under))
            BoxWithConstraints(stageModifier) {
                val box = maxHeight.value
                PianoWriting(state, box, actions.onPianoStepTapped, Modifier.fillMaxSize(), pianoPlace)
                SpeedKnob(
                    bpm = metronome.config.bpm,
                    running = false,
                    onClick = onSpeed,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(y = StaffGeometry.knobTop(1f).dp),
                )
                BookButton(
                    sweet = Sweet.entries[state.openBook],
                    running = false,
                    onClick = onShelf,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(y = PianoWritingGeometry.bookTop(box).dp),
                )
            }
        } else Box(tuneModifier.fillMaxWidth()) {
            TuneStaff(
                score = state.shownScore,
                litIndex = state.litIndex,
                heldIndex = state.heldIndex,
                marks = state.marks,
                heardInstead = state.heardInstead,
                animal = animal,
                listening = state.listening,
                scale = staff.scale,
                listState = staffPlace,
                joinWaiting = state.joinWaiting,
                room = staff.room,
                selectedIndex = state.selected,
                onStepTap = actions.onStepTapped.takeUnless { running },
                leadIn = state.stones,
                writing = !running,
                under = staff.under,
                modifier = if (duet) Modifier.padding(start = PianoGeometry.PICTURE_ROOM.dp).testTag(FLUTE_LINES_TAG) else Modifier,
            )
            if (duet) {
                // The flute's picture in front of its lines, on their middle line; the knob and the book are not shown.
                InstrumentKey(
                    picture = R.drawable.ic_part_flute,
                    name = stringResource(R.string.flute_part_flute),
                    awake = !state.fluteAsleep,
                    onClick = actions.onFluteNap,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(
                            x = InstrumentKeyShift,
                            y = ((StaffGeometry.MIDDLE_LINE_Y + staff.room) * staff.scale - INSTRUMENT_KEY_HEIGHT / 2).dp,
                        )
                        .size(INSTRUMENT_KEY_WIDTH.dp, INSTRUMENT_KEY_HEIGHT.dp),
                )
            } else {
                SpeedKnob(
                    bpm = metronome.config.bpm,
                    running = running,
                    onClick = onSpeed,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(y = StaffGeometry.knobTop(staff.scale, staff.room).dp),
                )
                BookButton(
                    sweet = Sweet.entries[state.openBook],
                    running = running,
                    onClick = onShelf,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(
                            y = if (running) {
                                StaffGeometry.bookButtonTop(staff.scale, staff.room + staff.under)
                            } else {
                                StaffGeometry.writingBookTop(staff.scale, staff.room, staff.under)
                            }.dp,
                        ),
                )
            }
        }
    }
    // The 🪈 | 🎹 toggle over the writing staff (since stage 2 of the piano): 10 dp over the staff's box, 6 dp in from its right.
    val toggle: @Composable (Modifier) -> Unit = { toggleModifier ->
        PartToggle(
            chosen = state.writing,
            onPart = actions.onPart,
            modifier = toggleModifier.offset(x = -StaffGeometry.TOGGLE_RIGHT.dp, y = StaffGeometry.TOGGLE_TOP.dp),
        )
    }
    // A tap on the stage beside the notes lets the chosen step go (since 2026-11-24); a note, the knob and the book take
    // their own taps first, and a drag scrolls the staff. The running stage takes none.
    val currentOnStage by rememberUpdatedState(actions.onStageTapped)
    val stageTap = if (running) Modifier else Modifier.pointerInput(Unit) { detectTapGestures(onTap = { currentOnStage() }) }
    val keys: @Composable (Modifier, Dp, Dp) -> Unit = { keysModifier, keyHeight, keyGap ->
        FluteKeys(
            octave = state.keysOctave,
            signWaiting = state.signWaiting,
            litLetter = state.litLetter,
            restLit = state.restLit,
            eraseEnabled = state.eraseEnabled,
            eraseChosen = state.eraseChosen,
            joinWaiting = state.joinWaiting,
            joinEnabled = state.canJoin,
            actions = actions,
            modifier = keysModifier,
            keyHeight = keyHeight,
            keyGap = keyGap,
            piano = state.writing == Part.PIANO,
            stickersOpen = state.stickersOpen,
            stickerGroup = state.stickerGroup,
            stickerKeyOn = state.stickerKeyOn,
            stickersOff = state.stickersOff,
        )
    }
    val playRow: @Composable (Modifier) -> Unit = { rowModifier ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = rowModifier
                .fillMaxWidth()
                .padding(bottom = PlayShadow),
        ) {
            BigActionButton(
                icon = AppIcons.Play,
                text = stringResource(R.string.flute_play),
                color = ActionGo,
                onClick = actions.onTogglePlayback,
                enabled = state.canPlay,
                stacked = true,
                modifier = Modifier.weight(1f),
            )
            BigActionButton(
                icon = AppIcons.Microphone,
                text = stringResource(R.string.flute_your_turn),
                color = ActionListen,
                onClick = actions.onYourTurn,
                enabled = state.canListen,
                stacked = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
    // The one line while the tune runs: "Get ready: B4" through the count-in of a "Your turn" and, since 2026-11-28,
    // of Play (the note carries its raised octave, as its pill does; "Play B4" until 2026-11-28, when it stopped saying play before beat one), or,
    // once the run ended with something often wrong, that one line until Stop (2026-11-27; the old run's speed line,
    // from 2026-11-14, went with it in Task 12); else the advice.
    // One call whose words change, so a screen reader is told each new line (two calls were two lines, and the one that
    // came in place of the other was not said: the final review of 2026-12-02).
    val prompt = state.promptPitch?.let { readyPrompt(it) } ?: state.often?.let { oftenLine(it) }
    val lineText = prompt ?: AnnotatedString(state.advice.labelRes()?.let { stringResource(it) }.orEmpty())
    val line: @Composable (Boolean) -> Unit = { wrap -> AdviceLine(lineText, wrap = wrap) }
    if (sideways) {
        if (running) {
            val pictures: (@Composable () -> Unit)? = if (state.isDuet) {
                { DuetPictures(state, actions) }
            } else {
                null
            }
            FluteRunningSideways(tune = tune, line = { line(true) }, onStop = actions.onStop, pictures = pictures)
        } else {
            // The staff stands lower than the card's middle where the toggle needs that (`StaffGeometry.fit`'s drop).
            FluteWritingSideways(
                tune = { tuneModifier -> tune(if (pianoStage) tuneModifier else tuneModifier.offset(y = staff.drop.dp)) },
                toggle = toggle,
                keys = keys,
                buttons = playRow,
                stageModifier = stageTap,
            )
        }
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (fits) Modifier else Modifier.verticalScroll(rememberScrollState()))
            .padding(TabPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TabGap),
    ) {
        Stage(modifier = Modifier.fillMaxWidth().then(if (running) Modifier else Modifier.testTag(FLUTE_STAGE_TAG)).then(stageTap)) {
            Box(Modifier.fillMaxWidth()) {
                tune(Modifier)
                if (!running) toggle(Modifier.align(Alignment.TopEnd))
            }
        }
        if (running) {
            if (duet) PianoCard(state, staff.scale, staffPlace, onNap = actions.onPianoNap)
            // The keys' room: the listening room in it, and one wide Stop where Play was.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fits) Modifier.weight(1f) else Modifier.heightIn(min = AdviceLineHeight)),
            ) {
                ListenRoom(state.fingeringPitch) { line(false) }
            }
            BigActionButton(
                icon = AppIcons.Stop,
                text = stringResource(R.string.stop),
                color = ActionStop,
                onClick = actions.onStop,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = PlayShadow),
            )
        } else {
            keys(
                Modifier
                    .fillMaxWidth()
                    .then(if (fits) Modifier.weight(1f) else Modifier.height(FluteKeysMinHeight)),
                uprightKeyHeight,
                KeyGap,
            )
            playRow(Modifier)
        }
    }
}

/**
 * The room under the stage while the tune runs, where the keys were (the user's "3C" of 2026-11-10, picked from
 * drawn options). While things go right it holds one line and nothing else: "Get ready: B4", through the count-in
 * of a "Your turn", and the advice when there is some ([line], which the caller
 * builds once for both layouts). After a wrong note it shows
 * how the note that was wanted is fingered ([FluteUiState.fingeringPitch], the tuner's own diagram, named as written) over "Check
 * your fingers", until the right note is played: the heard note under the step says what came out, this says
 * what to do. Playing the tune back shows nothing here, as before. A phone on its side has the line alone, in
 * its column ([FluteRunningSideways]): the column is too narrow for the diagram.
 */
@Composable
private fun ListenRoom(fingering: WrittenPitch?, line: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ListenRoomGap)) {
        fingering?.let { pitch ->
            FingeringDiagram(pitch, Modifier.fillMaxWidth())
        }
        line()
    }
}

/** The ended run on the beat's one line: what went wrong [often], and what to try (2026-11-27). */
@Composable
private fun oftenLine(often: Often): AnnotatedString = AnnotatedString(
    stringResource(
        when (often) {
            Often.LATE -> R.string.flute_often_late
            Often.EARLY -> R.string.flute_often_early
            Often.MISSED -> R.string.flute_often_missed
        },
    ),
)

/**
 * The speed panel's bell (since 2026-11-27, the user's pick A at Gate 1): the tick on (🔔) or off (🔕), Listen to me's
 * and since 2026-11-28 the count-in's before Play, and no word; a screen reader hears "Tick while you play", a switch, on or off. A round key as tall as OK, with OK's depth.
 */
@Composable
internal fun TickBell(on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.flute_tick)
    ChunkyButton(
        onClick = { onChange(!on) },
        checked = on,
        role = Role.Switch,
        depth = BIG_ACTION_DEPTH.dp,
        modifier = modifier
            .size(BigActionHeight)
            .semantics { contentDescription = label },
    ) {
        Emoji(if (on) BELL else BELL_OFF, size = BellSize)
    }
}

private const val BELL = "🔔" // bell: the tick sounds
private const val BELL_OFF = "🔕" // bell with a slash: the tick is silent, the animal still hops

/** The bell's picture: as big in its key as the drawn icons in Play's. */
private val BellSize = 40.dp

/** "Get ready: B4" for the written note [pitch], the words from `flute_ready_prompt` and the note as written with its raised octave ([noteInWords]). */
@Composable
private fun readyPrompt(pitch: WrittenPitch): AnnotatedString = noteInWords(R.string.flute_ready_prompt, pitch)

/** The room between the fingering and the line under it. */
private val ListenRoomGap = 12.dp

/** The advice line's own height, for the short screen where the keys' room is not spread by weight. */
private val AdviceLineHeight = 28.dp

/**
 * Upright, in Play of a tune with a piano, what the tab holds besides the flute's staff: the column's padding, the flute's
 * card's padding, the piano's card, the line's least height, Stop with its shadow, and the three gaps between them.
 */
private val DuetRestHeight: Dp
    get() = TabPaddingHeight + StagePadding * 2 + TabGap * 3 + PianoGeometry.CARD.dp + AdviceLineHeight + BigActionHeight + PlayShadow

/** On a phone on its side, in Play of a tune with a piano: the two parts' pictures side by side, the column's width between them. */
@Composable
private fun DuetPictures(state: FluteUiState, actions: FluteActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(INSTRUMENT_KEYS_GAP.dp), modifier = Modifier.fillMaxWidth()) {
        InstrumentKey(
            picture = R.drawable.ic_part_flute,
            name = stringResource(R.string.flute_part_flute),
            awake = !state.fluteAsleep,
            onClick = actions.onFluteNap,
            modifier = Modifier.weight(1f).height(INSTRUMENT_KEY_HEIGHT.dp),
        )
        InstrumentKey(
            picture = R.drawable.ic_part_piano,
            name = stringResource(R.string.flute_part_piano),
            awake = !state.pianoAsleep,
            onClick = actions.onPianoNap,
            modifier = Modifier.weight(1f).height(INSTRUMENT_KEY_HEIGHT.dp),
        )
    }
}
