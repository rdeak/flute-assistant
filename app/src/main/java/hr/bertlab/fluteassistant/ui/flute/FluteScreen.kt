// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_DEPTH
import hr.bertlab.fluteassistant.ui.common.BigActionButton
import hr.bertlab.fluteassistant.ui.common.BigActionHeight
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.LocalSideways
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
 * the phone will not ask again). The tab never asks for the microphone on its own; only the button does. The Load drawer's
 * 🌍 opens the website's tunes page in the browser and its 📂 calls [onOpenFile], Android's own file picker
 * (`MainActivity`'s; since 2026-12-11, `rememberLoadWays`).
 */
@Composable
fun FluteScreen(
    state: FluteUiState,
    viewModel: FluteViewModel,
    metronome: MetronomeUiState,
    onOpenFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mic = rememberMicrophonePermission(viewModel::onMicResult)
    LifecycleStartEffect(Unit) {
        viewModel.enterTab()
        onStopOrDispose { viewModel.leaveTab() }
    }
    val ways = rememberLoadWays(
        pick = viewModel::pickLoad,
        libraryOpened = { viewModel.logLibraryOpen(opened = it) },
        openFile = onOpenFile,
    )
    val actions = remember(viewModel, mic, ways) {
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
            onClefTapped = viewModel::onClefTapped,
            onBarTapped = viewModel::onBarTapped,
            onStageTapped = viewModel::onStageTapped,
            onTogglePlayback = viewModel::togglePlayback,
            onFluteNap = viewModel::onFluteNap,
            onPianoNap = viewModel::onPianoNap,
            onPianoOpen = viewModel::openPiano,
            onPianoFold = viewModel::foldPiano,
            onClearAsk = viewModel::askClear,
            onClear = viewModel::clear,
            onClearKeep = viewModel::keepTune,
            onPart = viewModel::onPart,
            onWriteOpen = viewModel::openWriting,
            onWriteDone = viewModel::closeWriting,
            onPianoStepTapped = viewModel::onPianoStepTapped,
            onPartMove = viewModel::onPartMove,
            onPartSettled = viewModel::onPartSettled,
            onPartClear = viewModel::onPartClear,
            onPartFrom = viewModel::onPartFrom,
            onPartTo = viewModel::onPartTo,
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
            onLoadOpen = viewModel::openLoad,
            onLoadWeb = ways.web,
            onLoadFile = ways.file,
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
 * How a part was chosen, as `flute.part_choose` logs it (lowercase; since 2026-12-15): a long press and its drag, one of the two
 * handles, or a screen reader's "Choose a part from here" and "End the part here".
 */
enum class PartHow { HOLD, HANDLE, READER }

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
    /** The ⌒ key: the next note is joined to the step before the caret (since 2026-11-16; the last one until 2026-12-12). */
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
     * 🧽, with the part its hold began under (since stage 2 of the piano): a hold carried over the other instrument tab erases nothing.
     * Answers whether the hold may go on: false when the press only dropped a waiting ⌒, ♯♭ or the sticker face.
     */
    val onEraseLast: (Part) -> Boolean = { true },
    /**
     * A tap on a step of the writing staff, its index (since 2026-11-24): the caret goes after it, or, when it stands
     * there already, the step is chosen for the keys to change; the chosen step is let go (since 2026-12-12).
     */
    val onStepTapped: (Int) -> Unit = {},
    /** A tap on the writing staff's clef or time figures (since 2026-12-12): the caret before the first step. */
    val onClefTapped: () -> Unit = {},
    /**
     * A tap on a bar line of the writing staff, with the index of the step or breath before it (since 2026-12-12): the tap on that
     * step (the caret after it; since 2026-12-15 a second tap there chooses it).
     */
    val onBarTapped: (Int) -> Unit = {},
    /** A tap on the stage beside the notes: the chosen step is let go (since 2026-11-24) and the caret goes to the end (since 2026-12-12). */
    val onStageTapped: () -> Unit = {},
    /** An instrument tab, 🪈 or 🎹, on the writing card (the 🪈 | 🎹 toggle until 2026-12-11): the keys write that part (since stage 2 of the piano). */
    val onPart: (Part) -> Unit = {},
    /** A tap on the first screen's lines (since 2026-12-10): writing opens with that part chosen. */
    val onWriteOpen: (Part) -> Unit = {},
    /** ✓ OK or the phone's Back on the writing screen: the first screen again. */
    val onWriteDone: (WriteDone) -> Unit = {},
    /**
     * A tap on a step of the piano's part, with 🎹 chosen, its index (since 2026-12-15 as the flute's): it sounds, a chord
     * whole, and the caret goes after it, or, when it stands there already, the step is chosen for the keys to change; the
     * chosen step is let go.
     */
    val onPianoStepTapped: (Int) -> Unit = {},
    /**
     * The first screen's long press and the drag that follows it, or a handle's drag (since 2026-12-15, spec
     * `2026-12-15-flute-play-a-part-design.md`, "Choosing it"): the part chosen runs from the step held to the step under the
     * finger, in either order (their indexes). The band follows the finger, so nothing is logged yet.
     */
    val onPartMove: (Int, Int) -> Unit = { _, _ -> },
    /** The finger lifted: the part stands as the gesture left it, [PartHow] says which gesture, and `flute.part_choose` logs it. */
    val onPartSettled: (PartHow) -> Unit = {},
    /** The ✕ on the band: the part is cleared. */
    val onPartClear: () -> Unit = {},
    /** A screen reader's "Choose a part from here" on a step, its index: the part runs from it to the part's last step, else is that step. */
    val onPartFrom: (Int) -> Unit = {},
    /** A screen reader's "End the part here" on a step, its index: the part runs from its first step to it. */
    val onPartTo: (Int) -> Unit = {},
    /** Play. */
    val onTogglePlayback: () -> Unit = {},
    /** Play's flute picture tapped: it falls asleep or wakes (since 2026-12-08). */
    val onFluteNap: () -> Unit = {},
    /** Play's piano picture tapped: it falls asleep or wakes. */
    val onPianoNap: () -> Unit = {},
    /** The folded piano's strip was tapped (since 2026-12-17): [reader] is a screen reader's click. */
    val onPianoOpen: (reader: Boolean) -> Unit = {},
    /** The open piano's ▴ was tapped (since 2026-12-17): [reader] is a screen reader's click. */
    val onPianoFold: (reader: Boolean) -> Unit = {},
    /** A 🗑️ of the first screen was tapped (since 2026-12-17): its drawer asks before [ClearWhat] is erased. */
    val onClearAsk: (ClearWhat) -> Unit = {},
    /** The clear drawer's 🗑️ Erase. */
    val onClear: () -> Unit = {},
    /** The clear drawer's ↩️ Keep. */
    val onClearKeep: () -> Unit = {},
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
    /** The tune's tab was tapped (the book button too, on a phone on its side, until 2026-12-11): the slot drawer opens. */
    val onSlotsOpen: () -> Unit = {},
    /** The tune's tab's 📂 was tapped (since 2026-12-11): the Load drawer opens. */
    val onLoadOpen: () -> Unit = {},
    /** The Load drawer's 🌍 was tapped (since 2026-12-11): the drawer closes and the website's tunes page opens in the browser. */
    val onLoadWeb: () -> Unit = {},
    /** The Load drawer's 📂 was tapped (since 2026-12-11): the drawer closes and Android's file picker opens. */
    val onLoadFile: () -> Unit = {},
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
 * The whole flute tab: two screens at rest since 2026-12-10 (on a phone on its side since stage 5 of the redesign,
 * 2026-12-11), which [FluteUiState.view] chooses: the first screen ([FirstScreen]: the knob and the tune's tab, the page, and
 * Play with Listen to me) and the writing screen ([WritingScreen]: the instrument tabs and ✓ OK, the child's tune on a staff
 * or, under 🎹, the piano's writing stage, and [FluteKeys]). The staff ([TuneStaff]) rings the playing step, or the held one,
 * in yellow, the held one growing in a yellow band over its notes and its names, with every note's name in a pill right
 * under it, in the same room, so notes and names line up and scroll together, and under the names the row of what each
 * note earned in the last "Your turn". The keys: the octave pills, the seven letter keys and the tools' row with the erase
 * key ([FluteActions.onEraseLast], off, a grey key, while the tune is empty) at its end. Play ([FluteActions.onTogglePlayback])
 * is faded while the tune is empty and Listen to me ([FluteActions.onYourTurn]) while it holds no note.
 *
 * While the tune runs ([FluteUiState.isRunning]: Play, or Your turn with the microphone open, or a
 * Your turn that ended by itself, the microphone closed, until Stop: with or without its one line since 2026-12-11) it is the first screen in motion (upright since
 * stage 3 of 2026-12-10, on its side since stage 5; [FirstScreen], whatever screen was open): the run's words in the knob's and the tab's row
 * (since 2026-12-11; the two faded there before, and the line stood under the names), the page at its own size with the
 * names drawn and the knob's animal walking the staff ([StaffAnimal]: over the playing step, or in Your turn where the
 * run's tick put it, hopping on to each beat's place on each click), and one red Stop ([FluteActions.onStop]) where Play was,
 * so the thumb finds it (on its side it fills the column). The marks stand on a run's screen alone, its ended screen too,
 * and go at Stop (since 2026-12-11). The microphone's permission is the stateful entry's business ([FluteActions.onRequestMic],
 * [FluteActions.onOpenSettings], [FluteActions.onMicDismiss] serve the microphone card while [FluteUiState.micDenied]).
 *
 * A tap on the knob ([FluteActions.onSpeedOpen]) swaps all of that, in place, for the metronome tab's own
 * [MetronomeStage] (the beat bubbles with their − and +, the tempo ring with its wheel, set
 * through [FluteActions.onTimeSignatureChange] and [FluteActions.onBpmChange]) and one big green OK. OK ([FluteActions.onSpeedDone])
 * is the way back, as on the notes tab's picker; the panel is [FluteView.SPEED], so it survives rotation. The panel
 * lays out as the metronome tab does, shrinking its ring to a short screen and scrolling only
 * below the metronome's own least height ([MetronomeStageColumn]).
 *
 * A tap on the tune's tab on the first screen ([FluteActions.onSlotsOpen]) opens the slot drawer
 * ([SlotDrawer], since 2026-12-10; the shelf screen before): the six slots ([FluteUiState.shelf]) rise from the tab's foot
 * over whatever screen is shown, the open one's cover in the chosen colour (`FluteColors.chosen`). A tap on a tile is
 * [FluteActions.onSlot] with its index, the open one's too; Back, a swipe down and a tap outside are
 * [FluteActions.onDrawerDismiss], which changes nothing. The drawer is the view model's ([FluteUiState.drawer]), so it
 * stays open while the phone turns; while it is open the screen under it is silent to a screen reader and takes no tap.
 *
 * A tap on the tab's 📂 ([FluteActions.onLoadOpen], since 2026-12-11) opens the Load drawer ([LoadDrawer]) the same way: one
 * line naming the open slot's number and two tiles, the website's tunes ([FluteActions.onLoadWeb]) and a file on the phone
 * ([FluteActions.onLoadFile]), which `LoadWays` wires to the browser and to Android's file picker; Back, a swipe down and a
 * tap outside are [FluteActions.onDrawerDismiss].
 *
 * A file opened with the app goes into the open slot at once (since 2026-12-10, the view model's): the first screen shows
 * it, with any drawer closed. A refused file's words ([FluteUiState.refused]) stand where the run's do, in the row over the
 * page (upright since 2026-12-11, on its side since stage 5; in the column over Play before, `RefusalLine`), until the next tap anywhere: a watcher at the root sees the finger before anything under it
 * does, takes nothing from it, and when every finger is up the line goes ([FluteActions.onRefusedSeen]), so no key moves
 * under a finger and the tap does what it does. What a screen reader's double tap does, which is no finger, the view
 * model sees: an act that changes the screen or starts something takes the line away too.
 *
 * On a phone on its side ([LocalSideways]) the first screen and writing arrange themselves (since stage 5 of the redesign;
 * `TuneAndKeys` built writing and Play there until then) and the speed panel is [FluteSpeedSideways]. The screen shown is
 * the view model's ([FluteUiState.view], since 2026-12-10), so a panel stays open while the phone turns.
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
                // A run is the first screen in motion (upright since stage 3, on its side since stage 5), whatever screen was
                // open; each screen arranges itself on its side.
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
        when (state.drawer) {
            FluteDrawer.SLOTS -> SlotDrawer(books = state.shelf, openBook = state.openBook, onSlot = actions.onSlot, onDismiss = actions.onDrawerDismiss)
            FluteDrawer.LOAD -> LoadDrawer(
                slot = state.openBook,
                onWeb = actions.onLoadWeb,
                onFile = actions.onLoadFile,
                onDismiss = actions.onDrawerDismiss,
            )
            FluteDrawer.CLEAR_ALL, FluteDrawer.CLEAR_PIANO -> ClearDrawer(
                what = ClearWhat.entries.first { it.drawer == state.drawer },
                onErase = actions.onClear,
                onKeep = actions.onClearKeep,
                onDismiss = actions.onDrawerDismiss,
            )
            null -> Unit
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
 * The keys as the child writes with them, on the writing screen upright and on its side: the octave pills, the letters and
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
        eraseBeforeCaret = state.eraseBeforeCaret,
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

