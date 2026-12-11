// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.offset
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.StageCorner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_DEPTH
import hr.bertlab.fluteassistant.ui.common.BigActionButton
import hr.bertlab.fluteassistant.ui.common.Stage
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabPadding
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.ActionListen
import hr.bertlab.fluteassistant.ui.theme.ActionStop
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.ui.common.TabLine
import hr.bertlab.fluteassistant.ui.common.LineLook
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.labelRes
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** The first screen, for the tests. */
internal const val FIRST_SCREEN_TAG = "flute_first_screen"

/**
 * The flute tab's first screen, upright, at rest (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The
 * first screen (upright)"; plan, Task 3): what starting a tune needs, top to bottom. The speed row with the knob alone
 * ([SpeedRow]); the page ([FlutePage]) from under it to [PageGeometry.PAGE_TO_PLAY] over Play, the tune drawn at the size
 * every running screen fits ([PageGeometry.scale]: nothing resizes when a run starts, but Listen to me of a tune with a piano,
 * a flute-only tune's page, [FluteUiState.showsPiano]); Play and Listen to me ([PlayRow]).
 * Below [PageGeometry.LEAST_SCALE] the screen scrolls. No key, no toggle: a tap on the lines opens writing.
 *
 * While the tune runs (since stage 3) it is the same screen in motion: the run's words stand in the speed row's place
 * ([WordsRow], since 2026-12-11; the knob and the tab faded there before), the page runs the tune ([FlutePage], the speed's
 * animal walking it), and one wide Stop ([FluteActions.onStop]) stands where Play and Listen to me were, the phone's Back
 * with it. At rest a refused file's words stand there too, until the next tap anywhere.
 *
 * [tabHeight] is the tab's; [staffPlace] the flute row's place, kept above every screen so the staff keeps its place into
 * writing and back.
 */
@Composable
internal fun FirstScreen(
    state: FluteUiState,
    metronome: MetronomeUiState,
    actions: FluteActions,
    tabHeight: Dp,
    staffPlace: RowPlace,
) {
    val needed = remember(state.shownScore) { StaffGeometry.roomOver(state.tune) }
    val under = remember(state.shownScore) { MarkGeometry.under(state.tune) }
    val piano = state.showsPiano
    val running = state.isRunning
    // Back is Stop while the tune runs; at rest it is the phone's, and leaves the app.
    BackHandler(enabled = running, onBack = actions.onStop)
    val animal = rememberStaffAnimal(state, metronome.config.bpm, running)
    // The words over the page: the run's while it runs, else a refused file's, else none and the knob and the tab.
    val refused = state.refused?.takeUnless { running }
    val words = when {
        running -> runningLine(state)
        refused != null -> AnnotatedString(stringResource(refused.labelRes()))
        else -> null
    }
    // Words that come stand in view: a screen scrolled down to reach Play goes back to its top (the review of 2026-12-11).
    val scroll = rememberScrollState()
    val showsWords = words != null
    LaunchedEffect(showsWords) { if (showsWords) scroll.scrollTo(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val inner = PageGeometry.pageInner(tabHeight.value)
        val scale = PageGeometry.scale(inner, needed, under, piano)
        val fits = PageGeometry.fits(inner, needed, under, piano)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag(FIRST_SCREEN_TAG)
                .then(if (fits) Modifier else Modifier.verticalScroll(scroll))
                .padding(TabPadding),
        ) {
            if (words != null) {
                // One call whose words change through the run, so a screen reader is told each.
                WordsRow(words, onDismiss = actions.onRefusedSeen.takeIf { refused != null && !running })
            } else {
                // Drawn after the page, so the tab's foot lies over the card's outline (the knob's shadow stays clear of it).
                SpeedRow(
                    bpm = metronome.config.bpm,
                    onSpeed = actions.onSpeedOpen,
                    sweet = Sweet.entries[state.openBook],
                    onSlots = actions.onSlotsOpen,
                    modifier = Modifier.zIndex(1f),
                )
            }
            val pageModifier = if (fits) {
                Modifier.weight(1f)
            } else {
                // Below the least the page is as tall as what it holds, and the screen scrolls.
                Modifier.height((PageGeometry.content(scale, needed, under, piano) + StagePadding.value * 2).dp)
            }
            // The page brings its own padding, so its tap and its swipe reach the card's edge.
            Stage(modifier = Modifier.fillMaxWidth().then(pageModifier), padding = 0.dp) {
                FlutePage(state, scale, staffPlace, actions, Modifier.fillMaxSize(), animal)
            }
            Spacer(Modifier.height(PageGeometry.PAGE_TO_PLAY.dp))
            if (running) StopRow(actions.onStop) else PlayRow(state, actions)
        }
    }
}

/**
 * The row over the page (since 2026-12-10): the speed knob alone at its start, [PageGeometry.SPEED_ROW] tall, its shadow
 * included, and no lift (plan, call 9), a tap opening the speed panel ([onSpeed]); at its end the tune's tab ([TuneTab]),
 * the open slot's [sweet], its foot on the page's top edge, [StageCorner] in from the card's end, clear of its round corner,
 * a tap opening the slot drawer ([onSlots]). The caller draws the row after the page, so the tab's foot covers the card's
 * outline. While the tune runs, or a refused file's words stand, [WordsRow] takes the row's place (since 2026-12-11).
 */
@Composable
internal fun SpeedRow(
    bpm: Int,
    onSpeed: () -> Unit,
    sweet: Sweet,
    onSlots: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().height(PageGeometry.SPEED_ROW.dp)) {
        SpeedKnob(bpm = bpm, onClick = onSpeed, modifier = Modifier.align(Alignment.TopStart))
        TuneTab(
            sweet = sweet,
            onSlots = onSlots,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = StageCorner)
                .offset(y = OutlineWidth),
        )
    }
}

/**
 * The first screen's words (since 2026-12-11, the user's pick of the drawn top row: "keep that line position across every
 * screen", after "Get ready" on a duet's band read as the piano's), in the speed row's room over the page, the knob and the
 * tab gone: while the tune runs the run's ([runningLine]: "🪈 Get ready: B4", Listen to me's tips, the ended run's until
 * Stop), at rest a refused file's until the next tap. The row's whole width, up to 28 sp on up to two balanced lines,
 * shrinking to the words' floor before a word is cut, in the text's colour (the user: "feedback message is the most
 * important"); empty, the row stays. One call whose words change, so a screen reader is told each; a refusal and a run's
 * first words are said as they come ([TabLine]'s `sayOnArrival`). A refusal's words are a button to a screen reader,
 * "OK", which [onDismiss]es them (the review of 2026-12-11: they cover the knob and the tab, and a screen reader's double tap
 * reaches no watcher of fingers); a finger's tap anywhere does it for everyone else.
 */
@Composable
private fun WordsRow(words: AnnotatedString, onDismiss: (() -> Unit)?) {
    val look = LineLook(
        WordsMaxFont,
        WordFloor.asTextSize(),
        maxLines = 2,
        height = PageGeometry.SPEED_ROW.dp,
        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.15.em, lineBreak = LineBreak.Heading),
        centred = true,
    )
    TabLine(
        shown = words,
        spoken = words.text,
        bounces = false,
        look = look,
        modifier = Modifier.fillMaxWidth(),
        color = FluteTheme.colors.text,
        sayOnArrival = true,
        onClick = onDismiss,
        onClickLabel = onDismiss?.let { stringResource(R.string.speed_done) },
    )
}

/** [WordsRow]'s words at the most: two lines of them fill the speed row's 59 dp at about 25. */
private val WordsMaxFont = 28.sp

/**
 * One wide red Stop where the Play row stands while the tune runs ([onStop]), with the same shadow under it: the thumb finds
 * it where Play was.
 */
@Composable
private fun StopRow(onStop: () -> Unit) {
    BigActionButton(
        icon = AppIcons.Stop,
        text = stringResource(R.string.stop),
        color = ActionStop,
        onClick = onStop,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = BIG_ACTION_DEPTH.dp),
    )
}

/**
 * The Play row: two big buttons sharing its width, each stacking its icon over its word, "Play" (green,
 * [FluteActions.onTogglePlayback], faded while there is nothing to play) and "Listen to me" (blue,
 * [FluteActions.onYourTurn], faded while the tune holds no note), with their shadow under them. On the first screen
 * upright, and under the keys on a phone on its side.
 */
@Composable
internal fun PlayRow(state: FluteUiState, actions: FluteActions, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = BIG_ACTION_DEPTH.dp),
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
