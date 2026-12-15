// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.Image
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.ui.common.StagePadding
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

/** The divider starts this far right of the piano's corner picture (plan, call 4). */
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
 * over the clef, the band with the piano's corner picture at its left end and a thin divider, then the piano's lines, which
 * follow the flute's row ([staffPlace]). With the flute alone the flute stands as near the page's middle as the 🎹 ＋ strip
 * at its foot allows ([PageGeometry.fluteTop], since 2026-12-11, the user's "distribute empty space"; at the top before),
 * where it stands in a run. No names are drawn at rest; their room stays, so the page does not change when Play brings
 * them. An empty slot shows the empty staff with "✏️ Tap the lines to write a tune". The page holds no words (since
 * 2026-12-11): the run's and a refused file's stand over it, in the speed row's place (`FirstScreen`'s `WordsRow`).
 *
 * A tap on the flute's lines or beside them opens writing with the flute ([FluteActions.onWriteOpen]); a tap on the piano's
 * lines, or on the strip, with the piano (both "Write the piano" to a screen reader). A swipe anywhere on the page scrolls
 * the tune, both parts together, and opens nothing.
 *
 * While the tune runs (since stage 3, the spec's "Play (upright)" and "Listen to me (upright)") it is the same page in
 * motion, at the same [scale], each part where it stood: the names come into their room, the [animal] walks the flute's
 * staff and the lit steps stand on their yellow rectangle (the piano's too, since 2026-12-15), and nothing opens writing (a swipe
 * still scrolls). In Play the corner pictures are the nap
 * keys ([PartCorner]'s key, [CORNER_KEY] round the picture's middle). Listen to me has no piano and shows no fingering
 * (since 2026-12-11, the user: the run does not wait, and a child has no time to read it): a tune with a piano runs on a
 * flute-only tune's page, the part at its size and place ([FluteUiState.showsPiano]; the user: "listen to me does not have
 * piano, only flute is on that view"; that morning the flute kept its duet place over an empty half).
 *
 * The piano's lines are [pianoHeight] tall: Play's card upright, on a phone on its side what they need
 * ([PianoGeometry.sidewaysHeight], stage 5's ruling R1). With a piano both parts start [gutter] in (on its side
 * [PageGeometry.GUTTER], ruling R2: at the sideways scale the corner pictures and the nap keys would lie over the clefs and
 * the first step), the pictures and keys in that gutter; upright none, and the pictures stand over the clefs.
 *
 * [namesRow] false ([PageGeometry.namesRow]: on its side with a piano, since 2026-12-11, the user's pick A) the
 * flute's part has no names row, at rest or in Play: its room goes to the music, both parts in view, and the page is the
 * same at rest and in Play. [marksRow] false ([PageGeometry.marksRow]: beside the piano, upright or on its side, since the
 * same evening, the user: "give it to music") it has no marks row either: the marks stand on Listen to me's page alone.
 */
@Composable
internal fun FlutePage(
    state: FluteUiState,
    scale: Float,
    staffPlace: RowPlace,
    actions: FluteActions,
    modifier: Modifier = Modifier,
    animal: StaffAnimal? = null,
    pianoHeight: Float = PianoGeometry.CARD,
    gutter: Dp = 0.dp,
    namesRow: Boolean = true,
    marksRow: Boolean = true,
) {
    val needed = remember(state.shownScore) { StaffGeometry.roomOver(state.tune) }
    // The parts' start: the gutter is the corner pictures' with a piano alone.
    val partStart = if (state.showsPiano) gutter else 0.dp
    val under = remember(state.shownScore) { MarkGeometry.under(state.tune) }
    val running = state.isRunning
    // Play's parts: the piano's half and the nap keys. Listen to me has no piano: its page is a flute-only tune's
    // ([FluteUiState.showsPiano]).
    val playing = state.isPlaying
    val onWrite by rememberUpdatedState(actions.onWriteOpen)
    val writeFlute = { onWrite(Part.FLUTE) }
    val writePiano = { onWrite(Part.PIANO) }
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
                namesRow = namesRow,
                marksRow = marksRow,
                hint = R.string.flute_first_hint,
                onHintTap = writeFlute.takeUnless { running },
                modifier = Modifier.padding(start = partStart).testTag(FIRST_FLUTE_TAG),
            )
            if (state.showsPiano) {
                if (playing) {
                    PartCorner(
                        Part.FLUTE,
                        Modifier.align(Alignment.TopStart).offset(x = -KeyOut, y = -KeyOut),
                        awake = !state.fluteAsleep,
                        onNap = actions.onFluteNap,
                    )
                } else {
                    PartCorner(Part.FLUTE, Modifier.align(Alignment.TopStart))
                }
            }
        }
    }
    val direction = LocalLayoutDirection.current
    val runs by rememberUpdatedState(running)
    val swipe = remember(staffPlace) { PageSwipe(staffPlace.list) { runs } }
    BoxWithConstraints(
        modifier = modifier
            .testTag(FLUTE_PAGE_TAG)
            // A swipe anywhere on the page scrolls the tune: the flute's row takes the ones on it first. Through a hold of
            // its own on the row ([PageSwipe]), so in Play the nap keys on the page take their taps while the row slides.
            .scrollable(
                swipe, Orientation.Horizontal,
                reverseDirection = ScrollableDefaults.reverseDirection(direction, Orientation.Horizontal, false),
                interactionSource = staffPlace.drags,
            )
            // While the tune runs a tap on the page opens nothing.
            .then(if (running) Modifier else Modifier.pointerInput(Unit) { detectTapGestures(onTap = { writeFlute() }) })
            .padding(StagePadding),
    ) {
        if (state.showsPiano) {
            val split = PageGeometry.split(maxHeight.value, scale, needed, under, pianoHeight, namesRow)
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(split.flute.dp), contentAlignment = Alignment.Center) {
                    flute(Modifier)
                }
                DividerBand()
                PianoHalf(state, scale, staffPlace, running, writePiano, pianoHeight, partStart, Modifier.height(split.piano.dp))
            }
            // The piano's corner, at the band's left end and drawn after the piano's half, so a tap on its key's lower
            // edge is the key's: the flat picture from the band's top, under the flute's part, or in Play its key,
            // [PIANO_KEY_LIFT] over the band's middle.
            if (playing) {
                val middle = split.flute + PageGeometry.BAND / 2 - PIANO_KEY_LIFT
                PartCorner(
                    Part.PIANO,
                    Modifier.offset(x = -KeyOut, y = (middle - CORNER_KEY / 2).dp),
                    awake = !state.pianoAsleep,
                    onNap = actions.onPianoNap,
                )
            } else {
                PartCorner(Part.PIANO, Modifier.offset(y = split.flute.dp))
            }
        } else {
            // As near the middle as the strip under it allows, at rest and in a run alike (the user, 2026-12-11).
            flute(Modifier.padding(top = PageGeometry.fluteTop(maxHeight.value, scale, needed, under).dp))
            if (!running) PianoStrip(onClick = writePiano, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

/**
 * The page's own hold on the flute's [row], for its swipe (since 2026-12-12): every scroll it asks for goes to the row, at the
 * asked priority, so a swipe on the page still takes the row from the animal's slide once it moves; but while the tune
 * [runs] it says the row is scrolling only while its own drag or fling moves it. Handed the row itself, the swipe stopped
 * the row at a finger's down whenever the row moved, the slide of every click in Play included (Compose takes that down
 * before a child sees it, to stop a fling), so a nap key on the page lost every tap made in a slide (the user: "button is
 * often unresponsive during the play"), and the tap was taken as a drag. At rest it says what the row says, so a finger on
 * the page stops a fling of the row, and that tap opens no writing, as before.
 */
@Stable
private class PageSwipe(private val row: ScrollableState, private val runs: () -> Boolean) : ScrollableState by row {
    private var moving by mutableIntStateOf(0)

    override val isScrollInProgress: Boolean get() = moving > 0 || (!runs() && row.isScrollInProgress)

    override suspend fun scroll(scrollPriority: MutatePriority, block: suspend ScrollScope.() -> Unit) {
        moving++
        try {
            row.scroll(scrollPriority, block)
        } finally {
            moving--
        }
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
 * note carries its raised octave, as its pill does), then the advice; once the run ended with something often wrong, that
 * one line until Stop. Upright the first screen's words row shows it over the page (`FirstScreen`'s `WordsRow`, since
 * 2026-12-11; under the flute's names and, the ended run's, under the tab before), on its side too since stage 5.
 */
@Composable
internal fun runningLine(state: FluteUiState): AnnotatedString =
    state.promptPitch?.let { noteInWords(R.string.flute_ready_prompt, it) }
        ?: state.often?.let { AnnotatedString(oftenWords(it)) }
        ?: AnnotatedString(state.advice.labelRes()?.let { stringResource(it) }.orEmpty())

/**
 * The piano's half of a page with a piano: its two lines, [height] tall in its middle and [start] in, following the flute's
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
    height: Float,
    start: Dp,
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
            awake = !(running && state.pianoAsleep),
            scale = scale,
            listState = staffPlace.list,
            height = height,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = start)
                .height(height.dp),
        )
    }
}

/**
 * The band between the flute's half and the piano's, [PageGeometry.BAND] tall, its left end the piano's corner (drawn over
 * it by the page): a thin line in the card's border colour from [DIVIDER_AFTER_PICTURE] right of the corner picture to the
 * page's edge. It holds no words since 2026-12-11 (Play's line stood there from stage 3, and a refused file's that morning,
 * where the user found "Get ready" read as the piano's).
 */
@Composable
private fun DividerBand() {
    val colors = FluteTheme.colors
    val start = (PageGeometry.CORNER_PICTURE + DIVIDER_AFTER_PICTURE).dp
    Box(Modifier.fillMaxWidth().height(PageGeometry.BAND.dp)) {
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
        // In the text's colour (since stage 5, the user: ""+" is still black on dark theme"), in dp as the picture is.
        val plus = StripPlusSize.asTextSize()
        Text(PLUS, color = colors.text, fontSize = plus, lineHeight = plus * 1.2f, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
    }
}

private const val PLUS = "＋" // fullwidth plus: a piano can be added here

private val StripRadius = 16.dp
private val StripStroke = 3.dp
private val StripPlusSize = 22.dp
