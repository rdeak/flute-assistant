// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.Sticker
import hr.bertlab.fluteassistant.domain.edit.StickerGroup
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.ui.common.AdviceLine
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_DEPTH
import hr.bertlab.fluteassistant.ui.common.BigActionButton
import hr.bertlab.fluteassistant.ui.common.BigActionHeight
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.LocalTabZoom
import hr.bertlab.fluteassistant.ui.common.MicrophonePage
import hr.bertlab.fluteassistant.ui.common.TabGap
import hr.bertlab.fluteassistant.ui.common.rememberMicrophonePermission
import hr.bertlab.fluteassistant.ui.metronome.MetronomeStage
import hr.bertlab.fluteassistant.ui.metronome.MetronomeStageColumn
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.metronome.closesTempoWheel
import hr.bertlab.fluteassistant.ui.metronome.rememberTempoWheelState
import hr.bertlab.fluteassistant.ui.theme.ActionGo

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
            onWriteOpen = viewModel::openWriting,
            onWriteDone = viewModel::closeWriting,
            onPianoStepTapped = viewModel::onPianoStepTapped,
            onYourTurn = {
                if (mic.isGranted()) {
                    viewModel.startListening()
                } else {
                    viewModel.askingMic()
                    mic.request()
                }
            },
            onStop = viewModel::stopRun,
            onBpmChange = viewModel::setBpm,
            onTimeSignatureChange = viewModel::setTimeSignature,
            onSpeedOpen = viewModel::openSpeed,
            onSpeedDone = viewModel::closeSpeed,
            onTick = viewModel::setTick,
            onSlotsOpen = viewModel::openSlots,
            onSlot = viewModel::chooseSlot,
            onDrawerDismiss = viewModel::dismissDrawer,
            onRefusedSeen = viewModel::dismissRefused,
            onRequestMic = {
                viewModel.askingMic()
                mic.request()
            },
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
    /** A tap on the first screen's lines (since 2026-12-10): writing opens with that part chosen. */
    val onWriteOpen: (Part) -> Unit = {},
    /** ✓ OK or the phone's Back on the writing screen: the first screen again. */
    val onWriteDone: (WriteDone) -> Unit = {},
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
    /** The tune's tab, or the book button (while a tune runs, and on a phone on its side), was tapped: the slot drawer opens. */
    val onSlotsOpen: () -> Unit = {},
    /** A tile of the slot drawer was tapped (its index): that slot opens and the drawer closes. */
    val onSlot: (Int) -> Unit = {},
    /** The phone's Back, a swipe down or a tap outside closed the drawer: nothing changes. */
    val onDrawerDismiss: () -> Unit = {},
    /** The next tap anywhere after a refused file, at its lift: its line goes (since 2026-12-10). */
    val onRefusedSeen: () -> Unit = {},
    /** The microphone card, while [FluteUiState.micDenied]: Yes, Settings and Not now. */
    val onRequestMic: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onMicDismiss: () -> Unit = {},
)

/**
 * The whole flute tab. Upright and at rest it is two screens since 2026-12-10, which [FluteUiState.view] chooses: the first
 * screen ([FirstScreen]: the knob, the page and the Play row) and the writing screen ([WritingScreen]: the toggle, ✓ OK,
 * the box and the keys). On a phone on its side it is one screen, as before, top to bottom: a stage with the child's tune on a staff ([TuneStaff]: the
 * playing step, or the held one, ringed in yellow, the held one growing in a yellow band over its
 * notes and its names) with every note's name in a pill right under it, in the same room, so
 * notes and names line up and scroll together, under the names the row of what each note earned
 * in the last "Your turn", and over the staff's top left the [SpeedKnob], the
 * metronome's animal for the tempo in [metronome], where printed music writes the tempo, and under
 * the clef, beside the names, the [BookButton], the sweet of the open book ([FluteUiState.openBook]),
 * whose tap is [FluteActions.onSlotsOpen]; then [FluteKeys]: the octave pills, the seven letter keys and the tools'
 * row with the erase key ([FluteActions.onEraseLast], off, a grey key, while the tune is empty) at its end, taking the height
 * left, and the Play row: two big buttons sharing its width, each stacking its icon over its
 * word, "Play" (green, [FluteActions.onTogglePlayback], faded while the tune is empty) and "Your turn" (blue,
 * [FluteActions.onYourTurn], faded while the tune holds no note).
 *
 * While the tune runs ([FluteUiState.isRunning]: Play, or Your turn with the microphone open, or a
 * Your turn that ended with its one line, the microphone closed, until Stop) upright it is the first screen in motion
 * (since stage 3 of 2026-12-10, [FirstScreen], whatever screen was open): the run's words in the knob's and the tab's row
 * (since 2026-12-11; the two faded there before, and the line stood under the names), the page at its own size with the
 * names drawn and the knob's animal walking the staff ([StaffAnimal]: over the playing step, or in Your turn where the
 * run's tick put it, hopping on to each beat's place on each click), and one wide red Stop ([FluteActions.onStop]) where Play was, so the thumb finds it. On its side the keys and the sponge go
 * away and the staff is drawn a third bigger ([RunningStaffScale]; a tune above c³ a little less,
 * [StaffGeometry.runningScale]), the knob empty and inert and the book button faded and inert, with the line and Stop in
 * the column. The marks stay when the run ends. The microphone's permission is the stateful entry's business ([FluteActions.onRequestMic],
 * [FluteActions.onOpenSettings], [FluteActions.onMicDismiss] serve the microphone card while [FluteUiState.micDenied]).
 *
 * A tap on the knob ([FluteActions.onSpeedOpen]) swaps all of that, in place, for the metronome tab's own
 * [MetronomeStage] (the beat bubbles with their − and +, the tempo ring with its wheel, set
 * through [FluteActions.onTimeSignatureChange] and [FluteActions.onBpmChange]) and one big green OK. OK ([FluteActions.onSpeedDone])
 * is the way back, as on the notes tab's picker; the panel is [FluteView.SPEED], so it survives rotation. The panel
 * lays out as the metronome tab does, shrinking its ring to a short screen and scrolling only
 * below the metronome's own least height ([MetronomeStageColumn]).
 *
 * A tap on the tune's tab on the first screen, or on the book button ([FluteActions.onSlotsOpen]), opens the slot drawer
 * ([SlotDrawer], since 2026-12-10; the shelf screen before): the six slots ([FluteUiState.shelf]) rise from the tab's foot
 * over whatever screen is shown, the open one's cover in the chosen colour (`FluteColors.chosen`). A tap on a tile is
 * [FluteActions.onSlot] with its index, the open one's too; Back, a swipe down and a tap outside are
 * [FluteActions.onDrawerDismiss], which changes nothing. The drawer is the view model's ([FluteUiState.drawer]), so it
 * stays open while the phone turns; while it is open the screen under it is silent to a screen reader and takes no tap.
 *
 * A file opened with the app goes into the open slot at once (since 2026-12-10, the view model's): the first screen shows
 * it, with any drawer closed. A refused file's words ([FluteUiState.refused]) stand where the run's do, upright in the row
 * over the page (since 2026-12-11), on its side in the column over Play ([RefusalLine]), until the next tap anywhere: a watcher at the root sees the finger before anything under it
 * does, takes nothing from it, and when every finger is up the line goes ([FluteActions.onRefusedSeen]), so no key moves
 * under a finger and the tap does what it does. What a screen reader's double tap does, which is no finger, the view
 * model sees: an act that changes the screen or starts something takes the line away too.
 *
 * On a phone on its side ([LocalSideways]) the same pieces stand side by side: [FluteWritingSideways],
 * [FluteRunningSideways] and [FluteSpeedSideways]. The screen shown is the view model's ([FluteUiState.view], since
 * 2026-12-10), so a panel stays open while the phone turns.
 *
 * The phone's Back is each of these screens' own way back: an open drawer closes first, then OK on the speed panel (an
 * open tempo wheel closes first), Not now on the microphone card, Stop while the tune runs, ✓ OK on the writing screen
 * (since 2026-12-10). On the first screen it is the phone's, and leaves the app.
 */
@Composable
fun FluteContent(
    state: FluteUiState,
    metronome: MetronomeUiState,
    actions: FluteActions,
    modifier: Modifier = Modifier,
) {
    // The staff's places, the flute row's and the piano's writing row's, kept here above every screen and the turn (plan,
    // call 14): the staff keeps its place from the first screen into writing and back, through Play and Stop and a turn,
    // and never scrolls in again from its start.
    val staffPlace = rememberRowPlace()
    val pianoPlace = rememberLazyListState()
    // The next tap anywhere takes a refused file's line away (plan, call 12): seen before the screen under it and never
    // taken, so the tap still does what it does; gone at the lift.
    val refused by rememberUpdatedState(state.refused != null)
    val onRefusedSeen by rememberUpdatedState(actions.onRefusedSeen)
    val drawerOpen = state.drawer != null

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    // Seen by this finger only if it showed as the finger went down; it goes when every finger is up (the
                    // final review of stage 2: gone at the down, the keys on its side took its room back under the finger).
                    val showing = refused
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                    if (showing && refused) onRefusedSeen()
                }
            },
    ) {
        val tabHeight = maxHeight
        // While a drawer is open the screen under it says nothing to a screen reader (the scrim takes its taps).
        Box(if (drawerOpen) Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) {
            when {
                // The phone said no to the microphone: the tuner's card in the tab's place, with its quiet "Not now" as the way back.
                state.micDenied -> MicrophonePage(state.micBlocked, actions.onRequestMic, actions.onOpenSettings, actions.onMicDismiss)
                state.view == FluteView.SPEED -> SpeedPanel(
                    metronome = metronome,
                    tick = state.tick,
                    actions = actions,
                    tabHeight = tabHeight,
                    onDone = actions.onSpeedDone,
                )
                // On its side today's screens, writing and running (until stage 5).
                LocalSideways.current -> TuneAndKeys(
                    state = state,
                    metronome = metronome,
                    actions = actions,
                    tabHeight = tabHeight,
                    onSpeed = actions.onSpeedOpen,
                    onSlots = actions.onSlotsOpen,
                    staffPlace = staffPlace,
                    pianoPlace = pianoPlace,
                )
                // Upright a run is the first screen in motion (since stage 3), whatever screen was open: one begun on its
                // side over writing comes upright on the page.
                state.view == FluteView.WRITING && !state.isRunning -> WritingScreen(
                    state = state,
                    actions = actions,
                    tabHeight = tabHeight,
                    staffPlace = staffPlace,
                    pianoPlace = pianoPlace,
                )
                else -> FirstScreen(
                    state = state,
                    metronome = metronome,
                    actions = actions,
                    tabHeight = tabHeight,
                    staffPlace = staffPlace,
                )
            }
        }
        // Composed last: it stands over every screen, and its Back is asked before theirs (the last handler added is asked
        // first; writing, which a turn can compose after it, turns its own off while a drawer is open).
        if (state.drawer == FluteDrawer.SLOTS) {
            SlotDrawer(books = state.shelf, openBook = state.openBook, onSlot = actions.onSlot, onDismiss = actions.onDrawerDismiss)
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
 * The tab on a phone on its side, where the redesign of 2026-12-10 has not reached yet (stage 5): the tune on its staff
 * with the keys and the Play row while the child writes, and the line, the picture keys of a duet and one wide Stop while
 * the tune runs. Upright the first screen ([FirstScreen], at rest and, since stage 3, running) and the writing screen
 * ([WritingScreen]) stand in its place. [onSpeed] and [onSlots] are the knob's and the book button's taps; [staffPlace] and
 * [pianoPlace] the rows' places, kept above every screen ([FluteContent]).
 */
@Composable
private fun TuneAndKeys(
    state: FluteUiState,
    metronome: MetronomeUiState,
    actions: FluteActions,
    tabHeight: Dp,
    onSpeed: () -> Unit,
    onSlots: () -> Unit,
    staffPlace: RowPlace,
    pianoPlace: LazyListState,
) {
    val zoom = LocalTabZoom.current
    val running = state.isRunning
    // Back is Stop while the tune runs; while the child writes it is the phone's, and leaves the app.
    BackHandler(enabled = running, onBack = actions.onStop)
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
    val staff = StaffGeometry.fit(running, sideways = true, zoom, tabHeight.value, needed, StaffGeometry.TOTAL_HEIGHT, top, under, fermataTop)
    val animal = rememberStaffAnimal(state, metronome.config.bpm, running)
    // The pieces both shapes show, so upright and sideways can only differ in where they stand.
    val tune: @Composable (Modifier) -> Unit = { tuneModifier ->
        if (pianoStage) {
            // On its side (upright the writing screen draws it since 2026-12-10, with no knob and no book): the card's
            // inside, the block under the toggle.
            BoxWithConstraints(tuneModifier.fillMaxSize()) {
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
                    onClick = onSlots,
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
                place = staffPlace,
                joinWaiting = state.joinWaiting,
                room = staff.room,
                selectedIndex = state.selected,
                onStepTap = actions.onStepTapped.takeUnless { running },
                leadIn = state.stones,
                writing = !running,
                under = staff.under,
            )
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
                onClick = onSlots,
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
    val keys: @Composable (Modifier, WritingKeysGeometry.Sizes, Dp) -> Unit = { keysModifier, sizes, keyGap ->
        WritingKeys(state, actions, keysModifier, sizes, keyGap)
    }
    val playRow: @Composable (Modifier) -> Unit = { rowModifier -> PlayRow(state, actions, rowModifier) }
    // The one line while the tune runs on its side, the ended run's words with it (upright the first screen's words row
    // says them, `FirstScreen`'s `WordsRow`). One call whose words change, so a screen reader is told each new line (two calls were two lines, and the one that came in
    // place of the other was not said: the final review of 2026-12-02).
    val lineText = runningLine(state)
    if (running) {
        val pictures: (@Composable () -> Unit)? = if (state.isDuet) {
            { DuetPictures(state, actions) }
        } else {
            null
        }
        FluteRunningSideways(tune = tune, line = { AdviceLine(lineText, wrap = true) }, onStop = actions.onStop, pictures = pictures)
    } else {
        // The staff stands lower than the card's middle where the toggle needs that (`StaffGeometry.fit`'s drop).
        FluteWritingSideways(
            tune = { tuneModifier -> tune(if (pianoStage) tuneModifier else tuneModifier.offset(y = staff.drop.dp)) },
            toggle = toggle,
            keys = keys,
            buttons = playRow,
            stageModifier = stageTap,
            notice = state.refused?.let { refusal -> { noticeModifier -> RefusalLine(refusal, noticeModifier) } },
        )
    }
}

/**
 * The keys as the child writes with them, on the writing screen and on a phone on its side: the octave pills, the letters and
 * the tools, for the part [FluteUiState.writing] says, the sticker key's face when it is open, at [sizes] ([WritingKeysGeometry]).
 */
@Composable
internal fun WritingKeys(state: FluteUiState, actions: FluteActions, modifier: Modifier, sizes: WritingKeysGeometry.Sizes, keyGap: Dp) {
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
        sizes = sizes,
        modifier = modifier,
        keyGap = keyGap,
        piano = state.writing == Part.PIANO,
        stickersOpen = state.stickersOpen,
        stickerGroup = state.stickerGroup,
        stickerKeyOn = state.stickerKeyOn,
        stickersOff = state.stickersOff,
    )
}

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
