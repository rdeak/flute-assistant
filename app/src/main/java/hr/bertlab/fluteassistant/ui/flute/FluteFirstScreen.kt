// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_DEPTH
import hr.bertlab.fluteassistant.ui.common.BigActionButton
import hr.bertlab.fluteassistant.ui.common.BigActionTallWord
import hr.bertlab.fluteassistant.ui.common.LineLook
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysActionButton
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.Stage
import hr.bertlab.fluteassistant.ui.common.StageCorner
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabLine
import hr.bertlab.fluteassistant.ui.common.TabPadding
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.labelRes
import hr.bertlab.fluteassistant.ui.common.rememberSharedWordSize
import hr.bertlab.fluteassistant.ui.common.tourTarget
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.ActionListen
import hr.bertlab.fluteassistant.ui.theme.ActionStop
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** The first screen, for the tests. */
internal const val FIRST_SCREEN_TAG = "flute_first_screen"

/**
 * The flute tab's first screen, at rest (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The
 * first screen (upright)"; plan, Task 3): what starting a tune needs, top to bottom. The speed row with the knob alone
 * ([SpeedRow]); the page ([FlutePage]) from under it to [PageGeometry.PAGE_TO_PLAY] over Play, the tune drawn at the size
 * every running screen fits ([PageGeometry.scale]: nothing resizes when a run starts, but Listen to me of a tune with a piano,
 * a flute-only tune's page, [FluteUiState.pageHasPiano]); Play and Listen to me ([PlayRow]).
 * Below [PageGeometry.LEAST_SCALE] the screen scrolls. No key, no toggle: a tap on the lines opens writing.
 *
 * While the tune runs (since stage 3) it is the same screen in motion: the run's words stand in the speed row's place
 * ([WordsRow], since 2026-12-11; the knob and the tab faded there before), the page runs the tune ([FlutePage], the speed's
 * animal walking it), and one wide Stop ([FluteActions.onStop]) stands where Play and Listen to me were, the phone's Back
 * with it. At rest a refused file's words stand there too, until the next tap anywhere.
 *
 * On a phone on its side ([LocalSideways], since stage 5 of the redesign, 2026-12-11; plan, "Stage 5 addendum", ruling
 * R4) the same pieces stand side by side: the row and the page at the left, down to the margin, drawn at the sideways
 * scale ([PageGeometry.sidewaysInner], floor [PageGeometry.SIDEWAYS_LEAST], the piano's lines at what they need,
 * [PageGeometry.sidewaysPiano], both parts [PageGeometry.GUTTER] in); at the right, from the card's top, Play over
 * Listen to me ([SidePlayPair]) or, while the tune runs, one Stop ([SideStop]). Below the floor the left column scrolls and
 * the right one stays.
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
    // The page's score: Play's line, at rest too ([FluteUiState.pageScore], since 2026-12-16), its sizes and the page's own.
    val page = rememberPageScore(state)
    val needed = remember(page) { StaffGeometry.roomOver(page) }
    val under = remember(page) { MarkGeometry.under(page.line.items) }
    val sideways = LocalSideways.current
    val inner = if (sideways) PageGeometry.sidewaysInner(tabHeight.value) else PageGeometry.pageInner(tabHeight.value)
    // The piano's lines: Play's card upright; on its side what they need (ruling R1), worked out once a tune and a size of
    // the page: what the row of the page those lines leave draws (since 2026-12-22, [PageGeometry.sidewaysPiano]).
    val density = LocalDensity.current.density
    val pianoHeight = if (sideways) {
        remember(page, inner, needed, under, density) { PageGeometry.sidewaysPiano(page, inner, needed, under, density) }
    } else {
        PianoGeometry.CARD
    }
    val piano = pianoHeight.takeIf { state.showsPiano }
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
    val scale = PageGeometry.scale(inner, needed, under, piano, sideways)
    val fits = PageGeometry.fits(inner, needed, under, piano, sideways)
    // On its side with a piano the flute has no names row (since 2026-12-11, the user's pick A).
    val namesRow = PageGeometry.namesRow(piano, sideways)
    // Beside the piano no marks row (since 2026-12-11, the user: "give it to music").
    val marksRow = PageGeometry.marksRow(piano)
    // The row over the page and the page under it, the same upright and on its side.
    val rowAndPage: @Composable ColumnScope.() -> Unit = {
        if (words != null) {
            // One call whose words change through the run, so a screen reader is told each.
            WordsRow(words, onDismiss = actions.onRefusedSeen.takeIf { refused != null })
        } else {
            // Drawn after the page, so the tab's foot lies over the card's outline (the knob's shadow stays clear of it).
            SpeedRow(
                bpm = metronome.config.bpm,
                onSpeed = actions.onSpeedOpen,
                slot = state.openBook,
                onSlots = actions.onSlotsOpen,
                onLoad = actions.onLoadOpen,
                // On its side the words that say what a tap and a hold do stand here, the piano folded or open (since
                // 2026-12-17, the plan's Q1: a row of their own in the page would cost the flute a tenth of its size).
                words = R.string.flute_part_hint.takeIf { state.showsPartWords && sideways },
                modifier = Modifier.zIndex(1f),
            )
        }
        val pageModifier = if (fits) {
            Modifier.weight(1f)
        } else {
            // Below the least the page is as tall as what it holds, and the screen scrolls.
            Modifier.height((PageGeometry.content(scale, needed, under, piano, namesRow, sideways = sideways) + StagePadding.value * 2).dp)
        }
        // The page brings its own padding, so its tap and its swipe reach the card's edge.
        Stage(modifier = Modifier.fillMaxWidth().then(pageModifier), padding = 0.dp) {
            FlutePage(
                state, scale, staffPlace, actions, PageGeometry.wordsRow(piano, sideways), Modifier.fillMaxSize(), animal,
                pianoHeight = pianoHeight,
                gutter = if (sideways) PageGeometry.GUTTER.dp else 0.dp,
                namesRow = namesRow,
                marksRow = marksRow,
                page = page,
                needed = needed,
                under = under,
            )
        }
    }
    val leftColumn = Modifier
        .testTag(FIRST_SCREEN_TAG)
        .then(if (fits) Modifier else Modifier.verticalScroll(scroll))
    // One tree upright and on its side, the row and the page at one call site in it, so a turn moves them and never makes
    // them anew: the animal's hop goes on and a screen reader is not told the run's words again (the stage 5 review).
    // Upright the column is the whole tab, Play or Stop under the page; on its side (stage 5) Play over Listen to me, or
    // Stop, stand in a column at the right from the card's top, which stays where it is while the left scrolls.
    val margin = if (sideways) SidewaysGeometry.MARGIN.dp else 0.dp
    Row(
        horizontalArrangement = Arrangement.spacedBy(margin),
        modifier = Modifier.fillMaxSize().padding(margin),
    ) {
        Column(Modifier.weight(1f).fillMaxHeight().then(leftColumn).then(if (sideways) Modifier else Modifier.padding(TabPadding))) {
            rowAndPage()
            if (!sideways) {
                Spacer(Modifier.height(PageGeometry.PAGE_TO_PLAY.dp))
                if (running) StopRow(actions.onStop) else PlayRow(state, actions)
            }
        }
        if (sideways) {
            val column = SidewaysGeometry.columnWidth(tabHeight.value).dp
            Box(Modifier.width(column).fillMaxHeight().padding(top = PageGeometry.ROW.dp)) {
                val card = tabHeight - margin * 2 - PageGeometry.ROW.dp
                if (running) SideStop(card, column, actions.onStop) else SidePlayPair(state, actions, card, column)
            }
        }
    }
}

/**
 * Play over Listen to me on a phone on its side (since stage 5 of the redesign, 2026-12-11; the user: "maybe you can use
 * same approach as portrait has?"): beside the card, [column] wide, from its top down to its bottom, [SideButtonGap] apart
 * with their shadows under them, each half of the [card]'s height less that, their words one size on up to two balanced
 * lines ([rememberSharedWordSize]: "this can be probably in two lines so ite has same font size?").
 */
@Composable
private fun SidePlayPair(state: FluteUiState, actions: FluteActions, card: Dp, column: Dp) {
    val each = (card - SideButtonGap - BIG_ACTION_DEPTH.dp * 2) / 2
    val pair = playPair(state, actions)
    val words = pair.map { stringResource(it.word) }
    val size = rememberSharedWordSize(words, column, each, BigActionTallWord)
    Column(verticalArrangement = Arrangement.spacedBy(SideButtonGap + BIG_ACTION_DEPTH.dp)) {
        pair.forEachIndexed { index, button ->
            SidewaysActionButton(
                button.icon, words[index], button.color, button.onClick, Modifier.tourTarget(button.target),
                enabled = button.enabled, height = each, wordSize = size,
            )
        }
    }
}

/** One Stop in the column while the tune runs on its side, the [card]'s height less its shadow: the thumb finds it where Listen to me was. */
@Composable
private fun SideStop(card: Dp, column: Dp, onStop: () -> Unit) {
    val height = card - BIG_ACTION_DEPTH.dp
    val stop = stopButton(onStop)
    val text = stringResource(stop.word)
    val size = rememberSharedWordSize(listOf(text), column, height, BigActionTallWord)
    SidewaysActionButton(stop.icon, text, stop.color, stop.onClick, height = height, wordSize = size)
}

/**
 * One of the first screen's big buttons, the same upright ([PlayRow], [StopRow]) and on a phone on its side
 * ([SidePlayPair], [SideStop]): its drawn icon, its [word], its color, what it does and whether it can.
 */
private class FirstButton(
    val icon: ImageVector,
    @param:StringRes val word: Int,
    val color: Color,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    /** The part of the tour it is (since 2026-12-23). */
    val target: TourTarget? = null,
)

/** Play (green, faded while there is nothing to play) and Listen to me (blue, faded while the tune holds no note). */
private fun playPair(state: FluteUiState, actions: FluteActions) = listOf(
    FirstButton(AppIcons.Play, R.string.flute_play, ActionGo, actions.onTogglePlayback, state.canPlay, TourTarget.PLAY),
    FirstButton(AppIcons.Microphone, R.string.flute_your_turn, ActionListen, actions.onYourTurn, state.canListen, TourTarget.YOUR_TURN),
)

/** The red Stop that stands where they did while the tune runs. */
private fun stopButton(onStop: () -> Unit) = FirstButton(AppIcons.Stop, R.string.stop, ActionStop, onStop)

/** The gap between Play's shadow and Listen to me on its side, as upright between the two. */
private val SideButtonGap = 12.dp

/**
 * The row over the page (since 2026-12-10), [PageGeometry.ROW] tall: the speed knob alone at its start, its shadow
 * included, and no lift (plan, call 9), [PageGeometry.ROW_AIR] over the card (since stage 5, the user: "metronome is maybe to
 * close to border of white section?"), a tap opening the speed panel ([onSpeed]); at its end the tune's tab ([TuneTab]),
 * the open [slot]'s number, its foot on the page's top edge, [StageCorner] in from the card's end, clear of its round corner,
 * a tap on the number's half opening the slot drawer ([onSlots]) and on its 📂 half the Load drawer ([onLoad], since
 * 2026-12-11). The caller draws the row after the page, so the tab's foot covers the card's outline. While the tune runs, or a refused file's words stand, [WordsRow] takes the row's place (since 2026-12-11).
 * [words] (since 2026-12-15, on a phone on its side with a piano, where the flute has no names row): the words that say how to
 * choose a part ([PartWords]), centered between the knob, its badge included, and the tab, with no padding of their own (their
 * neighbors stand clear already), and none where they do not fit whole; nothing else in the row moves.
 */
@Composable
internal fun SpeedRow(
    bpm: Int,
    onSpeed: () -> Unit,
    slot: Int,
    onSlots: () -> Unit,
    onLoad: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes words: Int? = null,
) {
    Box(modifier.fillMaxWidth().height(PageGeometry.ROW.dp)) {
        if (words != null) {
            PartWords(
                words,
                Modifier
                    .fillMaxSize()
                    .padding(start = (StaffGeometry.CORNER_BUTTON + StaffGeometry.KNOB_BADGE_OVERHANG).dp, end = StageCorner + TuneTabWidth * 2),
                padding = 0.dp,
            )
        }
        // The robot's light, round the drum and the animal that reaches past it.
        Spacer(Modifier.align(Alignment.TopStart).size((StaffGeometry.CORNER_BUTTON + StaffGeometry.KNOB_BADGE_OVERHANG).dp).tourTarget(TourTarget.SPEED_KNOB))
        SpeedKnob(bpm = bpm, onClick = onSpeed, modifier = Modifier.align(Alignment.TopStart))
        TuneTab(
            slot = slot,
            onSlots = onSlots,
            onLoad = onLoad,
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
 * shrinking to the words' floor before a word is cut, in the text's color (the user: "feedback message is the most
 * important"); empty, the row stays. One call whose words change, so a screen reader is told each; a refusal and a run's
 * first words are said as they come ([TabLine]'s `sayOnArrival`). A refusal's words are a button to a screen reader,
 * "OK", which [onDismiss]es them (the review of 2026-12-11: they cover the knob and the tab, and a screen reader's double tap
 * reaches no watcher of fingers); a finger's tap anywhere does it for everyone else.
 */
@Composable
private fun WordsRow(words: AnnotatedString, onDismiss: (() -> Unit)?) {
    val look = LineLook(
        WordsMaxFont,
        WordFloor,
        maxLines = 2,
        height = PageGeometry.ROW.dp,
        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.15.em, lineBreak = LineBreak.Heading),
        centered = true,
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

/** [WordsRow]'s words at the most: two lines of them fill the row's 67 dp at about 28. */
private val WordsMaxFont = 28.sp

/**
 * One wide red Stop where the Play row stands while the tune runs ([onStop]), with the same shadow under it: the thumb finds
 * it where Play was.
 */
@Composable
private fun StopRow(onStop: () -> Unit) {
    val stop = stopButton(onStop)
    BigActionButton(
        icon = stop.icon,
        text = stringResource(stop.word),
        color = stop.color,
        onClick = stop.onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = BIG_ACTION_DEPTH.dp),
    )
}

/**
 * The Play row: two big buttons sharing its width, each stacking its icon over its word, "Play" and "Listen to me"
 * ([playPair]), with their shadow under them. On the first screen
 * upright; on a phone on its side the two stand over each other in the right column (`SidePlayPair`, since stage 5; under
 * the writing keys before).
 */
@Composable
internal fun PlayRow(state: FluteUiState, actions: FluteActions, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = BIG_ACTION_DEPTH.dp),
    ) {
        for (button in playPair(state, actions)) {
            BigActionButton(
                icon = button.icon,
                text = stringResource(button.word),
                color = button.color,
                onClick = button.onClick,
                enabled = button.enabled,
                stacked = true,
                modifier = Modifier.weight(1f).tourTarget(button.target),
            )
        }
    }
}
