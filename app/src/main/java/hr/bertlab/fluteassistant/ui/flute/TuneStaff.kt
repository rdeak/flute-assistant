// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.engrave.indexOfStep
import hr.bertlab.fluteassistant.domain.flute.HeardAsOne
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.Pitch
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.FLASH_DURATION_MS
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.drawMusicSymbol
import hr.bertlab.fluteassistant.ui.common.facingRight
import hr.bertlab.fluteassistant.ui.common.hopOnBeat
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.noteText
import hr.bertlab.fluteassistant.ui.common.rememberMusicPaint
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAR_LINE_WIDTH
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAR_SLOT
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BOTTOM_LINE_Y
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BREATH_FACE_SIZE
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BREATH_FACE_Y
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BREATH_SLOT
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.TOP_LINE_Y
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import hr.bertlab.fluteassistant.ui.theme.Nunito
import hr.bertlab.fluteassistant.ui.theme.Sun
import kotlin.math.roundToInt

/** The staff with its names and marks under it ([StaffGeometry.TOTAL_HEIGHT]) at rest: always the same, so nothing below it moves when notes come. */
val TuneStaffHeight = StaffGeometry.TOTAL_HEIGHT.dp

/**
 * How much the staff grows while the tune runs (Play or Your turn): the keys are gone, the phone
 * lies on a table or a music stand at arm's length, and lines 24 dp apart (the canvas's original
 * spacing) read from there.
 */
const val RunningStaffScale = 4f / 3f

/**
 * The staff's height at [scale] with [room] over it ([StaffGeometry.roomOver], since 2026-11-18; none for a tune up to
 * c³): [TuneStaffHeight] at rest, a third more while the tune runs.
 */
fun tuneStaffHeight(scale: Float, room: Float = 0f): Dp = ((StaffGeometry.TOTAL_HEIGHT + room) * scale).dp

/**
 * The knob's animal while the tune runs: over which step it stands and how far into it
 * ([at], the last click's place: in Play the tune's, in Your turn the tick's), which animal, and its hop ([flash], 1 just
 * after a beat or a landing). It runs with the tune in Play and in Your turn alike: since 2026-11-27 the beat leads, and
 * the animal that waited for the child at a step went with the old run (Task 12 and its follow-up, 2026-11-27).
 * Through a run's count-in (since 2026-11-28) it stands on a stone of the lead-in before the tune, [stone] (the first
 * is 0), and [index] is then the first step's; null on the tune.
 */
data class StaffAnimal(
    val index: Int,
    val emoji: String,
    val flash: () -> Float,
    val at: Duration = Duration.ZERO,
    val stone: Int? = null,
)

/** The rest key's sign, and a rest's name pill. */
internal const val SLEEP_EMOJI = "💤" // zzz
/** The breath key's sign, and a breath's over the staff. */
internal const val BREATH_EMOJI = "😮‍💨" // face exhaling

/** How much bigger than [StaffGeometry]'s dp everything on the staff is drawn: 1 at rest, [RunningStaffScale] while the tune runs. */
internal val LocalStaffScale = compositionLocalOf { 1f }

/**
 * The room over the staff in its box, in dp at rest: everything is drawn that much lower. What a tune above c³ needs
 * ([StaffGeometry.roomOver]) while it runs and on a phone on its side; upright while the child writes, all the room the
 * box has (`FluteContent`: the tab's spare height, up to [StaffGeometry.HIGH_ROOM]).
 */
internal val LocalStaffRoom = compositionLocalOf { 0f }

/** The walking animal's box, the knob's size, for the tests to find where it stands. */
internal const val WALKING_ANIMAL_TAG = "staff_animal"

/** A rest's 💤 in its name pill, for the tests to measure. */
internal const val REST_SLEEP_TAG = "staff_rest_sleep"

/** A step's name pill, for the tests to count and measure. */
internal const val NAME_PILL_TAG = "staff_name_pill"

/**
 * Draws [block] in the staff's own dp, at rest, with the staff drawn at [scale] and [room] over it: the staff stands
 * that much lower in its box, which is that much taller, so the released numbers hold for everything on it.
 */
internal inline fun DrawScope.atStaff(scale: Float, room: Float, crossinline block: DrawScope.() -> Unit) {
    scale(density * scale, pivot = Offset.Zero) {
        translate(top = room) { block() }
    }
}

/**
 * The theme's colours as the staff uses them. A data class, so a staff recomposed with the same theme hands every
 * step an equal ink and the steps that did not change skip: the walking animal recomposes the staff on each hop.
 */
internal data class StaffInk(
    /**
     * Everything on the staff but the heads' colour (since 2026-11-24, the user's pick A2): the lines, the clef, stems,
     * flags, dots, rests, signs, the breath comma, open heads, ledger and bar lines, ties and slurs: the text colour.
     */
    val line: Color,
    /** Round a filled head, like everything outlined. */
    val outline: Color,
    /**
     * The music font's paint (`rememberMusicPaint`), made once per screen. A Paint is not a stable type: the steps skip
     * only because `TuneStaff` remembers this ink and hands the same instance down until the theme changes.
     */
    val symbols: Paint,
)

/**
 * The child's tune written on a five-line staff, as the canvas drew it on 2026-11-02 and the user
 * changed it the same evening (no letters in the heads, every stem up, the staff at three
 * quarters of the drawn size), with each note's name in a pill right under it ([NameRow]: the
 * same room, so notes and names line up and scroll as one) and, under the names, a row for what
 * each note earned in "Your turn" ([MarkRow]: a star in [marks] under the head, faint after a
 * retry; under the note whose time it is ([Listening.index] of [listening], since 2026-11-27) the note the phone hears
 * right now ([Listening.heardNow]) as a bubble in its own colour, so the child sees it listening; the wrong note last
 * heard for a step ([Listening.wrong]) while its line stands; a step marked "another note" keeps that note's bubble
 * ([heardInstead]) and one marked "not heard" the grey dots). While the tune runs the knob's [animal] walks the
 * staff at the knob's height ([WalkingAnimal]), hopping on to each beat's place. The treble clef
 * and the [score]'s time signature (the metronome's, which the view model keeps it in) stand at the left while the
 * steps scroll past after them, as the score writes them ([StaffLine.of], since 2026-11-26). Every symbol is the music font's
 * (since 2026-11-24, `ui/common/MusicSymbols`), in ink as a book prints it with the letter's colour
 * only in the heads (the user's pick A2): each note at its true height, a filled head in its
 * letter's colour from a sixteenth to a dotted quarter, an open head in ink with its hollow coloured from a
 * half note up, a stem up on its right, ledger lines where it needs them, a flag on an eighth (two on a sixteenth)
 * alone in its beat group and a beam over the pieces shorter than a quarter that share one, a second beam or a hook
 * over sixteenths (the score's beams), a dot on a dotted value, and as much room after it as it is long
 * ([StaffGeometry.slotWidth]); a tied note is one note (since 2026-11-25, one step since 2026-11-26). A rest
 * is its rest symbol in ink over a grey 💤 pill; a breath the breath mark with 😮‍💨 over the
 * staff and no pill; a bar line follows every full bar, through the names too, and a note running
 * past one is drawn as heads tied under them over one pill with the bar line through it, a rest just
 * split under its one 💤 (since 2026-11-25; its pieces follow the beat, `Engraver`). The
 * step at [litIndex] (sounding now, the animal's in Your turn, or held) gets a yellow ring on every head and
 * round its pill, and the one at [heldIndex], still growing under a finger, a soft yellow band across
 * its room, covering its notes and its names together. Everything is drawn [scale] times its
 * resting size (the geometry is one table in dp, so the running staff is one multiplication).
 * The staff follows the newest step and the lit one, keeping the last note before the lit one in
 * view ([StaffLine.anchor]: the note just played stays on the staff with what it earned, and the lit
 * step is the second thing in view), and on from there by as much as the walking [animal] needs to
 * stay in view ([StaffGeometry.followScroll]: a whole note's last beat after a whole note would be
 * past a phone's edge); the child can drag it back to look. The row's place is
 * [listState], which a caller that draws the staff in more than one place (a phone on its side
 * lays Play and a run out differently) keeps above them, so the staff does not scroll in again
 * from its start each time it moves.
 * While [tune] is empty a dashed hint sits on the lines instead.
 * The step at [selectedIndex], chosen for the keys to change (since 2026-11-24), is lit as well, and while one is
 * chosen the staff does not follow on by itself; with [onStepTap] (the writing staff, never the running one) a tap on
 * a step passes its index.
 * [leadIn] (since 2026-11-28): the stones of the lead-in a run and Play count in over, a beat's room each before the
 * tune's first mark, which the [animal] steps over through the count-in while the staff keeps the stone before it at
 * its left ([StaffGeometry.leadKept]); none while the child writes.
 */
@Composable
fun TuneStaff(
    score: Score,
    litIndex: Int?,
    heldIndex: Int?,
    modifier: Modifier = Modifier,
    marks: Map<Int, StepMark> = emptyMap(),
    heardInstead: Map<Int, Int> = emptyMap(),
    animal: StaffAnimal? = null,
    listening: Listening? = null,
    scale: Float = 1f,
    listState: LazyListState = rememberLazyListState(),
    joinWaiting: Boolean = false,
    room: Float = 0f,
    selectedIndex: Int? = null,
    onStepTap: ((Int) -> Unit)? = null,
    leadIn: Int = 0,
) {
    val colors = FluteTheme.colors
    // Remembered: a Paint is not a stable type, so the steps skip only while they are handed this same ink (the final
    // review, 2026-11-24: rebuilt on every recomposition, every step redrew on each hop of the walking animal).
    val symbols = rememberMusicPaint()
    val ink = remember(colors.text, colors.outline, symbols) { StaffInk(line = colors.text, outline = colors.outline, symbols = symbols) }
    val measurer = rememberTextMeasurer()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(tuneStaffHeight(scale, room))
            .drawBehind {
                atStaff(scale, room) {
                    val width = size.width / (density * scale)
                    for (line in 0..4) {
                        val y = TOP_LINE_Y + line * StaffGeometry.STEP * 2
                        drawLine(ink.line, Offset(0f, y), Offset(width, y), StaffGeometry.LINE_WIDTH)
                    }
                    drawMusicSymbol(
                        ink.symbols, MusicSymbols.G_CLEF, StaffGeometry.CLEF_X, StaffGeometry.G_LINE_Y,
                        StaffGeometry.EM * StaffGeometry.CLEF_SHARE, ink.line,
                    )
                    drawKeySignature(ink, score.key)
                }
            },
    ) {
        CompositionLocalProvider(LocalStaffScale provides scale, LocalStaffRoom provides room) {
            KeySignatureMark(score.key)
            TimeSignatureMark(score.time, score.key, ink, measurer)
            if (score.line.items.isEmpty()) {
                EmptyHint()
            } else {
                TuneMarks(
                    score = score, litIndex = litIndex, heldIndex = heldIndex, marks = marks, heardInstead = heardInstead, animal = animal,
                    listening = listening, ink = ink, measurer = measurer, listState = listState, joinWaiting = joinWaiting,
                    selectedIndex = selectedIndex, onStepTap = onStepTap, leadIn = leadIn,
                )
            }
        }
    }
}

/**
 * [text] measured to be drawn [size] dp tall (at rest) inside a drawing scaled to dp, whatever
 * the font scale: the time signature and the breath's face are part of the staff and must stay in
 * it, and they grow with the drawing when the staff does.
 */
@Composable
private fun staffText(measurer: TextMeasurer, text: String, size: Float): TextLayoutResult {
    val density = LocalDensity.current
    return remember(measurer, text, size, density) {
        measurer.measure(
            text,
            TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = with(density) { size.toSp() }),
        )
    }
}

/** Draws [layout] centred on [x] with its baseline at [baseline]. */
private fun DrawScope.drawCentred(layout: TextLayoutResult, x: Float, baseline: Float, color: Color = Color.Unspecified) {
    drawText(layout, color = color, topLeft = Offset(x - layout.size.width / 2f, baseline - layout.firstBaseline))
}

/** Draws an emoji's [layout] with its box centred on ([x], [y]). */
private fun DrawScope.drawEmoji(layout: TextLayoutResult, x: Float, y: Float) {
    drawText(layout, topLeft = Offset(x - layout.size.width / 2f, y - layout.size.height / 2f))
}

/**
 * What a screen reader hears of [key] (since stage 2): "Key signature: 1 sharp", over the signs, which the staff's own
 * drawing draws with the clef. Nothing with no key signature.
 */
@Composable
private fun KeySignatureMark(key: KeySignature) {
    val signs = key.letters.size
    if (signs == 0) return
    val s = LocalStaffScale.current
    val room = LocalStaffRoom.current
    val description = pluralStringResource(if (key.fifths > 0) R.plurals.flute_key_sharps else R.plurals.flute_key_flats, signs, signs)
    Spacer(
        modifier = Modifier
            .offset(x = (StaffGeometry.CLEF_RIGHT * s).dp, y = ((TOP_LINE_Y + room) * s).dp)
            .size((StaffGeometry.keyRoom(key) * s).dp, ((BOTTOM_LINE_Y - TOP_LINE_Y) * s).dp)
            .clearAndSetSemantics { contentDescription = description },
    )
}

/** The time signature as written after the clef and the [key] signature, its two figures each across two spaces. */
@Composable
private fun TimeSignatureMark(signature: TimeSignature, key: KeySignature, ink: StaffInk, measurer: TextMeasurer) {
    val s = LocalStaffScale.current
    val room = LocalStaffRoom.current
    val description = stringResource(R.string.flute_time_signature, signature.beatsPerBar, signature.noteValue)
    val top = staffText(measurer, signature.beatsPerBar.toString(), StaffGeometry.SIGNATURE_SIZE)
    val bottom = staffText(measurer, signature.noteValue.toString(), StaffGeometry.SIGNATURE_SIZE)
    val half = StaffGeometry.SIGNATURE_SIZE / 2
    Spacer(
        modifier = Modifier
            .offset(x = ((StaffGeometry.signatureX(key) - half) * s).dp, y = ((TOP_LINE_Y + room) * s).dp)
            .size((StaffGeometry.SIGNATURE_SIZE * s).dp, ((BOTTOM_LINE_Y - TOP_LINE_Y) * s).dp)
            .clearAndSetSemantics { contentDescription = description }
            .drawBehind {
                scale(density * s, pivot = Offset.Zero) {
                    // A figure's middle on the space between its two lines: its baseline about a third of its size below.
                    val drop = StaffGeometry.SIGNATURE_SIZE * 0.35f
                    drawCentred(top, half, StaffGeometry.SIGNATURE_TOP_Y - TOP_LINE_Y + drop, ink.line)
                    drawCentred(bottom, half, StaffGeometry.SIGNATURE_BOTTOM_Y - TOP_LINE_Y + drop, ink.line)
                }
            },
    )
}

/**
 * The dashed hint on the empty staff, after the time signature. A phone on its side can leave it
 * half of upright's room (about 116 dp at 640 dp wide), where one line would lose its last words at
 * any size, so there it may take a second line, its line height following its size, as the style's
 * fixed one leaves the pill no room for two. It stops shrinking at a size in dp, as a floor in sp
 * would grow with the text size and push it out of the pill.
 */
@Composable
private fun EmptyHint() {
    val s = LocalStaffScale.current
    val room = LocalStaffRoom.current
    val colors = FluteTheme.colors
    val sideways = LocalSideways.current
    val style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
    val smallest = if (sideways) HintFloor.asTextSize() else 14.sp
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(
                start = (StaffGeometry.HINT_START * s).dp,
                end = (StaffGeometry.HINT_END_PADDING * s).dp,
                top = ((StaffGeometry.HINT_TOP + room) * s).dp,
            )
            .fillMaxWidth()
            .height((StaffGeometry.HINT_HEIGHT * s).dp)
            .drawBehind {
                val radius = CornerRadius((StaffGeometry.HINT_RADIUS * s).dp.toPx())
                drawRoundRect(colors.card, cornerRadius = radius)
                drawRoundRect(
                    colors.border,
                    cornerRadius = radius,
                    style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
                )
            },
    ) {
        Text(
            text = stringResource(R.string.flute_hint),
            style = if (sideways) style.copy(lineHeight = 1.15.em) else style,
            color = colors.mutedText,
            textAlign = if (sideways) TextAlign.Center else TextAlign.Unspecified,
            maxLines = if (sideways) 2 else 1,
            autoSize = TextAutoSize.StepBased(minFontSize = smallest, maxFontSize = 20.sp),
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

/** The smallest the hint gets on a phone on its side. */
private val HintFloor = 14.dp

/** The scrolling row of [score] as the staff reads it ([StaffLine.of]), after the clef and the time signature. */
@Composable
private fun TuneMarks(
    score: Score,
    litIndex: Int?,
    heldIndex: Int?,
    marks: Map<Int, StepMark>,
    heardInstead: Map<Int, Int>,
    animal: StaffAnimal?,
    listening: Listening?,
    ink: StaffInk,
    measurer: TextMeasurer,
    listState: LazyListState,
    joinWaiting: Boolean,
    selectedIndex: Int?,
    onStepTap: ((Int) -> Unit)?,
    leadIn: Int,
) {
    val s = LocalStaffScale.current
    val tune = score.line.items
    // What the staff draws, read off the score with no rule applied, once per score (since 2026-11-26).
    val staffLine = remember(score) { StaffLine.of(score) }
    val lineMarks = staffLine.marks
    // The notes as the staff draws them: a tie is one (since 2026-11-25; one line item since 2026-11-26).
    val notes = remember(tune) { tune.count { it is Sounding } }
    val description = pluralStringResource(R.plurals.flute_tune_line, notes, notes)
    val beams = staffLine.beams
    // Where each mark starts along the row, in dp at rest, from the end of the row's start padding.
    val starts = remember(lineMarks) { lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) } }
    val density = LocalDensity.current
    // Where the row really lays each mark, in whole pixels: the layers over it stand on these, so a beam meets its stems
    // at any scale (the final review of 2026-11-25). The beams are laid out once per layout, and each step is handed its
    // stems' tops from one remembered map, so it still skips on the walking animal's hops.
    val itemStarts = remember(lineMarks, s, density.density) { StaffGeometry.itemStarts(lineMarks, s, density.density) }
    // Each step's heads and pills along the row: built once, for the beams and the slurs both.
    val places = remember(lineMarks, itemStarts) { stepPlaces(lineMarks, itemStarts) }
    val beamPlaces = remember(tune, places, beams) { beamPlaces(beams, tune, places) }
    val stemTops = remember(beamPlaces) { stemTops(beamPlaces) }
    // The last note before the lit step (so the note just played stays in view with its mark and
    // the lit step comes second), else the lit step, else the staff's end (a bar line, once a bar is full).
    val anchor = StaffLine.anchor(lineMarks, tune, litIndex)
    // In a run's lead-in (since 2026-11-28) the stones count as notes for that rule: while the animal is on a stone, or
    // on a step with no note before it (the tune's first, and the note after a rest the tune opens with), the staff
    // keeps the stone before it at its left, a place before the row's first mark, so nothing is lit and yet the staff
    // follows, and the animal never hops back as the child begins to play.
    val lit = lineMarks.indexOfStep(litIndex)
    val kept = StaffGeometry.leadKept(animal?.stone, noNoteBefore = lit >= 0 && anchor == lit, leadIn)
    val target = if (kept != null) 0 else anchor
    // What the staff keeps at its left, in dp at rest from the row's first mark: that mark's start, or the stone's room.
    val anchorStart = kept ?: starts[target]
    var rowWidth by remember { mutableFloatStateOf(0f) }
    // Where the walking animal stands along the row, and how far on the staff scrolls for it to stay in the row:
    // 0 while it is in view, so its hops inside the row scroll nothing (a staff the child dragged back stays until
    // the next note, as before).
    val animalX = animal?.let { animalX(it, tune, lineMarks, starts, leadIn) }
    // With no animal, the head a held key grows: a long tie run's growing end stays in view (the final review of 2026-11-25).
    val followed = animalX ?: heldX(heldIndex, tune, lineMarks, starts)
    val follow = followed?.takeIf { rowWidth > 0f }?.let { StaffGeometry.followScroll(anchorStart, it, rowWidth, s) } ?: 0f
    // The lead-in is start padding (no item's index moves for it), so the row scrolls it away to stand where it stood:
    // past [target]'s start by the lead-in's room, less what is kept of it, and on by the follow. With no lead-in, the follow.
    val lead = StaffGeometry.leadRoom(leadIn)
    val scroll = (anchorStart - starts[target] + lead) * s + follow
    // A running row's end room with a lead-in, which lets the row scroll the lead-in out whole. It depends on the row's
    // measured width, which a staff made anew (a turn of the phone) learns a frame late: the scroll is asked for again
    // when it changes, or a short tune's row would stand where it could not yet scroll to. Nothing without a lead-in.
    val leadEnd = if (leadIn > 0) StaffGeometry.runEndRoom(leadIn, rowWidth, itemStarts.last(), s) else 0f
    // Keyed on the marks themselves, so a held note that grows (or splits at a bar line) stays in view. While a step is
    // chosen (since 2026-11-24) the staff stays where the child has it: the chosen step, and a key held on it, would
    // otherwise be the step it follows. Once it is let go, or erased, the staff stays there still, until the next key
    // writes at the end (the tune changes again) or something is lit (a key held, Play, Listen to me): the user, the
    // same day, "keep where it is until the next key writes at the end". Through a run's count-in nothing is lit and
    // the animal is on a stone: the staff follows that too (the final review of 2026-11-28: a note tapped to hear it
    // before Listen to me held the staff at the tune's end through the whole count-in).
    val following = litIndex != null || kept != null
    val letGo = remember { LetGoPlace() }
    LaunchedEffect(target, lineMarks, scroll, selectedIndex, leadEnd) {
        if (selectedIndex != null) {
            letGo.chosen = true
            return@LaunchedEffect
        }
        if (letGo.chosen) {
            letGo.chosen = false
            if (!following) {
                letGo.tune = tune
                return@LaunchedEffect
            }
        }
        if (letGo.tune == tune && !following) return@LaunchedEffect
        letGo.tune = null
        listState.animateScrollToItem(target, with(density) { scroll.dp.roundToPx() })
    }
    // The row starts a little before the first step, so a ring round it is never cut off; after the key signature's room.
    Box(
        Modifier
            .padding(start = (StaffGeometry.notesClip(score.key) * s).dp)
            .fillMaxSize()
            .onSizeChanged { rowWidth = with(density) { it.width.toDp().value } },
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = description },
            // A run's lead-in is room before the first mark, and its row has the end room to scroll that room out whole.
            contentPadding = PaddingValues(
                start = ((StaffGeometry.notesStart(score.key) - StaffGeometry.notesClip(score.key) + lead) * s).dp,
                end = if (leadIn > 0) leadEnd.dp else (StaffGeometry.endPadding(running = animal != null) * s).dp,
            ),
        ) {
            items(lineMarks) { mark ->
                when (mark) {
                    is LineMark.Step -> {
                        // A mark draws a tie run as one note (since 2026-11-25): it is lit, chosen, held and marked for
                        // any step it covers, and a tap on it chooses its first.
                        // The note heard now stands under the note whose time it is (the animal never waits).
                        val live = listening?.index == mark.index
                        StaffStep(
                            item = tune[mark.index],
                            step = mark,
                            lit = mark.index == litIndex || mark.index == selectedIndex,
                            growing = mark.index == heldIndex,
                            mark = marks[mark.index],
                            heard = listening?.wrong?.takeIf { mark.index == it.index }?.midi,
                            instead = heardInstead[mark.index],
                            heardNow = listening?.heardNow.takeIf { live },
                            pitch = listening?.pitch.takeIf { live },
                            ink = ink,
                            chosen = mark.index == selectedIndex,
                            onTap = onStepTap?.let { tap -> { tap(mark.index) } },
                            stemTops = stemTops[mark.index] ?: emptyMap(),
                        )
                    }
                    is LineMark.Breath -> BreathMark(
                        ink,
                        measurer,
                        chosen = mark.index == selectedIndex,
                        onTap = onStepTap?.let { tap -> { tap(mark.index) } },
                    )
                    LineMark.BarLine -> BarLineMark(ink)
                }
            }
        }
        SlurLayer(tune, staffLine.slurs, places, itemStarts, listState, joinWaiting, ink, selectedIndex)
        BeamLayer(beamPlaces, itemStarts, listState, ink)
        // The stones of a run's lead-in, under the animal that steps over them; the breath on the last of them.
        if (leadIn > 0) LeadStones(leadIn, at = animal?.stone ?: leadIn, starts, listState)
        if (animal != null && animalX != null) WalkingAnimal(animal, animalX, starts, listState, breath = leadIn > 0 && animal.stone == leadIn - 1)
    }
}

/**
 * What the staff keeps of a step chosen and then let go (since 2026-11-24): whether one is [chosen] now, and the [tune]
 * as the choice left it, while which the staff does not follow on by itself. Read only by the scroll effect, never drawn.
 */
private class LetGoPlace {
    var chosen = false
    var tune: List<LineItem>? = null
}

/**
 * Where the head a held key grows stands along the row, in dp at rest from its first mark ([starts]): the last head of the
 * mark that draws step [heldIndex], so a long tie run's growing end stays in view as the walking animal does (the final
 * review of 2026-11-25); null with nothing held.
 */
internal fun heldX(heldIndex: Int?, tune: List<LineItem>, lineMarks: List<LineMark>, starts: List<Float>): Float? {
    if (heldIndex == null || tune.getOrNull(heldIndex) == null) return null
    val at = lineMarks.indexOfStep(heldIndex)
    if (at < 0) return null
    return starts[at] + StaffGeometry.layout(lineMarks[at] as LineMark.Step).heads.last()
}

/**
 * Where [animal] stands along the row, in dp at rest from its first mark ([starts]); null when its step is not on the
 * line. On a stone of a lead-in of [leadIn] it is the stone's place, before the first mark ([StaffGeometry.stoneX]).
 */
internal fun animalX(animal: StaffAnimal, tune: List<LineItem>, lineMarks: List<LineMark>, starts: List<Float>, leadIn: Int = 0): Float? {
    if (tune.getOrNull(animal.index) == null) return null
    animal.stone?.let { return StaffGeometry.stoneX(it, leadIn) }
    // Listen to me walks a tie (or an octave slur) as one note: past its first note the animal goes on onto the next.
    val (index, at) = HeardAsOne.placeOf(tune, animal.index, animal.at)
    val step = lineMarks.indexOfStep(index)
    if (step < 0) return null
    val mark = lineMarks[step] as LineMark.Step
    return starts[step] + StaffGeometry.signRoom(mark) + StaffGeometry.beatX(mark.parts, at)
}

/**
 * The knob's animal while the tune runs, walking the staff at the knob's height
 * ([StaffGeometry.animalY]: [StaffGeometry.ANIMAL_Y], or higher over a staff drawn smaller) over the step it stands for (the user's pick of the evening of
 * 2026-11-04, "A": like the metronome's beat bubbles, never two hops in one place): over the
 * step's head when the step begins, then on each click over that beat's place
 * ([StaffGeometry.beatX]), so a half note is two places and a whole note four; it slides to each
 * new place as it hops ([FLASH_DURATION_MS], the hop's own fall, so it lands as the hop ends),
 * across bar lines and breaths too, in Play and in Your turn alike. It is
 * one layer over the row, placed from the row's own layout at every frame, so it moves with the
 * staff's scrolling and never recomposes for it; the row's edges clip it, so a staff dragged back
 * hides it rather than sliding it over the knob. Facing right, sized in dp like the staff's other
 * text, and silent to a screen reader. With [breath], on the last stone of a run's lead-in (since 2026-11-28), the
 * breath's face stands beside it ([LeadBreath]): it moves along with the animal and does not hop.
 */
@Composable
private fun WalkingAnimal(animal: StaffAnimal, target: Float, starts: List<Float>, listState: LazyListState, breath: Boolean = false) {
    val s = LocalStaffScale.current
    val x = remember { Animatable(target) }
    LaunchedEffect(target) {
        x.animateTo(target, tween(FLASH_DURATION_MS, easing = FastOutSlowInEasing))
    }
    val box = StaffGeometry.CORNER_BUTTON.dp // the knob's own box, so the animal's middle is the knob's
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .clippedAtRowSides(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(box)
                .offset {
                    val middle = rowPx(listState, starts, x.value, s) ?: return@offset IntOffset(-box.roundToPx() * 4, 0)
                    IntOffset((middle - box.toPx() / 2).roundToInt(), (StaffGeometry.animalY(s).dp - box / 2).roundToPx())
                }
                .testTag(WALKING_ANIMAL_TAG),
        ) {
            Emoji(
                animal.emoji,
                size = (StaffGeometry.ANIMAL_SIZE * s).dp,
                modifier = Modifier.facingRight(animal.emoji).hopOnBeat(animal.flash),
            )
            LeadBreath(breath, s, Modifier.offset((StaffGeometry.BREATH_DX * s).dp, (StaffGeometry.BREATH_DY * s).dp))
        }
    }
}

/**
 * What a screen reader says for a note or a rest called [name] lasting [length]: a quarter, a half or three quarters of a
 * beat, whole beats, or whole beats and a quarter, a half or three quarters (a note tied to the same note is read out once
 * with its whole length, since 2026-11-25).
 */
@Composable
private fun lengthWords(name: String, length: Duration): String {
    val beats = length / Duration.QUARTER
    return when (length % Duration.QUARTER) {
        Duration.ZERO -> pluralStringResource(R.plurals.flute_note_beats, beats, name, beats)
        Duration.SIXTEENTH -> if (beats == 0) stringResource(R.string.flute_note_quarter_beat, name) else pluralStringResource(R.plurals.flute_note_beats_and_quarter, beats, name, beats)
        Duration.EIGHTH -> if (beats == 0) stringResource(R.string.flute_note_half_beat, name) else pluralStringResource(R.plurals.flute_note_beats_and_half, beats, name, beats)
        else -> if (beats == 0) stringResource(R.string.flute_note_three_quarters_beat, name) else pluralStringResource(R.plurals.flute_note_beats_and_three_quarters, beats, name, beats)
    }
}

/**
 * One note or rest as written: its [parts], a piece per length with a bar line between two of
 * them where it crosses one, a note's heads tied, its names under them ([NameRow]) and, under
 * those, what it earned ([MarkRow]: [mark], or the wrong note [heard] for it). A screen reader
 * hears it once, by its whole length, then what it earned. The lit step is drawn under its neighbours, so its yellow rings
 * never cover the edge of the head or the pill beside it. With [onTap] (the writing staff, since 2026-11-24) a tap
 * anywhere in its box, the staff's height and the step's width, chooses it for the keys to change; a screen reader
 * hears it as "selected" when it is the [chosen] one, and can tap it ("Change this note").
 */
@Composable
private fun StaffStep(
    item: LineItem,
    step: LineMark.Step,
    lit: Boolean,
    growing: Boolean,
    mark: StepMark?,
    heard: Int?,
    heardNow: Int?,
    pitch: Pitch?,
    ink: StaffInk,
    instead: Int? = null,
    chosen: Boolean = false,
    onTap: (() -> Unit)? = null,
    stemTops: Map<Int, Float> = emptyMap(),
) {
    val s = LocalStaffScale.current
    val room = LocalStaffRoom.current
    val currentOnTap by rememberUpdatedState(onTap)
    val changeLabel = stringResource(R.string.flute_step_change)
    val name = when (item) {
        is Sounding -> lengthWords(noteLabel(item.midi), item.duration).let {
            if (item.slurred) stringResource(R.string.flute_note_joined, it) else it
        }
        is Silence -> lengthWords(stringResource(R.string.flute_rest), item.duration)
        Breath -> stringResource(R.string.flute_breath_here)
    }
    val earned = when {
        heard != null -> stringResource(R.string.flute_mark_heard, noteLabel(heard))
        mark != null -> stringResource(mark.spoken)
        else -> null
    }
    val description = if (earned == null) name else "$name, $earned"
    // A sign (♯ ♭ ♮, since 2026-11-16) takes its room before the first head; everything after it moves right by it.
    val layout = remember(step) { StaffGeometry.layout(step) }
    Box(
        modifier = Modifier
            .zIndex(if (lit || growing) -1f else 0f)
            .size((layout.width * s).dp, tuneStaffHeight(s, room))
            .clearAndSetSemantics {
                contentDescription = description
                if (onTap != null) {
                    if (chosen) selected = true // unchosen steps say nothing: no "not selected" on every one
                    onClick(label = changeLabel) { currentOnTap?.invoke(); true }
                }
            }
            .then(
                if (onTap != null) Modifier.pointerInput(Unit) { detectTapGestures(onTap = { currentOnTap?.invoke() }) } else Modifier,
            )
            .drawBehind {
                atStaff(s, room) {
                    drawStep(item, step, layout, lit, growing, ink, stemTops)
                }
            },
    ) {
        NameRow(item, lit, layout, Modifier.offset(y = ((StaffGeometry.NAMES_TOP + room) * s).dp))
        MarkRow(mark, heard, heardNow, pitch, instead = instead, modifier = Modifier.offset(x = (layout.signRoom * s).dp, y = ((StaffGeometry.MARKS_TOP + room) * s).dp))
    }
}

/**
 * The name of one step under its notes: one pill (since 2026-11-25, the user's pick "3": one key held once reads as one
 * note), as wide as the step's room on the staff less [StaffGeometry.PILL_GAP], its sign's room and the bar lines it
 * crosses included, in its letter's colour, with the name under the first head (in the first beat's room); a grey 💤 pill
 * for a rest; each bar line the step crosses drawn through the pill. Until then a pill per piece, tied under them.
 */
@Composable
private fun NameRow(item: LineItem, lit: Boolean, layout: StaffGeometry.StepLayout, modifier: Modifier = Modifier) {
    val s = LocalStaffScale.current
    Box(modifier = modifier.height((StaffGeometry.PILL_HEIGHT * s).dp)) {
        NamePill(item, layout, lit, Modifier.padding(start = (StaffGeometry.PILL_GAP / 2 * s).dp))
    }
}

/** A step's one pill: the note's name in its letter's colour, or 💤 on grey for a rest, and the bar lines it crosses. */
@Composable
private fun NamePill(item: LineItem, layout: StaffGeometry.StepLayout, lit: Boolean, modifier: Modifier = Modifier) {
    val s = LocalStaffScale.current
    val colors = FluteTheme.colors
    val shape = RoundedCornerShape((StaffGeometry.PILL_RADIUS * s).dp)
    val fill = (item as? Sounding)?.let { noteColor(it.midi) } ?: colors.track
    val barColor = colors.text
    Box(
        modifier = modifier
            .size(((layout.width - StaffGeometry.PILL_GAP) * s).dp, (StaffGeometry.PILL_HEIGHT * s).dp)
            .testTag(NAME_PILL_TAG)
            .drawBehind { if (lit) drawPillRing(s) }
            .clip(shape)
            .background(fill)
            // Over the outline, as the bar line between two steps runs through the names (the render the user picked).
            .drawWithContent {
                drawContent()
                for (bar in layout.bars) drawPillBarLine((bar - StaffGeometry.PILL_GAP / 2) * s * density, barColor)
            }
            .border(OutlineWidth, colors.outline, shape),
    ) {
        // The name stands in the first beat's room, under the head; a longer pill runs on after it.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(((StaffGeometry.BEAT_WIDTH + layout.signRoom - StaffGeometry.PILL_GAP) * s).dp)
                .fillMaxHeight()
                .padding(horizontal = OutlineWidth), // inside the outline, so the octave figure never meets it
        ) {
            if (item is Sounding) {
                Text(
                    noteText(item.midi),
                    style = MaterialTheme.typography.titleMedium,
                    color = InkOnFill,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = (17 * s).sp),
                )
            } else {
                Emoji(SLEEP_EMOJI, size = (14 * s).dp, modifier = Modifier.testTag(REST_SLEEP_TAG))
            }
        }
    }
}

/** A bar line through a step's pill, centred at [x] px from its left: as [PillBarLine] draws one between two steps. */
private fun DrawScope.drawPillBarLine(x: Float, color: Color) {
    val width = PillBarLineWidth.toPx()
    drawRoundRect(color, topLeft = Offset(x - width / 2, 0f), size = Size(width, size.height), cornerRadius = CornerRadius(width / 2))
}

/** A bar line's width through the names. */
private val PillBarLineWidth = 3.dp

/** A bar line through the names, as tall as a pill, in the text colour like the staff's. */
@Composable
private fun PillBarLine() {
    val s = LocalStaffScale.current
    Box(
        modifier = Modifier
            .size(PillBarLineWidth, (StaffGeometry.PILL_HEIGHT * s).dp)
            .clip(RoundedCornerShape(PillBarLineWidth / 2))
            .background(FluteTheme.colors.text),
    )
}

/** The yellow ring round a lit pill, a little outside it, its corners following the pill's at [s]. */
private fun DrawScope.drawPillRing(s: Float) {
    val stroke = 4.dp.toPx()
    val outset = 2.dp.toPx() + stroke / 2
    drawRoundRect(
        color = Sun,
        topLeft = Offset(-outset, -outset),
        size = Size(size.width + outset * 2, size.height + outset * 2),
        cornerRadius = CornerRadius((StaffGeometry.PILL_RADIUS * s).dp.toPx() + outset),
        style = Stroke(stroke),
    )
}

/** A bar line across the staff, and through the names under it. */
@Composable
private fun BarLineMark(ink: StaffInk) {
    val s = LocalStaffScale.current
    val room = LocalStaffRoom.current
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .size((BAR_SLOT * s).dp, tuneStaffHeight(s, room))
            .drawBehind {
                atStaff(s, room) {
                    drawLine(ink.line, Offset(BAR_SLOT / 2, TOP_LINE_Y), Offset(BAR_SLOT / 2, BOTTOM_LINE_Y), BAR_LINE_WIDTH)
                }
            },
    ) {
        Box(Modifier.offset(y = ((StaffGeometry.NAMES_TOP + room) * s).dp)) { PillBarLine() }
    }
}

/**
 * A breath: no time, only a little room for the breath mark in the top space and the breathing face over the staff; no
 * name. With [onTap] (the writing staff, since 2026-11-24) it can be chosen like a step, and the [chosen] one has the
 * lit steps' yellow disc behind its face.
 */
@Composable
private fun BreathMark(ink: StaffInk, measurer: TextMeasurer, chosen: Boolean = false, onTap: (() -> Unit)? = null) {
    val s = LocalStaffScale.current
    val room = LocalStaffRoom.current
    val description = stringResource(R.string.flute_breath_here)
    val changeLabel = stringResource(R.string.flute_step_change)
    val currentOnTap by rememberUpdatedState(onTap)
    val face = staffText(measurer, BREATH_EMOJI, BREATH_FACE_SIZE)
    Spacer(
        modifier = Modifier
            .size((BREATH_SLOT * s).dp, tuneStaffHeight(s, room))
            .clearAndSetSemantics {
                contentDescription = description
                if (onTap != null) {
                    if (chosen) selected = true
                    onClick(label = changeLabel) { currentOnTap?.invoke(); true }
                }
            }
            .then(
                if (onTap != null) Modifier.pointerInput(Unit) { detectTapGestures(onTap = { currentOnTap?.invoke() }) } else Modifier,
            )
            .drawBehind {
                atStaff(s, room) {
                    val x = BREATH_SLOT / 2
                    if (chosen) drawCircle(Sun, StaffGeometry.LIT_RADIUS, Offset(x, BREATH_FACE_Y))
                    // The font's comma, at the size and place of the one drawn before 2026-11-24: its foot on the top line's 9.75.
                    drawMusicSymbol(
                        ink.symbols, MusicSymbols.BREATH, x, TOP_LINE_Y + 9.75f,
                        StaffGeometry.EM * StaffGeometry.BREATH_SHARE, ink.line, Paint.Align.CENTER,
                    )
                    drawEmoji(face, x, BREATH_FACE_Y)
                }
            },
    )
}
