// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.ui.common.AdviceLine
import hr.bertlab.fluteassistant.ui.common.AnnouncedLine
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.FingeringDiagram
import hr.bertlab.fluteassistant.ui.common.LineLook
import hr.bertlab.fluteassistant.ui.common.LineText
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.labelRes
import hr.bertlab.fluteassistant.ui.common.noteInWords
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** The page on the first screen, the whole card, for the tests. */
internal const val FLUTE_PAGE_TAG = "flute_page"

/** The flute's part on the first screen's page, for the tests. */
internal const val FIRST_FLUTE_TAG = "flute_page_flute"

/** The 🎹 ＋ strip at the foot of a flute-only page, for the tests. */
internal const val PIANO_STRIP_TAG = "flute_piano_strip"

/** The line between the flute's half and the piano's, for the tests. */
internal const val PAGE_DIVIDER_TAG = "flute_page_divider"

/** The divider, and Play's line on the band, start this far right of the piano's corner picture (plan, call 4). */
private const val DIVIDER_AFTER_PICTURE = 8f

/** How far a nap key, [CORNER_KEY] wide, stands out round the flat picture's place on each side. */
private val KeyOut = ((CORNER_KEY - PageGeometry.CORNER_PICTURE) / 2).dp

/**
 * How far over the band's middle the piano's nap key has its middle: its 4 dp shadow and the corner's air stay clear of the
 * piano's clef under it (the band's half and the clef's reach over the lines leave the key's lower half 19 dp at 618 dp),
 * the crowded piano's too, whose clef stands highest (lines at `LEAST_GAP`, nothing over the upper staff: 4 left it 0.4 dp
 * short of its air on an A55, the final review of stage 3). Its top reaches into the flute's half there, left of the flute's
 * first step, where nothing is drawn.
 */
private const val PIANO_KEY_LIFT = 5f

/**
 * The page on the first screen (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The page"): the whole
 * card's inside, its [StagePadding] its own, and in it the tune at [scale] ([PageGeometry.scale]).
 *
 * With a piano each part takes its half ([PageGeometry.split]), centred in it: the flute's staff with its corner picture
 * over the clef, the line's band with the piano's corner picture at its left end and a thin divider, then the piano's
 * lines, which follow the flute's row ([staffPlace]). With the flute alone the flute stands at the top, where it stands in a
 * run, and the 🎹 ＋ strip lies at the page's foot. No names are drawn at rest; their room stays, so the page does not
 * change when Play brings them. An empty slot shows the empty staff with "✏️ Tap the lines to write a tune".
 *
 * A tap on the flute's lines or beside them opens writing with the flute ([FluteActions.onWriteOpen]); a tap on the piano's
 * lines, or on the strip, with the piano (both "Write the piano" to a screen reader). A swipe anywhere on the page scrolls the tune, both parts together, and opens
 * nothing. A refused file's line ([RefusalLine], since 2026-12-10) stands at the page's top, under the tune's tab, on the
 * card's own white over the staff, until the next tap anywhere ([FluteActions.onRefusedSeen], `FluteContent`'s): a tap on it
 * reaches the lines under it.
 *
 * While the tune runs (since stage 3, the spec's "Play (upright)" and "Listen to me (upright)") it is the same page in
 * motion, at the same [scale], each part where it stood: the names come into their room, the [animal] walks the flute's
 * staff and the lit steps ring, and nothing opens writing (a swipe still scrolls). In Play the corner pictures are the nap
 * keys ([PartCorner]'s key, [CORNER_KEY] round the picture's middle) and the line ("🪈 Get ready: B4") stands under the
 * flute's names, or on the band in a duet, where the divider steps aside while it has words. Listen to me has no piano: under
 * the flute's part, a tune with a piano's too, the wanted note's fingering over the line (the user's order of 2026-11-18).
 * The ended run's line ([EndedLine]) stands where a refusal's does, until Stop. The run's line is one [AdviceLine] whose
 * words change ([runningLine]), so a screen reader is told each.
 */
@Composable
internal fun FlutePage(
    state: FluteUiState,
    scale: Float,
    staffPlace: RowPlace,
    actions: FluteActions,
    modifier: Modifier = Modifier,
    animal: StaffAnimal? = null,
) {
    val needed = remember(state.shownScore) { StaffGeometry.roomOver(state.tune) }
    val under = remember(state.shownScore) { MarkGeometry.under(state.tune) }
    val running = state.isRunning
    // Play's parts: the piano's half and the nap keys. Listen to me has no piano, so a tune with one keeps its flute where
    // it stands and its fingering and line take the piano's half.
    val playing = state.isPlaying
    val listening = state.isListening
    val onWrite by rememberUpdatedState(actions.onWriteOpen)
    val writeFlute = { onWrite(Part.FLUTE) }
    val writePiano = { onWrite(Part.PIANO) }
    // The run's one line, the same call through the run whose words change (a screen reader is told each).
    val line: @Composable (Modifier) -> Unit = { lineModifier -> AdviceLine(runningLine(state, withOften = false), lineModifier) }
    val flute: @Composable (Modifier) -> Unit = { fluteModifier ->
        Box(fluteModifier.fillMaxWidth()) {
            TuneStaff(
                score = state.shownScore,
                litIndex = if (running) state.litIndex else null,
                heldIndex = null,
                marks = state.marks,
                heardInstead = state.heardInstead,
                animal = animal,
                listening = state.listening,
                scale = scale,
                place = staffPlace,
                fromStart = true,
                room = needed,
                onStepTap = if (running) null else { _ -> writeFlute() },
                leadIn = state.stones,
                // The row starts where a running staff's does, at rest too (since stage 3): the piano's notes start after
                // the same clip, and nothing moves when a run starts.
                writing = false,
                under = under,
                names = running,
                hint = R.string.flute_first_hint,
                onHintTap = writeFlute.takeUnless { running },
                modifier = Modifier.testTag(FIRST_FLUTE_TAG),
            )
            if (state.hasPiano) {
                if (playing) {
                    PartCorner(
                        Part.FLUTE,
                        Modifier.align(Alignment.TopStart).offset(x = -KeyOut, y = -KeyOut),
                        awake = !state.fluteAsleep,
                        onNap = actions.onFluteNap,
                    )
                } else {
                    // In Listen to me the child plays the flute: a nap of Play's shows no 💤 there (the final review of stage 3).
                    PartCorner(Part.FLUTE, Modifier.align(Alignment.TopStart), awake = !state.fluteAsleep || listening)
                }
            }
        }
    }
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(
        modifier = modifier
            .testTag(FLUTE_PAGE_TAG)
            // A swipe anywhere on the page scrolls the tune: the flute's row takes the ones on it first.
            .scrollable(
                staffPlace.list, Orientation.Horizontal,
                reverseDirection = ScrollableDefaults.reverseDirection(direction, Orientation.Horizontal, false),
                interactionSource = staffPlace.drags,
            )
            // While the tune runs a tap on the page opens nothing.
            .then(if (running) Modifier else Modifier.pointerInput(Unit) { detectTapGestures(onTap = { writeFlute() }) })
            .padding(StagePadding),
    ) {
        if (state.hasPiano) {
            val split = PageGeometry.split(maxHeight.value, scale, needed, under)
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(split.flute.dp), contentAlignment = Alignment.Center) {
                    flute(Modifier)
                }
                if (listening) {
                    ListenUnder(state.fingeringPitch, line)
                } else {
                    LineBand(line = if (playing) line else null, words = playing && runningLine(state, withOften = false).isNotEmpty())
                    PianoHalf(state, scale, staffPlace, running, writePiano, Modifier.height(split.piano.dp))
                }
            }
            if (!listening) {
                // The piano's corner, at the band's left end and drawn after the piano's half, so a tap on its key's lower
                // edge is the key's: the flat picture from the band's top, under the flute's part, or in Play its key,
                // [PIANO_KEY_LIFT] over the band's middle.
                if (playing) {
                    val middle = split.flute + PageGeometry.LINE / 2 - PIANO_KEY_LIFT
                    PartCorner(
                        Part.PIANO,
                        Modifier.offset(x = -KeyOut, y = (middle - CORNER_KEY / 2).dp),
                        awake = !state.pianoAsleep,
                        onNap = actions.onPianoNap,
                    )
                } else {
                    PartCorner(Part.PIANO, Modifier.offset(y = split.flute.dp), awake = !state.pianoAsleep)
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                flute(Modifier)
                if (running) ListenUnder(state.fingeringPitch, line)
            }
            if (!running) PianoStrip(onClick = writePiano, modifier = Modifier.align(Alignment.BottomCenter))
        }
        // The page's line of news under the tab, on the card's white over the staff: the ended run's, a refused file's.
        val underTab = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(RefusalLineHeight).background(FluteTheme.colors.card)
        state.often?.let { EndedLine(it, underTab) }
        state.refused?.let { RefusalLine(it, underTab) }
    }
}

/** The refusal's line's room: two lines of its words at the least, as the shelf's line had. */
internal val RefusalLineHeight = 48.dp

/**
 * Why a file opened with the app was not taken (since 2026-12-10; the shelf's line before): "🙈 This tune is too long" and
 * the others ([Refusal.labelRes]), in the look of the tabs' line of words, centred, muted, shrunk to fit its box on at most
 * [maxLines] lines and never under the words' floor in dp. Upright it stands under the tune's tab over the page
 * ([FlutePage]), on its side in the column over Play ([FluteWritingSideways]'s notice); the caller gives it its room. A
 * screen reader hears it as it comes, without its emoji ([AnnouncedLine]'s `sayOnArrival`): it is a new node, of which
 * Compose tells nothing by itself.
 */
@Composable
internal fun RefusalLine(refusal: Refusal, modifier: Modifier = Modifier, maxLines: Int = 2) =
    NewsLine(stringResource(refusal.labelRes()), modifier, maxLines)

/**
 * The ended run's one line under the tab (since stage 3; in the run's line before): what went wrong [often] and what to
 * try, "🐢 Try a slower speed" and the others, in the look of the tabs' line, until Stop. Upright it stands where a refused
 * file's line does ([FlutePage]); the caller gives it its room. A screen reader hears it as it comes, without its emoji
 * ([AnnouncedLine]'s `sayOnArrival`): it is a line of its own, a new node, of which Compose tells nothing by itself.
 */
@Composable
internal fun EndedLine(often: Often, modifier: Modifier = Modifier) = NewsLine(oftenWords(often), modifier)

/**
 * A line of news that comes, [text] in the look of the tabs' line of words, centred, muted, shrunk to fit its box on at most
 * [maxLines] lines and never under the words' floor in dp, said as it comes without its emoji: a refused file's
 * ([RefusalLine]) and the ended run's ([EndedLine]), one look for both.
 */
@Composable
private fun NewsLine(text: String, modifier: Modifier, maxLines: Int = 2) {
    AnnouncedLine(text = text, modifier = modifier, sayOnArrival = true) { hidden ->
        LineText(
            AnnotatedString(text),
            LineLook(22.sp, WordFloor.asTextSize(), maxLines, height = null, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.15.em), centred = true),
            hidden,
            color = FluteTheme.colors.mutedText,
        )
    }
}

/** The ended run on the beat's one line: what went wrong [often], and what to try (2026-11-27). */
@Composable
private fun oftenWords(often: Often): String = stringResource(
    when (often) {
        Often.LATE -> R.string.flute_often_late
        Often.EARLY -> R.string.flute_often_early
        Often.MISSED -> R.string.flute_often_missed
    },
)

/**
 * The one line while the tune runs: "Get ready: B4" through the count-in of a "Your turn" and, since 2026-11-28, of Play (the
 * note carries its raised octave, as its pill does), then the advice; [withOften]: once the run ended with something often
 * wrong, that one line until Stop (a phone on its side, which has no line under a tab; upright it is [EndedLine]).
 */
@Composable
internal fun runningLine(state: FluteUiState, withOften: Boolean): AnnotatedString =
    state.promptPitch?.let { noteInWords(R.string.flute_ready_prompt, it) }
        ?: state.often?.takeIf { withOften }?.let { AnnotatedString(oftenWords(it)) }
        ?: AnnotatedString(state.advice.labelRes()?.let { stringResource(it) }.orEmpty())

/**
 * What Listen to me holds under the flute's part (since stage 3, in the page; the room under the stage before): the [line]
 * right under the names while things go right, and after a wrong note the wanted note's [fingering] over it, between
 * [PageGeometry.LISTEN_GAP]s, as wide as the page's inside, until the right note is played (the user, 2026-11-18: the line
 * stays under the fingering). Play holds the line alone here, with a flute alone.
 */
@Composable
private fun ListenUnder(fingering: Pitch?, line: @Composable (Modifier) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        fingering?.let { pitch ->
            Spacer(Modifier.height(PageGeometry.LISTEN_GAP.dp))
            FingeringDiagram(pitch, Modifier.fillMaxWidth())
            Spacer(Modifier.height(PageGeometry.LISTEN_GAP.dp))
        }
        line(Modifier.fillMaxWidth())
    }
}

/**
 * The piano's half of a page with a piano: its two lines, [PianoGeometry.CARD] tall in its middle, following the flute's
 * row ([staffPlace]). At rest a tap on it opens writing with the piano ([writePiano]), "Write the piano" to a screen reader
 * as the strip says (the review of stage 1); while the tune [running] it opens nothing, says nothing, and Play lights its step.
 */
@Composable
private fun PianoHalf(
    state: FluteUiState,
    scale: Float,
    staffPlace: RowPlace,
    running: Boolean,
    writePiano: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pianoLabel = stringResource(R.string.flute_write_piano)
    val tap by rememberUpdatedState(writePiano)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (running) {
                    Modifier
                } else {
                    Modifier
                        .semantics {
                            contentDescription = pianoLabel
                            role = Role.Button
                            onClick { tap(); true }
                        }
                        .pointerInput(Unit) { detectTapGestures(onTap = { tap() }) }
                },
            ),
    ) {
        PianoStaff(
            score = state.shownScore,
            lit = state.pianoStep?.takeIf { running }?.takeUnless { state.pianoAsleep }?.let { state.score.piano.steps.getOrNull(it) },
            awake = !state.pianoAsleep,
            scale = scale,
            listState = staffPlace.list,
            modifier = Modifier
                .fillMaxWidth()
                .height(PianoGeometry.CARD.dp),
        )
    }
}

/**
 * The band between the flute's half and the piano's, [PageGeometry.LINE] tall, its left end the piano's corner (drawn over
 * it by the page): a thin line in the card's border colour from [DIVIDER_AFTER_PICTURE] right of the corner picture to the
 * page's edge. In Play (since stage 3) the run's [line] stands there too, and while it has [words] the divider steps aside.
 */
@Composable
private fun LineBand(line: (@Composable (Modifier) -> Unit)?, words: Boolean) {
    val colors = FluteTheme.colors
    val start = (PageGeometry.CORNER_PICTURE + DIVIDER_AFTER_PICTURE).dp
    Box(Modifier.fillMaxWidth().height(PageGeometry.LINE.dp)) {
        if (!words) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = start)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.border)
                    .testTag(PAGE_DIVIDER_TAG),
            )
        }
        line?.invoke(Modifier.align(Alignment.CenterStart).padding(start = start).fillMaxWidth())
    }
}

/**
 * The slim dashed strip at the foot of a flute-only page, where a piano would go (since 2026-12-10, Claude's addition in
 * the spec): 🎹 ＋, and to a screen reader "Write the piano", a button. A tap opens writing with the piano. Dashed like the
 * empty staff's hint: a place on the page, not one of the app's raised buttons.
 */
@Composable
private fun PianoStrip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val label = stringResource(R.string.flute_write_piano)
    val tap by rememberUpdatedState(onClick)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(PageGeometry.PIANO_STRIP.dp)
            .testTag(PIANO_STRIP_TAG)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { tap(); true }
            }
            .pointerInput(Unit) { detectTapGestures(onTap = { tap() }) }
            .drawBehind {
                val radius = CornerRadius(StripRadius.toPx())
                drawRoundRect(
                    colors.border,
                    cornerRadius = radius,
                    style = Stroke(StripStroke.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
                )
            },
    ) {
        Image(
            painter = painterResource(R.drawable.ic_part_piano),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(PageGeometry.CORNER_PICTURE.dp),
        )
        Emoji(PLUS, size = StripPlusSize)
    }
}

private const val PLUS = "＋" // fullwidth plus: a piano can be added here

private val StripRadius = 16.dp
private val StripStroke = 3.dp
private val StripPlusSize = 22.dp
