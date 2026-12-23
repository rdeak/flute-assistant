// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.graphics.Paint
import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.engrave.StepPart
import hr.bertlab.fluteassistant.domain.engrave.indexOfStep
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.flute.HeardAsOne
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.Pitch
import hr.bertlab.fluteassistant.domain.metronome.tempoBand
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch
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
import hr.bertlab.fluteassistant.ui.common.drawMusicSymbol
import hr.bertlab.fluteassistant.ui.common.drawTextCentered
import hr.bertlab.fluteassistant.ui.common.drawTextOnBaseline
import hr.bertlab.fluteassistant.ui.common.facingRight
import hr.bertlab.fluteassistant.ui.common.hopOnBeat
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.noteText
import hr.bertlab.fluteassistant.ui.common.rememberBeatFlash
import hr.bertlab.fluteassistant.ui.common.rememberMusicPaint
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.shrinkTo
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.merge
import kotlin.math.abs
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
 * c³) and [under] it for its marks ([MarkGeometry.under], since 2026-12-09; none for a tune with nothing under the staff):
 * [TuneStaffHeight] at rest, a third more while the tune runs; with no names row ([namesRow] false, since 2026-12-11)
 * [StaffGeometry.NAMES_ROW] less, and with no marks row ([marksRow] false, a page with the piano, since the same evening)
 * ending under the names' arcs or at their top ([StaffGeometry.totalHeight]).
 */
fun tuneStaffHeight(scale: Float, room: Float = 0f, under: Float = 0f, namesRow: Boolean = true, marksRow: Boolean = true): Dp =
    ((StaffGeometry.totalHeight(namesRow, marksRow) + room + under) * scale).dp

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

/**
 * The speed's animal on the staff while the tune [running] (Play or Your turn), hopping on [state]'s beats: the one built for
 * every screen that runs the tune (the first screen upright, the running screen on its side), so they stay alike; null at rest
 * or where the run has no animal yet.
 */
@Composable
internal fun rememberStaffAnimal(state: FluteUiState, bpm: Int, running: Boolean): StaffAnimal? {
    // It hops only on the staff, so only while the tune runs.
    val flash = rememberBeatFlash(state.beatPulse, running)
    if (!running) return null
    return state.animalIndex?.let { StaffAnimal(it, tempoBand(bpm).emoji, flash, at = state.animalAt, stone = state.animalStone) }
}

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

/**
 * The room under the staff for its marks, in dp at rest (since 2026-12-09, [MarkGeometry.under]): the names and marks rows,
 * the arcs under the pills and the lit rectangle's foot stand that much lower; the staff itself does not move.
 */
internal val LocalStaffUnder = compositionLocalOf { 0f }

/**
 * Whether the staff has its names row (since 2026-12-11; [TuneStaff]'s `namesRow`): with none, no pills, no bar lines'
 * ticks or arcs under them, and a marks row where the names stood ([StaffGeometry.marksTop]; none where the names row
 * goes, a page with the piano, since the same evening: [LocalStaffMarksRow]).
 */
internal val LocalStaffNamesRow = compositionLocalOf { true }

/**
 * Whether the staff has its marks row (since 2026-12-11; [TuneStaff]'s `marksRow`): with none (a page with the piano), no
 * step lays out a marks row, and the staff ends under its names ([StaffGeometry.totalHeight]).
 */
internal val LocalStaffMarksRow = compositionLocalOf { true }

/**
 * Whether a step's and a breath's tap is a finger's as well as a screen reader's (the writing staff), or a screen reader's
 * alone (since 2026-12-17: the first screen, whose lines take a finger's tap as one band, [TuneStaff]'s `onLinesTap`, so a
 * step's whole height, the air over the lines and the names' room, opens nothing).
 */
internal val LocalStaffStepTaps = compositionLocalOf { true }

/** The walking animal's box, the knob's size, for the tests to find where it stands. */
internal const val WALKING_ANIMAL_TAG = "staff_animal"

/** A rest's 💤 in its name pill, for the tests to measure. */
internal const val REST_SLEEP_TAG = "staff_rest_sleep"

/** A step's name pill, for the tests to count and measure. */
internal const val NAME_PILL_TAG = "staff_name_pill"

/** A bar line's tick through the names, for the tests to count. */
internal const val NAME_BAR_TAG = "staff_name_bar"

/** The name in a step's pill (its room, a beat's), for the tests to see where it stands in a long pill. */
internal const val NAME_TAG = "staff_name"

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
 * The staff's ink, the current note's colors, the lit rectangle's and the music font's paint, as the staff's drawing takes them. The
 * walking animal recomposes the staff on each hop, and the steps that did not change skip because `TuneStaff` remembers
 * one instance of this and hands that same one down until the theme changes (a [Paint] is not a stable type).
 */
internal data class StaffInk(
    /**
     * The staff's ink, the text color: the lines, the clef, the time and key signatures, bar and ledger lines, rests and
     * their dots, the breath comma, slurs and the waiting arc, and since 2026-11-30 every part of a note too (the user's
     * "like paper", spec `2026-11-30-flute-notes-like-paper-design.md`; a note had a color of its own for two days before).
     */
    val line: Color,
    /**
     * The current note's colors, one a letter, C to B (`FluteColors.litNote`, the names' colors since 2026-12-01): the
     * note on the yellow rectangle is drawn in its letter's ([litNote]), every other note in [line].
     */
    val litNotes: List<Color>,
    /** The rectangle behind the current step and its name (`FluteColors.litBand`, since 2026-12-12; `drawLitBand`). */
    val band: Color,
    /**
     * The music font's paint (`rememberMusicPaint`), made once per screen. A Paint is not a stable type: the steps skip
     * only because `TuneStaff` remembers this ink and hands the same instance down until the theme changes.
     */
    val symbols: Paint,
) {
    /** The color the current note [pitch] is drawn in: the letter it is written on, as `noteColor` (D♯ is D's, since 2026-12-02). */
    fun litNote(pitch: WrittenPitch): Color = litNotes[pitch.letter.ordinal]
}

/**
 * The child's tune written on a five-line staff, as the canvas drew it on 2026-11-02 and the user
 * changed it the same evening (no letters in the heads, every stem up, the staff at three
 * quarters of the drawn size), with each note's name in a pill right under it ([NameRow]: the
 * same room, so notes and names line up and scroll as one) and, under the names, a row for what
 * each note earned in "Your turn" ([MarkRow]: a star in [marks] under the head, faint after a
 * retry; under the note whose time it is ([Listening.index] of [listening], since 2026-11-27) the note the phone hears
 * right now ([Listening.heardNow]) as a bubble in its own color, so the child sees it listening; the wrong note last
 * heard for a step ([Listening.wrong]) while its line stands; a step marked "another note" keeps that note's bubble
 * ([heardInstead]) and one marked "not heard" the gray dots). While the tune runs the knob's [animal] walks the
 * staff at the knob's height ([WalkingAnimal]), hopping on to each beat's place. The treble clef
 * and the [score]'s time signature (the metronome's, which the view model keeps it in) stand at the left while the
 * steps scroll past after them, as the score writes them ([StaffLine.of], since 2026-11-26). Every symbol is the music font's
 * (since 2026-11-24, `ui/common/MusicSymbols`), in the staff's ink as a book prints it, a note too (since
 * 2026-11-30, the user's "like paper"), but for the note on the yellow rectangle, in its letter's color
 * ([StaffInk.litNote]; since 2026-12-01, a stronger shade before): each note at its true height, a filled head from a sixteenth to a
 * dotted quarter, an open head with the card in its hollow from a
 * half note up, a stem up on its right, ledger lines where it needs them, a flag on an eighth (two on a sixteenth)
 * alone in its beat group and a beam over the pieces shorter than a quarter that share one, a second beam or a hook
 * over sixteenths (the score's beams), a dot on a dotted value, and as much room after it as it is long
 * ([StaffGeometry.slotWidth]); a tied note is one note (since 2026-11-25, one step since 2026-11-26). A rest
 * is its rest symbol in ink over a gray 💤 pill; a breath the breath mark with 😮‍💨 over the
 * staff and no pill; a bar line follows every full bar, through the names too, and a note running
 * past one is drawn as heads tied under them over one pill with the bar line through it, a rest just
 * split under its one 💤 (since 2026-11-25; its pieces follow the beat, `Engraver`). The
 * step at [litIndex] (sounding now, the animal's in Your turn, or held), the one at [selectedIndex] and the one at
 * [heldIndex], still growing under a finger, stand on a yellow rectangle across their room, behind their notes and
 * their name together (since 2026-12-12; a yellow ring on every head and a yellow pill outline before, and the band for
 * the held step alone). Everything is drawn [scale] times its
 * resting size (the geometry is one table in dp, so the running staff is one multiplication).
 * While the child writes, the staff follows the newest step and the lit one, keeping the last note before the lit one
 * in view ([StaffLine.anchor]: that note stays on the staff, and the lit step is the second thing in view), and on from
 * there by as much as the head a held key grows needs to stay in view ([StaffGeometry.followScroll]). While the tune
 * runs (since 2026-11-28, the child: "hard to follow animal, it moves erratic notes in mid tune") the [animal] keeps the
 * row's second place and the staff slides to it on every click, in one motion with its hop ([StaffGeometry.runKept],
 * [walkWithStaff]): the beat just played stays at the first place with what it earned, and a long note sliding out
 * keeps its name and its mark in the part of it still in view ([StaffGeometry.stuck]); where the row ends the animal
 * walks on over the last notes. The child can drag the staff back to look, and the next click brings it back. The row's place is
 * [place], which a caller that draws the staff in more than one place (the first screen, writing, a run, a phone on its
 * side) keeps above them: a staff that comes stands where the last one left it, the child's place kept and a followed
 * place followed again at its own size ([RowPlace]).
 * While the tune ([score]'s line) is empty a dashed hint sits on the lines instead.
 * The step at [selectedIndex], chosen for the keys to change (since 2026-11-24), is lit as well, and while one is
 * chosen the staff does not follow on by itself; with [onStepTap] (the writing staff, never the running one) a tap on
 * a step passes its index. With [onLinesTap] (the first screen at rest, since 2026-12-17, the user: "edit should be trigger
 * just when user taps notes lines notihing else") a finger's tap on the lines, the band from just over the top line, or a
 * higher head, to just under the bottom line, or a lower head ([StaffGeometry.tapBand]), the staff's whole width with the clef
 * and the lines past the last note, is that, and a tap anywhere else on the staff nothing; [onStepTap] is then a screen
 * reader's alone ([LocalStaffStepTaps]).
 * [leadIn] (since 2026-11-28): the stones of the lead-in a run and Play count in over, a beat's room each before the
 * tune's first mark, which the [animal] steps over through the count-in while the staff keeps the stone before it at
 * its left (the running staff's one rule, [StaffGeometry.runKept]); none while the child writes. [leadStep] (Play with a
 * chosen part, since 2026-12-16, spec `2026-12-15-flute-play-a-part-design.md`, call 5, and Listen to me with one, the spec's
 * stage 2, the same day): the part's first step, before which the stones stand instead, over the steps before it, which
 * are veiled while the animal is on a stone ([PartVeil]); 0 counts in to the tune's start. [pageInset]: the start padding
 * the page stands this staff in by (its corner pictures' gutter), so the veil's edges are rounded on the page as the
 * part's band's are.
 * [writing] (since stage 2 of the piano): the child writes, and a staff drawn smaller keeps its row clear of the book
 * ([StaffGeometry.writingClip]).
 * [names] false (the first screen at rest, since 2026-12-10): the name pills and the bar lines' ticks through them are not
 * drawn and their room stays blank; [namesRow] false (the first screen on its side with a piano, since 2026-12-11, the
 * user's pick A): the staff has no names row at all, at rest or running, and the staff [StaffGeometry.NAMES_ROW]
 * shorter ([tuneStaffHeight]); [marksRow] false (the first screen with a piano, upright or on its side, since the same
 * evening, the user: "give it to music"): no marks row, as marks stand only on Listen to me's page, which has no piano,
 * and the staff ends under its names' arcs, or at their top with no names row ([StaffGeometry.totalHeight]);
 * [hint] the empty staff's words and [onHintTap] the action a screen reader takes on them.
 * [fromStart] (the first screen, since 2026-12-10): with nothing lit the staff follows its tune's start, where Play begins,
 * not its end; with a part chosen (since 2026-12-15) its first step, [startStep], whole at the row's clip, the steps before it
 * behind the clip (since the stage 1 gate, 2026-12-16; at the notes' start until then). The child's own place
 * ([LetGoPlace]) still wins. The steps of [part] (the band's) say "in the chosen part" after
 * their name and length; with [onPartFrom] (the first screen at rest) each step and breath offers a screen reader "Choose a
 * part from here", also as its long click (TalkBack's double tap and hold), and with [onPartTo] "End the part here", each
 * with its line index. [placeLine] (the first screen's page, since 2026-12-16): the line the child's place is kept on
 * ([LetGoPlace]), the child's own, where the staff draws more of it (Play's rest to the piano's end, `FluteUiState.pageScore`,
 * at rest too), so a place left on the writing staff, which draws the child's line, is the page's and the rest never counts
 * as a change of the tune; only its steps offer a screen reader a part, the rest past it none (since 2026-12-17, the user's
 * yes); null keeps both on the line drawn.
 * [caret] (the writing staff, since 2026-12-12, the user's pick C): the place between steps where the next note goes, 0 to the
 * tune's length, drawn as a blinking blue bar over the row ([CaretLayer]); null draws none (a step chosen, the first screen).
 * The writing staff then keeps its own place ([TuneMarks]): it moves when a key or 🧽 writes and the caret would leave the
 * row, and when a tap puts the caret off the row (since 2026-12-15), never for a drag. With [onClefTap] the clef, the key
 * signature and the time figures take a tap of their own (the caret before the first step), and with [onBarTap] a bar line
 * does, with the index of the step or breath before it (the tap on that step: the caret after it, a second tap there
 * chooses it, since 2026-12-15); a step then says "Write after this note", or "Change this note" when the caret stands
 * after it or it is chosen (spec "Speech and words").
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
    place: RowPlace = rememberRowPlace(),
    joinWaiting: Boolean = false,
    room: Float = 0f,
    selectedIndex: Int? = null,
    onStepTap: ((Int) -> Unit)? = null,
    caret: Int? = null,
    onClefTap: (() -> Unit)? = null,
    onBarTap: ((Int) -> Unit)? = null,
    leadIn: Int = 0,
    leadStep: Int = 0,
    pageInset: Dp = 0.dp,
    writing: Boolean = false,
    under: Float = 0f,
    names: Boolean = true,
    namesRow: Boolean = true,
    marksRow: Boolean = true,
    @StringRes hint: Int = R.string.flute_hint,
    onHintTap: (() -> Unit)? = null,
    onLinesTap: (() -> Unit)? = null,
    fromStart: Boolean = false,
    startStep: Int = 0,
    part: ChosenPart? = null,
    onPartFrom: ((Int) -> Unit)? = null,
    onPartTo: ((Int) -> Unit)? = null,
    row: StaffRow? = null,
    placeLine: List<LineItem>? = null,
) {
    val colors = FluteTheme.colors
    // Remembered: a Paint is not a stable type, so the steps skip only while they are handed this same ink (the final
    // review, 2026-11-24: rebuilt on every recomposition, every step redrew on each hop of the walking animal).
    val symbols = rememberMusicPaint()
    val ink = remember(colors.text, colors.litNote, colors.litBand, symbols) {
        StaffInk(line = colors.text, litNotes = colors.litNote, band = colors.litBand, symbols = symbols)
    }
    val measurer = rememberTextMeasurer()
    // The lines' band in dp from the staff's top, where the staff is drawn [room] lower.
    val band = remember(score.line.items, under, room, scale) {
        StaffGeometry.tapBand(score.line.items, under).let { (it.start + room) * scale..(it.endInclusive + room) * scale }
    }
    val currentBand by rememberUpdatedState(band)
    val currentOnLinesTap by rememberUpdatedState(onLinesTap)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(tuneStaffHeight(scale, room, under, namesRow, marksRow))
            .then(
                if (onLinesTap == null) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(onTap = { at ->
                            if (at.y in currentBand.start.dp.toPx()..currentBand.endInclusive.dp.toPx()) currentOnLinesTap?.invoke()
                        })
                    }
                },
            )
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
        CompositionLocalProvider(
            LocalStaffScale provides scale,
            LocalStaffRoom provides room,
            LocalStaffUnder provides under,
            LocalStaffNamesRow provides namesRow,
            LocalStaffMarksRow provides marksRow,
            LocalStaffStepTaps provides (onLinesTap == null),
        ) {
            // Under the key signature and the time figures, so a screen reader still finds them by touch.
            if (onClefTap != null && score.line.items.isNotEmpty()) ClefTap(StaffGeometry.writingClip(score.key, scale).dp, onClefTap)
            KeySignatureMark(score.key)
            TimeSignatureMark(score.time, score.key, ink, measurer)
            if (score.line.items.isEmpty()) {
                EmptyHint(hint, onHintTap)
            } else {
                TuneMarks(
                    score = score, litIndex = litIndex, heldIndex = heldIndex, marks = marks, heardInstead = heardInstead, animal = animal,
                    listening = listening, ink = ink, measurer = measurer, place = place, joinWaiting = joinWaiting,
                    selectedIndex = selectedIndex, onStepTap = onStepTap, leadIn = leadIn, leadStep = leadStep, pageInset = pageInset, writing = writing, names = names,
                    fromStart = fromStart, startStep = startStep, caret = caret, onBarTap = onBarTap, onClefTap = onClefTap,
                    part = part, onPartFrom = onPartFrom, onPartTo = onPartTo, row = row, placeLine = placeLine,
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
        measurer.measure(text, staffFigureStyle(with(density) { size.toSp() }))
    }
}

/** The style of a staff's own text, [size] big: the time's figures on the flute's lines and the piano's, the breath's face. */
internal fun staffFigureStyle(size: TextUnit): TextStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = size)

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

/** The index in the line of [this] mark's step or breath; none for a bar line. */
private fun LineMark.lineIndex(): Int? = when (this) {
    is LineMark.Step -> index
    is LineMark.Breath -> index
    LineMark.BarLine -> null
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
                    val drop = StaffGeometry.SIGNATURE_SIZE * StaffGeometry.SIGNATURE_DROP_SHARE
                    drawTextOnBaseline(top, half, StaffGeometry.SIGNATURE_TOP_Y - TOP_LINE_Y + drop, ink.line)
                    drawTextOnBaseline(bottom, half, StaffGeometry.SIGNATURE_BOTTOM_Y - TOP_LINE_Y + drop, ink.line)
                }
            },
    )
}

/**
 * The dashed hint on the empty staff, after the time signature: [hint]'s words (the writing staff's "👆 Tap or hold a note",
 * the first screen's "✏️ Tap the lines to write a tune" since 2026-12-10), and with [onTap] (the first screen's) an action a
 * screen reader can take, as a tap on the lines there opens writing. A phone on its side can leave it
 * half of upright's room (about 116 dp at 640 dp wide), where one line would lose its last words at
 * any size, so there it may take a second line, its line height following its size, as the style's
 * fixed one leaves the pill no room for two. It stops shrinking at a size in dp, as a floor in sp
 * would grow with the text size and push it out of the pill.
 */
@Composable
private fun EmptyHint(@StringRes hint: Int, onTap: (() -> Unit)?) {
    val s = LocalStaffScale.current
    val room = LocalStaffRoom.current
    val colors = FluteTheme.colors
    // On its side, and the first screen's longer words on a narrow phone, two lines where one is too few.
    val twoLines = LocalSideways.current || hint == R.string.flute_first_hint
    val style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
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
            .then(if (onTap != null) Modifier.semantics { onClick { onTap(); true } } else Modifier)
            .drawBehind {
                val radius = (StaffGeometry.HINT_RADIUS * s).dp.toPx()
                drawRoundRect(colors.card, cornerRadius = CornerRadius(radius))
                drawPlaceOutline(colors.border, radius)
            },
    ) {
        Text(
            text = stringResource(hint),
            style = if (twoLines) style.copy(lineHeight = 1.15.em) else style,
            color = colors.mutedText,
            textAlign = if (twoLines) TextAlign.Center else TextAlign.Unspecified,
            maxLines = if (twoLines) 2 else 1,
            autoSize = shrinkTo(HintFloor, 20.sp),
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

/** The smallest the hint gets, upright and on a phone on its side (upright it was 14 sp until 2026-12-04, twice that at the largest text). */
internal val HintFloor = 14.dp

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
    place: RowPlace,
    joinWaiting: Boolean,
    selectedIndex: Int?,
    onStepTap: ((Int) -> Unit)?,
    leadIn: Int,
    leadStep: Int,
    pageInset: Dp,
    writing: Boolean,
    names: Boolean,
    fromStart: Boolean,
    startStep: Int,
    caret: Int?,
    onBarTap: ((Int) -> Unit)?,
    onClefTap: (() -> Unit)?,
    part: ChosenPart?,
    onPartFrom: ((Int) -> Unit)?,
    onPartTo: ((Int) -> Unit)?,
    row: StaffRow?,
    placeLine: List<LineItem>?,
) {
    val listState = place.list
    val currentOnClefTap by rememberUpdatedState(onClefTap)
    val s = LocalStaffScale.current
    val tune = score.line.items
    // What the staff draws, read off the score with no rule applied, once per score (since 2026-11-26), and where the row
    // really lays each mark, in whole pixels: the layers over it stand on these, so a beam meets its stems at any scale (the
    // final review of 2026-11-25). The first screen hands its own ([row]: its band and its gesture stand on the same); the
    // writing staff works it out here.
    val laid = row ?: rememberStaffRow(score, s, LocalStaffNamesRow.current)
    val staffLine = laid.line
    val lineMarks = staffLine.marks
    // The notes as the staff draws them: a tie is one (since 2026-11-25; one line item since 2026-11-26).
    val notes = remember(tune) { tune.count { it is Sounding } }
    val description = pluralStringResource(R.plurals.flute_tune_line, notes, notes)
    val beams = staffLine.beams
    // Where each mark starts along the row, in dp at rest, from the end of the row's start padding.
    val starts = remember(lineMarks) { lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) } }
    val density = LocalDensity.current
    // The beams are laid out once per layout, and each step is handed its stems' tops from one remembered map, so it still
    // skips on the walking animal's hops.
    val itemStarts = laid.starts
    // The chosen part's words to a screen reader, once for every step and breath.
    val partSpeech = rememberPartSpeech()
    // Each step's heads and pills along the row: built once, for the beams and the slurs both.
    val places = remember(lineMarks, itemStarts) { stepPlaces(lineMarks, itemStarts) }
    val beamPlaces = remember(tune, places, beams) { beamPlaces(beams, tune, places) }
    val stemTops = remember(beamPlaces) { stemTops(beamPlaces) }
    // A fermata over a beamed note stands over its beam (since 2026-12-22): how high the beam is there, for the few such steps.
    val fermataBeams = remember(beamPlaces, tune, places) { fermataBeams(beamPlaces, tune, places) }
    // The staff's place: the last note before the lit step (so the note just written or sounding stays in view and the lit
    // step comes second), else the lit step, else the staff's end (a bar line, once a bar is full). The first screen's, with
    // nothing lit, is the tune's start (since 2026-12-10), where Play begins, or the chosen part's first step (since
    // 2026-12-15, [startStep]); the writing staff's, with nothing lit, the caret's (since 2026-12-12): the step before it second.
    val anchor = when {
        fromStart && litIndex == null -> if (startStep == 0) 0 else StaffGeometry.markOf(lineMarks, startStep).coerceAtLeast(0)
        writing -> StaffGeometry.writingAnchor(lineMarks, tune, litIndex, caret)
        else -> StaffLine.anchor(lineMarks, tune, litIndex)
    }
    var rowWidth by remember { mutableFloatStateOf(0f) }
    // Where the stones lead (since 2026-12-16): a chosen part's first step in Play or Listen to me ([leadStep]), else the
    // tune's first mark. The stones stand before it, over the steps before the part, and the lead-in's room is only what
    // those steps lack.
    val leadMark = StaffGeometry.leadMark(lineMarks, leadIn, leadStep)
    val origin = itemStarts[leadMark]
    // Where the walking animal stands along the row, on the pixels the row lays its marks on ([itemStarts]).
    val animalX = animal?.let { animalX(it, tune, lineMarks, itemStarts, leadIn, origin) }
    // While the tune runs (since 2026-11-28, the child: "hard to follow animal, it moves erratic notes in mid tune") the
    // staff keeps a beat's room before the animal's own place, on every click: the animal stands at the row's second
    // place and the tune comes to it, over the stones of the count-in and on through the tune, whatever the notes'
    // lengths. Until then it kept the note before the lit one, as the writing staff still does: it stood still along a
    // long note while the animal walked on, then slid a whole note at once while the animal leapt back.
    val kept = if (animal != null && animalX != null) StaffGeometry.runKept(animalX, leadIn, roomBefore(animal, tune, lineMarks), origin) else null
    val target = if (kept != null) StaffGeometry.markAt(itemStarts, kept) else anchor
    // The row's start room, between its clip and where its first step starts: its start padding with no lead-in.
    val startRoom = StaffGeometry.notesStart(score.key) - StaffGeometry.notesClip(score.key)
    // What the staff keeps at the start of its first place, in dp at rest from [target]'s start: nothing of the mark
    // the writing staff keeps, and as much of the mark a running staff's place lies in as comes before that place. At rest a
    // chosen part's first step stands whole at the row's clip, the step before it wholly behind it (the stage 1 gate,
    // 2026-12-16): in the start room, where the tune's first step leaves air, the step before showed its end, and a
    // quarter's stem stands about as far before its box's end, so a sliver of it stood beside the band.
    val into = when {
        kept != null -> kept - itemStarts[target]
        fromStart && litIndex == null && startStep > 0 && target > 0 -> startRoom
        else -> 0f
    }
    // With no animal, the head a held key grows: a long tie run's growing end stays in view (the final review of
    // 2026-11-25), the staff scrolling on by as much as it needs; a hop of its inside the row scrolls nothing.
    val follow = heldX(heldIndex, tune, lineMarks, starts)?.takeIf { animal == null && rowWidth > 0f }
        ?.let { StaffGeometry.followScroll(starts[target], it, rowWidth, s) } ?: 0f
    // The lead-in is start padding (no item's index moves for it), so the row scrolls it away to stand where it stood:
    // past [target]'s start by the lead-in's room, less what is kept of it, and on by the follow. With no lead-in, the follow.
    val lead = StaffGeometry.leadRoom(leadIn, origin)
    val scroll = (into + lead) * s + follow
    // A running row's end room with a lead-in, which lets the row scroll the lead-in out whole. It depends on the row's
    // measured width, which a staff made anew (a turn of the phone) learns a frame late: the scroll is asked for again
    // when it changes, or a short tune's row would stand where it could not yet scroll to. Nothing without a lead-in.
    val leadEnd = if (leadIn > 0) StaffGeometry.runEndRoom(leadIn, rowWidth, itemStarts.last(), s) else 0f
    // The first screen's and a run's staff (the writing staff has its own rules, below). Keyed on the marks themselves, so a
    // held note that grows (or splits at a bar line) stays in view. A place the child put the staff at (a step chosen and
    // let go, a drag, here or in writing) stays until the tune changes or something is lit (Play, Listen to me). Through a
    // run's count-in nothing is lit and the animal is on a stone: the staff follows that too (the final review of
    // 2026-11-28: a note tapped to hear it before Listen to me held the staff at the tune's end through the whole count-in).
    val following = litIndex != null || kept != null
    // Kept above the screens with the row's place (since 2026-12-10, plan call 14), so a staff that comes holds the child's
    // place as this one would: a new screen or a turn neither follows on by itself nor scrolls in from the start.
    val letGo = place.letGo
    // A drag is the child's place too, kept as a step let go is: on the row, or on the page around it, which scrolls the
    // row through a scrollable of its own ([RowPlace.drags]). Until 2026-12-10 a drag lasted only while this staff stood.
    // The child's place is kept on the child's own line ([placeLine]), never on a rest the page draws after it, and only that
    // line's steps offer a screen reader a part (since 2026-12-17).
    val owned = placeLine ?: tune
    val nowTune by rememberUpdatedState(owned)
    LaunchedEffect(place) {
        merge(listState.interactionSource.interactions, place.drags.interactions).collect {
            if (it is DragInteraction.Start) letGo.dragged(nowTune)
        }
    }
    // Where the animal is drawn along the row: on its way to [animalX] while it hops; not a number with no animal.
    val walk = remember { mutableFloatStateOf(Float.NaN) }
    val pxPerDp = s * density.density
    // A staff that comes (another screen, a turn) is put at its place at once (since 2026-12-10): scrolled there, it
    // swept the tune across on every screen change (from the first screen's start to writing's end).
    val come = remember { Come() }
    // While the animal leads, where it keeps the row, in the row's own terms: kept when the run ends (stage 3, call 14). On a
    // stone, where the stones lead from, so a Stop there shows the page as it stood at rest: the tune's start, or a chosen
    // part's first step (since 2026-12-16), at the clip as at rest.
    val runPlace = when {
        kept == null -> null
        animal?.stone != null -> RunPlace(leadMark, if (leadMark > 0) startRoom else kept - origin)
        else -> RunPlace(target, into)
    }
    if (!writing) LaunchedEffect(target, lineMarks, scroll, selectedIndex, leadEnd, animalX, place.starts) {
        letGo.writing = false
        val holds = letGo.holds(selectedIndex, following, owned, runPlace)
        val offset = with(density) { scroll.dp.roundToPx() }
        when {
            animalX != null -> {
                // How far the row is from where it is asked to stand, on the pixels it lays its marks on.
                val now = itemStarts.getOrNull(listState.firstVisibleItemIndex)?.let { (it * pxPerDp).roundToInt() + listState.firstVisibleItemScrollOffset }
                val slide = now?.let { (itemStarts[target] * pxPerDp).roundToInt() + offset - it }
                val land: suspend () -> Unit = { listState.scrollToItem(target, offset) }
                val spring: suspend () -> Unit = { listState.animateScrollToItem(target, offset) }
                // A part's first stone comes at once, as the whole tune's stones do (since 2026-12-16), with no slide from the
                // part's first step, where the page stood at rest; from anywhere else the row goes its own way.
                val far = if (animal.stone == 0 && leadMark > 0) land else spring
                walkWithStaff(listState, walk, to = animalX, follows = !holds, slide = slide, land = land, far = far)
            }
            else -> {
                walk.floatValue = Float.NaN
                val ended = letGo.ended
                when {
                    // Where the run left the row, at this staff's size and with the lead-in's room it has now (the stones go at
                    // Stop): the same steps stand where they stood, and a run stopped on a stone stands where the stones led, at
                    // the tune's start or a chosen part's first step (since 2026-12-16), as at rest.
                    ended != null && lineMarks.isNotEmpty() -> listState.scrollToItem(
                        ended.target.coerceAtMost(lineMarks.lastIndex),
                        with(density) { ((ended.into + lead) * s).dp.roundToPx() }.coerceAtLeast(0),
                    )
                    holds -> Unit
                    come.first -> listState.scrollToItem(target, offset)
                    else -> listState.animateScrollToItem(target, offset)
                }
            }
        }
        come.first = false
    }
    if (writing) WritingPlace(place, come, score, lineMarks, itemStarts, selectedIndex, heldIndex, caret, target, scroll) { rowWidth }
    // While the tune runs a long step sliding out at the row's left keeps its name and its mark in view.
    val rowSlide = remember(listState, lead, animal != null) { if (animal != null) RowSlide(listState, lead) else null }
    // The row starts a little before the first step (so the ring of before was never cut off); after the key signature's room.
    Box(
        Modifier
            .padding(start = (if (writing) StaffGeometry.writingClip(score.key, s) else StaffGeometry.notesClip(score.key) * s).dp)
            .fillMaxSize()
            .onSizeChanged { rowWidth = with(density) { it.width.toDp().value } },
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = description }
                .then(if (onClefTap != null) Modifier.beforeFirstStep(listState) { currentOnClefTap?.invoke() } else Modifier),
            // A run's lead-in is room before the first mark, and its row has the end room to scroll that room out whole.
            contentPadding = PaddingValues(
                start = ((StaffGeometry.notesStart(score.key) - StaffGeometry.notesClip(score.key) + lead) * s).dp,
                end = if (leadIn > 0) leadEnd.dp else (StaffGeometry.endPadding(running = animal != null, writing = writing) * s).dp,
            ),
        ) {
            itemsIndexed(lineMarks) { at, mark ->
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
                            fermataBeam = fermataBeams[mark.index],
                            rowSlide = rowSlide,
                            at = at,
                            names = names,
                            writeAfter = writing && mark.index != selectedIndex && caret != mark.index + 1,
                            onTapBefore = onClefTap.takeIf { at == 0 },
                            inPart = part?.contains(mark.index) == true,
                            onPartFrom = onPartFrom?.takeIf { mark.index <= owned.lastIndex }?.let { from -> { from(mark.index) } },
                            onPartTo = onPartTo?.takeIf { mark.index <= owned.lastIndex }?.let { to -> { to(mark.index) } },
                            partSpeech = partSpeech,
                        )
                    }
                    is LineMark.Breath -> BreathMark(
                        ink,
                        measurer,
                        chosen = mark.index == selectedIndex,
                        onTap = onStepTap?.let { tap -> { tap(mark.index) } },
                        writeAfter = writing && mark.index != selectedIndex && caret != mark.index + 1,
                        inPart = part?.contains(mark.index) == true,
                        onPartFrom = onPartFrom?.takeIf { mark.index <= owned.lastIndex }?.let { from -> { from(mark.index) } },
                        onPartTo = onPartTo?.takeIf { mark.index <= owned.lastIndex }?.let { to -> { to(mark.index) } },
                        partSpeech = partSpeech,
                    )
                    LineMark.BarLine -> BarLineMark(
                        ink, names,
                        onTap = onBarTap?.let { tap -> lineMarks.getOrNull(at - 1)?.lineIndex()?.let { before -> { tap(before) } } },
                    )
                }
            }
        }
        SlurLayer(tune, staffLine.slurs, places, itemStarts, listState, joinWaiting, ink, selectedIndex, names, caret ?: tune.size)
        HairpinLayer(tune, lineMarks, itemStarts, places, listState, ink, owned.size)
        BeamLayer(beamPlaces, itemStarts, listState, ink)
        if (caret != null && animal == null) {
            val caretX = StaffGeometry.caretX(lineMarks, itemStarts, StaffGeometry.caretCut(lineMarks, caret))
            val room = LocalStaffRoom.current
            val under = LocalStaffUnder.current
            val namesRow = LocalStaffNamesRow.current
            // From just over the top line to just under the names (with no names row, just under the staff), lower by the room.
            val top = StaffGeometry.BAND_TOP - 2f + room
            val foot = (if (namesRow) StaffGeometry.BAND_BOTTOM + under else BOTTOM_LINE_Y + StaffGeometry.BAND_AIR) + room
            CaretLayer(caretX, at = caret, held = heldIndex != null, itemStarts, listState, top = top, foot = foot, scale = s)
        }
        // Through a part's count-in (since 2026-12-16) the steps before it are veiled under the stones, until beat one.
        if (leadMark > 0 && animal?.stone != null) {
            PartVeil(origin, itemStarts, listState, s, Modifier.fillMaxSize(), insets = listOf(pageInset, (StaffGeometry.notesClip(score.key) * s).dp))
        }
        // The stones of a run's lead-in, under the animal that steps over them; the breath on the last of them.
        if (leadIn > 0) LeadStones(leadIn, at = animal?.stone ?: leadIn, itemStarts, listState, origin)
        if (animal != null && animalX != null) {
            WalkingAnimal(animal, { walk.floatValue.takeUnless(Float::isNaN) ?: animalX }, itemStarts, listState, breath = leadIn > 0 && animal.stone == leadIn - 1)
        }
    }
}

/**
 * The writing staff's place (since 2026-12-12, spec `2026-12-12-flute-writing-caret-and-length-round-design.md`, "The staff's
 * place"; it kept the first screen's rules before, "keep where it is until the next key writes at the end"). It moves only
 * when a key or 🧽 writes (the tune changed, or a key was let go) and then by [StaffGeometry.writingMove]: a step held in the
 * middle only as far as its head needs, else to [target] ([StaffGeometry.writingAnchor], with [scroll] past its start) when the [caret] or the step
 * before it has left the row. A chosen step holds it, and so does a drag until the tune changes. A tap moves it only when the
 * caret it placed is off the card (since 2026-12-15, the user: "exactly same as text editors ... if user tap caret should be
 * there"; [StaffGeometry.tapMove]): the clef's tap to the start, the card's to the end, a step's cut at the right edge on only
 * until the caret after it is on the card, so a second tap at the same spot lands on the same step. The caret, the target and
 * the scroll are read as they are when it moves. Since 2026-12-15 these rules are [WritingRowPlace]'s, the piano's writing row's
 * too: the staff hands it only its places and its opening.
 *
 * A staff that comes ([come]) after the first screen's is writing opened: it goes to the caret, at the end then, and the place
 * the first screen had is not carried in, nor kept as the child's any more ([LetGoPlace.release]; the first screen then follows
 * its own start). After another writing staff (a turn of the phone, or back from 🎹) the child's place stays, as before. A
 * tap is the child's place too, as a drag is ([LetGoPlace.placed]): the first screen and a turn keep it until the tune changes.
 */
@Composable
private fun WritingPlace(
    place: RowPlace,
    come: Come,
    score: Score,
    lineMarks: List<LineMark>,
    starts: List<Float>,
    selectedIndex: Int?,
    heldIndex: Int?,
    caret: Int?,
    target: Int,
    scroll: Float,
    rowWidth: () -> Float,
) {
    val listState = place.list
    val letGo = place.letGo
    val tune = score.line.items
    val s = LocalStaffScale.current
    val density = LocalDensity.current
    val nowTarget by rememberUpdatedState(target)
    val nowScroll by rememberUpdatedState(scroll)
    val nowCaret by rememberUpdatedState(caret)
    WritingRowPlace(
        listState = listState,
        starts = starts,
        scale = s,
        content = tune,
        changes = lineMarks,
        caret = caret,
        chosen = selectedIndex,
        held = heldIndex,
        rowWidth = rowWidth,
        come = come,
        opening = {
            val turned = letGo.writing
            letGo.writing = true
            if (!(turned && place.keeps(tune))) {
                if (!turned) letGo.release()
                listState.scrollToItem(nowTarget, with(density) { nowScroll.dp.roundToPx() })
            }
        },
        written = { onRow ->
            val at = (nowCaret ?: tune.size).coerceIn(0, tune.size)
            WrittenPlace(
                caret = onRow(StaffGeometry.caretX(lineMarks, starts, StaffGeometry.caretCut(lineMarks, at))),
                before = StaffGeometry.markOf(lineMarks, at - 1).takeIf { it >= 0 }?.let { onRow(starts[it]) },
                held = heldIndex?.let { index ->
                    val mark = lineMarks.indexOfStep(index).takeIf { it >= 0 } ?: return@let null
                    val heads = StaffGeometry.layout(lineMarks[mark] as LineMark.Step).heads
                    StaffGeometry.HeldPlace(onRow(starts[mark]), onRow(starts[mark] + heads.last()), last = index == tune.lastIndex)
                },
            )
        },
        caretX = { at -> StaffGeometry.caretX(lineMarks, starts, StaffGeometry.caretCut(lineMarks, at.coerceIn(0, tune.size))) },
        target = { nowTarget to with(density) { nowScroll.dp.roundToPx() } },
        // A tap is the child's place too, as a drag is: the first screen and a turn keep it until the tune changes.
        onTapped = { letGo.placed(tune) },
    )
}

/** Where a writing row's caret, the start of the step before it (none at the start) and a held step stand on screen, in dp from the row's left edge. */
internal class WrittenPlace(val caret: Float, val before: Float?, val held: StaffGeometry.HeldPlace?)

/**
 * A writing row's place (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`, "What is shared"): the flute's writing staff's
 * ([WritingPlace]) and the piano's writing row's (`PianoWriting.kt`'s `PianoPlace`), one way. When the row comes ([come]), its own
 * [opening]. Then, when [WritingSeen] says a key or 🧽 wrote ([content] changed, keyed on [changes], or the [held] step's key let
 * go; never while a step is [chosen]), it moves by [StaffGeometry.writingMove] from where [written] says the caret, the step before
 * it and the held step stand, animated; when it says a tap moved the [caret] or the choice, the row moves by
 * [StaffGeometry.tapMove] from the caret's place at rest ([caretX]), at once, never animated: on the emulator a second tap 150 ms
 * after the first was lost while the row still scrolled, as a scrolling row takes a finger's down for itself (the JVM's row gave
 * it to the step); after [onTapped]. Not
 * while the caret is hidden (none, or a step chosen). Both go to [target] for `ToAnchor`: the item and how far past its start,
 * in px. Each row hands only its own places; [starts] are its items' places at rest, drawn at [scale].
 */
@Composable
internal fun <T> WritingRowPlace(
    listState: LazyListState,
    starts: List<Float>,
    scale: Float,
    content: T,
    changes: Any?,
    caret: Int?,
    chosen: Int?,
    held: Int?,
    rowWidth: () -> Float,
    come: Come,
    opening: suspend () -> Unit,
    written: (onRow: (Float) -> Float) -> WrittenPlace,
    caretX: (Int) -> Float,
    target: () -> Pair<Int, Int>,
    onTapped: () -> Unit = {},
) {
    val density = LocalDensity.current
    val nowStarts by rememberUpdatedState(starts)
    val nowWritten by rememberUpdatedState(written)
    val nowCaretX by rememberUpdatedState(caretX)
    val nowTarget by rememberUpdatedState(target)
    val nowOpening by rememberUpdatedState(opening)
    val nowOnTapped by rememberUpdatedState(onTapped)
    val seen = remember { WritingSeen<T>() }
    LaunchedEffect(changes, chosen, held) {
        if (come.first) {
            come.first = false
            seen.came(content, held)
            nowOpening()
            return@LaunchedEffect
        }
        if (!seen.wrote(content, chosen, held)) return@LaunchedEffect
        val row = rowWidth()
        val onRow = density.onRow(listState, nowStarts, scale)
        if (row > 0f && onRow != null) {
            val at = nowWritten(onRow)
            val (item, offset) = nowTarget()
            move(listState, StaffGeometry.writingMove(row, at.caret, at.before, at.held, scale), item, offset, density.density)
        }
        seen.looked()
    }
    LaunchedEffect(caret, chosen, content, held) {
        if (!seen.tapped(content, caret, chosen, held)) return@LaunchedEffect
        nowOnTapped()
        // The caret a tap placed is in view, as a text editor's (since 2026-12-15): not while it is hidden.
        if (caret == null || chosen != null) return@LaunchedEffect
        val row = rowWidth()
        val onRow = density.onRow(listState, nowStarts, scale) ?: return@LaunchedEffect
        if (row <= 0f) return@LaunchedEffect
        val (item, offset) = nowTarget()
        move(listState, StaffGeometry.tapMove(row, onRow(nowCaretX(caret)), scale), item, offset, density.density, animated = false)
    }
}

/**
 * How the writing row's place `x` (dp at rest from its first mark, as [starts]) stands on screen, in dp from the row's left
 * edge: [rowPx] in dp, the one reading of the row's place (since 2026-12-19; this had a reading of its own, from the first
 * item past the start padding, up to half a dp from what is drawn over the row); null with none laid out. Nothing suspends
 * between this and the caller's use of it, so each place is read from the row as it is laid out now.
 */
private fun Density.onRow(listState: LazyListState, starts: List<Float>, scale: Float): ((Float) -> Float)? {
    rowPx(listState, starts, 0f, scale) ?: return null
    return { x -> (rowPx(listState, starts, x, scale) ?: 0f) / density }
}

/** The writing row moved by [move]: to [target] with [offset] px past its start, or on by its dp on screen; [animated] or at once. */
private suspend fun move(listState: LazyListState, move: StaffGeometry.WritingMove, target: Int, offset: Int, density: Float, animated: Boolean = true) {
    when (move) {
        StaffGeometry.WritingMove.Stay -> Unit
        StaffGeometry.WritingMove.ToAnchor -> if (animated) listState.animateScrollToItem(target, offset) else listState.scrollToItem(target, offset)
        is StaffGeometry.WritingMove.On -> if (animated) listState.animateScrollBy(move.by * density) else listState.scrollBy(move.by * density)
    }
}

/**
 * One motion for a click of the running tune (since 2026-11-28): the animal goes on along the row to its new place
 * [to] ([walk] is where it is drawn, in dp at rest from the row's first mark) and the row scrolls on by [slide] px,
 * both by one tween in the hop's own time ([FLASH_DURATION_MS], so the animal lands as its hop ends). While the row
 * can scroll, the two are the same distance, and the animal stays where it is on screen while the staff slides under
 * it: until then the animal slid by a tween and the row by its own spring, and the animal swayed at every click. Where
 * the row cannot scroll (its start, through the first two stones; its end, over the last notes) the animal walks.
 * Then the row is put where it was asked to stand ([land]), which moves nothing when the slide was whole.
 *
 * With no place to walk from (the animal has just come, [walk] is not a number), no [slide] to count (the row has laid
 * nothing out that the marks know) or one of more than two rows' widths (a run begun on a staff scrolled far along a
 * long tune), the animal stands on its place at once and the row goes there its own way ([far]). While the staff does
 * not follow ([follows] false: it stays where the child has it) only the animal moves. A finger on the row takes it
 * from the slide: the animal still walks to its place, and the staff comes back on the next click.
 */
private suspend fun walkWithStaff(
    listState: LazyListState,
    walk: MutableFloatState,
    to: Float,
    follows: Boolean,
    slide: Int?,
    land: suspend () -> Unit,
    far: suspend () -> Unit,
) {
    val from = walk.floatValue
    val row = listState.layoutInfo.viewportSize.width
    if (from.isNaN() || (follows && (slide == null || abs(slide) > 2 * row))) {
        walk.floatValue = to
        if (follows) far()
        return
    }
    val hop = tween<Float>(FLASH_DURATION_MS, easing = FastOutSlowInEasing)
    val by = if (follows && slide != null) slide else 0
    try {
        listState.scroll {
            var slid = 0f
            animate(0f, 1f, animationSpec = hop) { part, _ ->
                walk.floatValue = from + (to - from) * part
                if (by != 0) slid += scrollBy(by * part - slid)
            }
        }
    } catch (taken: CancellationException) {
        currentCoroutineContext().ensureActive() // replaced by the next click's: that one goes on from where this got to
        animate(walk.floatValue, to, animationSpec = hop) { place, _ -> walk.floatValue = place }
        return
    }
    if (follows) land()
}

/**
 * The running row as one of its steps reads it, to keep its name and its mark in view while it slides out at the row's
 * left ([StaffGeometry.stuck]): the row's own layout, and its lead-in's room [lead] in dp at rest, which is start
 * padding the row has scrolled away. Read where the step is drawn, never where it is composed, so a scroll moves the
 * name and recomposes nothing.
 */
@Stable
internal class RowSlide(private val listState: LazyListState, private val lead: Float) {
    /**
     * How far the start of the row's item [at] has slid out past the start of the row's first place, in dp at rest
     * with [px] pixels to one (negative while it has not); nothing for an item the row has not laid out.
     */
    fun slid(at: Int, px: Float): Float {
        val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == at } ?: return 0f
        return -item.offset / px - lead
    }
}

/**
 * The flute row's place (since 2026-12-10, the redesign's plan, call 14), kept above every screen and a turn by
 * `FluteContent`: where the row stands ([list]) and whether that is the child's place ([letGo]). A staff that comes (the
 * first screen, writing, a run, a phone turned) stands where the last one left it: the child's place, a drag or a step
 * chosen and let go, stays until the tune changes or something is lit; a place the staff followed its tune to is
 * followed again, at the new staff's own size (the first screen draws the tune bigger than writing, plan call 4).
 */
@Stable
class RowPlace(val list: LazyListState) {
    /** Drags on the page around the row, which scrolls [list] through a scrollable of its own (the first screen's). */
    val drags = MutableInteractionSource()
    internal val letGo = LetGoPlace()

    /** Whether the row stands where the child put it while it shows [tune] (a drag, a step let go). */
    fun keeps(tune: List<LineItem>): Boolean = letGo.tune == tune

    /** How many times the child has put the row somewhere: a drag begun or a step let go. */
    val moves: Int get() = letGo.moves

    /** How often the page was sent back to its start ([toStart]): the scroll effect is asked again. */
    internal var starts by mutableIntStateOf(0)
        private set

    /** The first screen's row follows its own start again, whoever put it where it is: the child, or a run that ended. */
    fun toStart() {
        letGo.release()
        starts++
    }
}

/** A [RowPlace] remembered where this is called; its [RowPlace.list] is saved as a list's place is. */
@Composable
fun rememberRowPlace(): RowPlace {
    val list = rememberLazyListState()
    return remember(list) { RowPlace(list) }
}

/**
 * Whether a staff's place is yet to be asked for the first time since it came ([TuneMarks]' scroll effect, and a writing row's,
 * [WritingRowPlace]: the piano's writing row has its own since 2026-12-15).
 */
internal class Come {
    var first = true
}

/**
 * Where the running animal keeps the row: its [target] mark and [into] it, in dp at rest from that mark's start, without the
 * lead-in's room, so a staff of any size stands there with its own. On a stone of the count-in, the mark the stones lead to
 * (the first, or a chosen part's first step since 2026-12-16) and how far before it, so a Stop there shows the page as at rest.
 */
internal class RunPlace(val target: Int, val into: Float)

/**
 * What the staff keeps of a step chosen and then let go (since 2026-11-24), of a drag (since 2026-12-10), or of a run that
 * ended (since stage 3, plan call 14: the page is one staff at rest and in a run, so the ended run's marks stand where
 * they were and the page does not jump back): whether a
 * step is [chosen] now, the [tune] as the place was left, while which the staff does not follow on by itself, and where a
 * run that [ended] left the row. Read only by the scroll effect, never drawn; kept in the row's [RowPlace].
 */
internal class LetGoPlace {
    var chosen = false
    var tune: List<LineItem>? = null

    /**
     * Whether the last staff to stand on the row was the writing staff (since 2026-12-12): a writing staff that comes after one
     * is a turn of the phone or back from 🎹, and keeps the child's place; after the first screen's it is writing opened.
     */
    var writing = false

    /** Where the animal kept the row last while a run goes on, and the tune it ran over. */
    private var run: RunPlace? = null
    private var runTune: List<LineItem>? = null

    /**
     * Where a run that ended left the row ([RunPlace]), while the staff holds it there: until [tune] changes, something is
     * lit or chosen, or the child drags the row. The scroll effect stands the row there each time it is asked, as the
     * lead-in's room (the stones) may go after the run (the final review of stage 3: holding the row's own offset slid
     * the steps left by that room).
     */
    var ended: RunPlace? = null
        private set

    /** How many times the child has put the row somewhere ([RowPlace.moves]). */
    var moves = 0
        private set

    /** The child dragged the row while it showed [tune]: the place is the child's, as after a step let go. */
    fun dragged(tune: List<LineItem>) {
        this.tune = tune
        ended = null
        moves++
    }

    /** A tap on the writing staff while it showed [tune] (the caret moved, a step chosen or let go): the child's place, as a drag's. */
    fun placed(tune: List<LineItem>) = dragged(tune)

    /**
     * Writing opened (since 2026-12-12): its staff goes to the caret, so the place the row stood at is no one's to keep, and the
     * first screen follows its own start when it comes back.
     */
    fun release() {
        chosen = false
        tune = null
        ended = null
        run = null
        runTune = null
    }

    /**
     * Whether the staff stays where the child has it, asked each time its place is: while a step is chosen
     * ([selectedIndex]), and once it is let go until [tune] changes or the staff is [following] something (a lit step,
     * the running animal). [tune] is the child's line on the first screen too, never the rest its page draws after it
     * (`TuneStaff`'s `placeLine`, since 2026-12-16). A staff the animal leads ([run], where it keeps the row) and then no longer does stays where
     * the run left it ([ended]) while it shows the tune the run ran over, Play's line of it with a rest to the piano's end
     * as much as the child's line, until [tune] changes; that is no move of the child's. A new tune in the same frame (a
     * file that ends the run) is not held.
     */
    fun holds(selectedIndex: Int?, following: Boolean, tune: List<LineItem>, run: RunPlace? = null): Boolean {
        if (selectedIndex != null) {
            chosen = true
            ended = null
            return true
        }
        if (chosen) {
            chosen = false
            if (!following) {
                this.tune = tune
                ended = null
                moves++
                return true
            }
        }
        if (run != null) {
            this.run = run
            runTune = tune
        } else {
            val last = this.run
            val ranOver = runTune
            this.run = null
            runTune = null
            if (last != null && ranOver != null && !following && sameTune(ranOver, tune)) {
                this.tune = tune
                ended = last
                return true
            }
        }
        if (this.tune == tune && !following) return true
        this.tune = null
        ended = null
        return false
    }

    /**
     * Whether [after] is the tune a run went over ([ran]): the same line, or the child's line and Play's, which goes on with a
     * rest to the piano's end (`Performance.scoreToPlay`): one step more, or, where that rest joins a rest the child's line
     * ends with, the same steps but the last.
     */
    private fun sameTune(ran: List<LineItem>, after: List<LineItem>): Boolean {
        val (shorter, longer) = if (ran.size <= after.size) ran to after else after to ran
        return when (longer.size - shorter.size) {
            0 -> shorter.dropLast(1) == longer.dropLast(1)
            1 -> longer.subList(0, shorter.size) == shorter
            else -> false
        }
    }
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
 * line. On a stone of a lead-in of [leadIn] it is the stone's place, before the step at [origin] dp at rest, the first mark's
 * or a chosen part's first step's (since 2026-12-16; [StaffGeometry.stoneX]).
 */
internal fun animalX(animal: StaffAnimal, tune: List<LineItem>, lineMarks: List<LineMark>, starts: List<Float>, leadIn: Int = 0, origin: Float = 0f): Float? {
    if (tune.getOrNull(animal.index) == null) return null
    animal.stone?.let { return StaffGeometry.stoneX(it, leadIn, origin) }
    // Listen to me walks a tie (or an octave slur) as one note: past its first note the animal goes on onto the next.
    val (index, at) = HeardAsOne.placeOf(tune, animal.index, animal.at)
    val step = lineMarks.indexOfStep(index)
    if (step < 0) return null
    val mark = lineMarks[step] as LineMark.Step
    return starts[step] + StaffGeometry.headRoom(mark) + StaffGeometry.beatX(mark.parts, at)
}

/**
 * The room of what stands between [animal]'s place and the beat's room before it, in dp at rest, for the staff to keep
 * the beat before whole in view ([StaffGeometry.runKept]): with the animal on a head, the bar line and the breath
 * before it and the step's own sign; none inside a note, where the beat before is the note's own, and none on a stone.
 */
internal fun roomBefore(animal: StaffAnimal, tune: List<LineItem>, lineMarks: List<LineMark>): Float {
    if (animal.stone != null || tune.getOrNull(animal.index) == null) return 0f
    val (index, at) = HeardAsOne.placeOf(tune, animal.index, animal.at)
    val step = lineMarks.indexOfStep(index)
    if (step < 0) return 0f
    val mark = lineMarks[step] as LineMark.Step
    var left = at
    for ((piece, part) in mark.parts.withIndex()) {
        if (part !is StepPart.Length) continue
        if (left == Duration.ZERO) {
            if (piece > 0) return if (mark.parts[piece - 1] == LineMark.BarLine) BAR_SLOT else 0f
            val marksBefore = lineMarks.subList(0, step).takeLastWhile { it !is LineMark.Step }
            return StaffGeometry.headRoom(mark) + marksBefore.fold(0f) { room, before -> room + StaffGeometry.markWidth(before) }
        }
        if (left < part.length.duration) return 0f
        left -= part.length.duration
    }
    return 0f
}

/**
 * The knob's animal while the tune runs, walking the staff at the knob's height
 * ([StaffGeometry.animalY]: [StaffGeometry.ANIMAL_Y], or higher over a staff drawn smaller) over the step it stands for (the user's pick of the evening of
 * 2026-11-04, "A": like the metronome's beat bubbles, never two hops in one place): over the
 * step's head when the step begins, then on each click over that beat's place
 * ([StaffGeometry.beatX]), so a half note is two places and a whole note four, across bar lines and breaths too, in
 * Play and in Your turn alike. [place] is where it is drawn along the row, on its way to each new place as it hops
 * ([walkWithStaff]: the staff slides with it, so since 2026-11-28 it stands still on screen, at the row's second
 * place, while the staff can scroll, and walks only where the row begins and ends). It is
 * one layer over the row, placed from the row's own layout at every frame, so it moves with the
 * staff's scrolling and never recomposes for it; the row's edges clip it, so a staff dragged back
 * hides it rather than sliding it over the knob. Facing right, sized in dp like the staff's other
 * text, and silent to a screen reader. With [breath], on the last stone of a run's lead-in (since 2026-11-28), the
 * breath's face stands beside it ([LeadBreath]): it moves along with the animal and does not hop.
 */
@Composable
private fun WalkingAnimal(animal: StaffAnimal, place: () -> Float, starts: List<Float>, listState: LazyListState, breath: Boolean = false) {
    val s = LocalStaffScale.current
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
                    val middle = rowPx(listState, starts, place(), s) ?: return@offset IntOffset(-box.roundToPx() * 4, 0)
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
 * The flute's row as the staff lays it out: what it draws ([line], [StaffLine.of], read off the score with no rule applied)
 * and where each mark starts along the row ([starts], dp at rest at the staff's scale, in whole pixels:
 * [StaffGeometry.itemStarts], one more than the marks). The first screen works it out once a page ([rememberStaffRow]) and
 * hands it to its staff, its band, its gesture and its piano's lines alike (the review of 2026-12-16 and its second round);
 * the writing staff works out its own.
 */
@Immutable
class StaffRow(val line: StaffLine, val starts: List<Float>) {
    val marks: List<LineMark> get() = line.marks
}

/**
 * [score]'s [StaffRow] at [scale], remembered while the score, the scale, the screen's density and text size and the app's
 * language stand. With a names row ([names]) a step whose name is wider than its room at the names' floor widens for it
 * (since 2026-12-17, four more languages, the user's pick B: [nameRooms]), so the staff, its layers, its taps and the
 * piano's lines all stand on the widened row; each name is measured once, as [StepPill] draws it. A page with no names row
 * (a duet on its side) draws no name, and no step widens there.
 */
@Composable
internal fun rememberStaffRow(score: Score, scale: Float, names: Boolean): StaffRow {
    val density = LocalDensity.current
    val resources = LocalResources.current
    val locales = resources.configuration.locales
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleMedium.copy(fontSize = StaffGeometry.NAME_FLOOR.dp.asTextSize())
    val engraved = remember(score) { StaffLine.of(score) }
    // A name's width stands while the density, the language and the style do: a held key grows its note several times a second,
    // and each growth measured every name again (the final review, 2026-12-18).
    val widths = remember(density, locales, style) { HashMap<WrittenPitch, Float>() }
    val line = remember(engraved, scale, density, locales, style, names) {
        if (!names) return@remember engraved
        nameRooms(engraved, score.line.items, scale) { pitch ->
            widths.getOrPut(pitch) {
                with(density) { measurer.measure(noteText(resources, pitch), style, softWrap = false, maxLines = 1).size.width.toDp().value }
            }
        }
    }
    return remember(line, scale, density.density) { StaffRow(line, StaffGeometry.itemStarts(line.marks, scale, density.density)) }
}

/**
 * What a step or a breath says of the chosen part to a screen reader, in the app's language (since 2026-12-15, spec
 * `2026-12-15-flute-play-a-part-design.md`, "A screen reader"): its two actions' words, [from] and [to], and the words a step in
 * the part says after its name and length ([inPart]).
 */
@Immutable
private class PartSpeech(val from: String, val to: String, private val inside: String) {
    /** ", in the chosen part" for a step [inPart], else nothing. */
    fun inPart(inPart: Boolean): String = if (inPart) ", $inside" else ""
}

@Composable
private fun rememberPartSpeech(): PartSpeech {
    val from = stringResource(R.string.flute_part_from)
    val to = stringResource(R.string.flute_part_to)
    val inside = stringResource(R.string.flute_part_in)
    return remember(from, to, inside) { PartSpeech(from, to, inside) }
}

/**
 * The chosen part to a screen reader, in a step's or a breath's `clearAndSetSemantics` (since 2026-12-15; the first screen at
 * rest, [onFrom] not null): "Choose a part from here" ([onFrom]), also its long click, which TalkBack's double tap and hold is,
 * and, with a part ([onTo] not null), "End the part here".
 */
private fun SemanticsPropertyReceiver.partActions(speech: PartSpeech, onFrom: (() -> Unit)?, onTo: (() -> Unit)?) {
    if (onFrom == null) return
    onLongClick(label = speech.from) { onFrom(); true }
    customActions = listOfNotNull(
        CustomAccessibilityAction(speech.from) { onFrom(); true },
        onTo?.let { to -> CustomAccessibilityAction(speech.to) { to(); true } },
    )
}

/**
 * What a screen reader says for a note or a rest called [name] lasting [length]: a quarter, a half or three quarters of a
 * beat, whole beats, or whole beats and a quarter, a half or three quarters (a note tied to the same note is read out once
 * with its whole length, since 2026-11-25).
 */
@Composable
internal fun lengthWords(name: String, length: Duration): String {
    val beats = length / Duration.QUARTER
    return when (length % Duration.QUARTER) {
        Duration.ZERO -> pluralStringResource(R.plurals.flute_note_beats, beats, name, beats)
        Duration.SIXTEENTH -> if (beats == 0) stringResource(R.string.flute_note_quarter_beat, name) else pluralStringResource(R.plurals.flute_note_beats_and_quarter, beats, name, beats)
        Duration.EIGHTH -> if (beats == 0) stringResource(R.string.flute_note_half_beat, name) else pluralStringResource(R.plurals.flute_note_beats_and_half, beats, name, beats)
        else -> if (beats == 0) stringResource(R.string.flute_note_three_quarters_beat, name) else pluralStringResource(R.plurals.flute_note_beats_and_three_quarters, beats, name, beats)
    }
}

/**
 * One note or rest as written: its parts ([LineMark.Step.parts]), a piece per length with a bar line between two of
 * them where it crosses one, a note's heads tied, its names under them ([NameRow]) and, under
 * those, what it earned ([MarkRow]: [mark], or the wrong note [heard] for it). A screen reader
 * hears it once, by its whole length, then what it earned. The lit step stands on its yellow rectangle (`drawLitBand`,
 * since 2026-12-12), drawn under its neighbors, so the rectangle stops at their room and never covers a name, a head or
 * a bar line beside it; its name pill keeps its ink outline. With [onTap] (the writing staff, since 2026-11-24) a tap
 * anywhere in its box, the staff's height and the step's width, chooses it for the keys to change; a screen reader
 * hears it as "selected" when it is the [chosen] one, and can tap it ("Change this note"). A step narrower than 48 dp takes
 * taps a little beyond its box (a touch target is never less); with [onTapBefore] (the row's first step, since 2026-12-15) a
 * tap there before its left edge is that instead, the clef's, as the room it lands in is the clef's. [inPart] and
 * [onPartFrom], [onPartTo]: the chosen part to a screen reader ([partActions], since 2026-12-15).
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
    fermataBeam: Float? = null,
    rowSlide: RowSlide? = null,
    at: Int = 0,
    names: Boolean = true,
    writeAfter: Boolean = false,
    onTapBefore: (() -> Unit)? = null,
    inPart: Boolean = false,
    onPartFrom: (() -> Unit)? = null,
    onPartTo: (() -> Unit)? = null,
    partSpeech: PartSpeech,
) {
    val s = LocalStaffScale.current
    val room = LocalStaffRoom.current
    val under = LocalStaffUnder.current
    val namesRow = LocalStaffNamesRow.current
    val marksRow = LocalStaffMarksRow.current
    val currentOnTap by rememberUpdatedState(onTap)
    val tap = Modifier.stepTap(onTap, onTapBefore)
    val fingerTaps = LocalStaffStepTaps.current
    val changeLabel = stepActionLabel(writeAfter)
    val name = when (item) {
        is Sounding -> lengthWords(noteLabel(item.pitch), item.duration).let {
            if (item.slurred) stringResource(R.string.flute_note_joined, it) else it
        }
        is Silence -> lengthWords(stringResource(R.string.flute_rest), item.duration)
        Breath -> stringResource(R.string.flute_breath_here)
    }
    val earned = when {
        heard != null -> stringResource(R.string.flute_mark_heard, noteLabel(WrittenPitch.spelledLike(heard, (item as? Sounding)?.pitch)))
        mark != null -> stringResource(mark.spoken)
        else -> null
    }
    // A step's marks and loud and soft follow its name and length (since 2026-12-09), before what it earned; a step in the
    // chosen part says so first (since 2026-12-15).
    val named = name + partSpeech.inPart(inPart) + (markWords(item.marks) ?: "")
    val description = if (earned == null) named else "$named, $earned"
    // A sign (♯ ♭ ♮, since 2026-11-16) takes its room before the first head; everything after it moves right by it.
    val layout = remember(step) { StaffGeometry.layout(step) }
    Box(
        modifier = Modifier
            .zIndex(if (lit || growing) -1f else 0f)
            .size((layout.width * s).dp, tuneStaffHeight(s, room, under, namesRow, marksRow))
            .clearAndSetSemantics {
                contentDescription = description
                if (onTap != null) stepAction(changeLabel, chosen) { currentOnTap?.invoke() }
                partActions(partSpeech, onPartFrom, onPartTo)
            }
            .then(if (onTap != null && fingerTaps) tap else Modifier)
            .drawBehind {
                // Read where the step is drawn, and only by the lit one: a scroll draws that one step again, no other.
                val slid = if (lit && rowSlide != null) rowSlide.slid(at, s * density) else 0f
                atStaff(s, room) {
                    drawStep(item, step, layout, lit, growing, ink, stemTops, slid, under, namesRow, fermataBeam)
                }
            },
    ) {
        // On a running staff the name and the mark go along with the part of a long step still in view; a step a beat
        // long has nowhere to go, and gets no layer.
        val along: Modifier = rowSlide?.takeIf { layout.width > StaffGeometry.BEAT_WIDTH + layout.headRoom }?.let { row ->
            Modifier.graphicsLayer { translationX = StaffGeometry.stuck(layout, row.slid(at, s * density)) * s * density }
        } ?: Modifier
        // The first screen draws no names at rest (since 2026-12-10): their room stays, so nothing moves when they come.
        // With no names row (since 2026-12-11) none, and a marks row, where there is one, stands where the names stood.
        if (names && namesRow) NameRow(item, layout, Modifier.offset(y = ((StaffGeometry.namesMiddle(room, under) - StaffGeometry.PILL_HEIGHT / 2) * s).dp), along)
        // With no marks row (a page with the piano, since 2026-12-11) none: its room is the music's.
        if (marksRow) {
            MarkRow(
                mark, heard, heardNow, pitch, instead = instead, written = (item as? Sounding)?.pitch,
                modifier = Modifier.offset(x = (layout.headRoom * s).dp, y = ((StaffGeometry.marksTop(namesRow) + room + under) * s).dp).then(along),
            )
        }
    }
}

/**
 * The name of one step under its notes: one pill (since 2026-11-25, the user's pick "3": one key held once reads as one
 * note), as wide as the step's room on the staff less [StaffGeometry.PILL_GAP], its sign's room and the bar lines it
 * crosses included, in its letter's color, with the name under the first head (in the first beat's room); a gray 💤 pill
 * for a rest; each bar line the step crosses drawn through the pill. Until then a pill per piece, tied under them.
 */
@Composable
private fun NameRow(item: LineItem, layout: StaffGeometry.StepLayout, modifier: Modifier = Modifier, along: Modifier = Modifier) {
    val s = LocalStaffScale.current
    Box(modifier = modifier.height((StaffGeometry.PILL_HEIGHT * s).dp)) {
        StepPill(item, layout, Modifier.padding(start = (StaffGeometry.PILL_GAP / 2 * s).dp), along)
    }
}

/**
 * A step's one pill: the note's name in its letter's color, or 💤 on gray for a rest, and the bar lines it crosses.
 * [along] moves the name inside the pill: on a running staff it goes along with the part of a long pill still in view
 * ([StaffGeometry.stuck], since 2026-11-28). Its outline is the ink whether the step is lit or not: the current step's
 * yellow is the rectangle behind it (since 2026-12-12; a yellow outline from 2026-12-11, a ring round the pill before).
 * Its corners are nearly square ([StaffGeometry.PILL_RADIUS], since 2026-12-12).
 */
@Composable
private fun StepPill(item: LineItem, layout: StaffGeometry.StepLayout, modifier: Modifier = Modifier, along: Modifier = Modifier) {
    val s = LocalStaffScale.current
    val colors = FluteTheme.colors
    val shape = RoundedCornerShape((StaffGeometry.PILL_RADIUS * s).dp)
    val fill = (item as? Sounding)?.let { noteColor(it.pitch) } ?: colors.track
    val barColor = colors.text
    Box(
        modifier = modifier
            .size(((layout.width - StaffGeometry.PILL_GAP) * s).dp, (StaffGeometry.PILL_HEIGHT * s).dp)
            .testTag(NAME_PILL_TAG)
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
            modifier = along
                .testTag(NAME_TAG)
                .width(((StaffGeometry.BEAT_WIDTH + layout.headRoom - StaffGeometry.PILL_GAP) * s).dp)
                .fillMaxHeight()
                .padding(horizontal = OutlineWidth), // inside the outline, so the octave figure never meets it
        ) {
            if (item is Sounding) {
                Text(
                    noteText(item.pitch),
                    style = MaterialTheme.typography.titleMedium,
                    color = InkOnFill,
                    maxLines = 1,
                    autoSize = shrinkTo(StaffGeometry.NAME_FLOOR.dp, nameMost(s)),
                )
            } else {
                Emoji(SLEEP_EMOJI, size = (14 * s).dp, modifier = Modifier.testTag(REST_SLEEP_TAG))
            }
        }
    }
}

/** A bar line through a step's pill, centered at [x] px from its left: as [PillBarLine] draws one between two steps. */
private fun DrawScope.drawPillBarLine(x: Float, color: Color) {
    val width = PillBarLineWidth.toPx()
    drawRoundRect(color, topLeft = Offset(x - width / 2, 0f), size = Size(width, size.height), cornerRadius = CornerRadius(width / 2))
}

/** A bar line's width through the names. */
private val PillBarLineWidth = 3.dp

/** A bar line through the names, as tall as a pill, in the text color like the staff's. */
@Composable
private fun PillBarLine() {
    val s = LocalStaffScale.current
    Box(
        modifier = Modifier
            .size(PillBarLineWidth, (StaffGeometry.PILL_HEIGHT * s).dp)
            .clip(RoundedCornerShape(PillBarLineWidth / 2))
            .background(FluteTheme.colors.text)
            .testTag(NAME_BAR_TAG),
    )
}

/**
 * The most a name's letters are at the staff's scale [s] ([StaffGeometry.nameSize]): never under their floor, which a staff
 * drawn at 0.62 would pass (since 2026-12-09).
 */
@Composable
private fun nameMost(s: Float): TextUnit {
    val most = StaffGeometry.nameSize(s).sp
    val floor = StaffGeometry.NAME_FLOOR.dp.asTextSize()
    return if (most.value < floor.value) floor else most
}

/**
 * A bar line across the staff, and through the names under it while they are drawn ([names]; the room stays blank). With
 * [onTap] (the writing staff, since 2026-12-12) its whole slot takes a tap, the tap on the step before it (the caret right
 * after it; a second tap there chooses it, since 2026-12-15); a screen reader is not stopped at it, as that step offers the
 * same ("Write after this note").
 */
@Composable
private fun BarLineMark(ink: StaffInk, names: Boolean, onTap: (() -> Unit)? = null) {
    val s = LocalStaffScale.current
    val room = LocalStaffRoom.current
    val under = LocalStaffUnder.current
    val namesRow = LocalStaffNamesRow.current
    val barTap = Modifier.stepTap(onTap)
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .size((BAR_SLOT * s).dp, tuneStaffHeight(s, room, under, namesRow, LocalStaffMarksRow.current))
            .then(if (onTap != null) barTap else Modifier)
            .drawBehind {
                atStaff(s, room) {
                    drawLine(ink.line, Offset(BAR_SLOT / 2, TOP_LINE_Y), Offset(BAR_SLOT / 2, BOTTOM_LINE_Y), BAR_LINE_WIDTH)
                }
            },
    ) {
        if (names && namesRow) Box(Modifier.offset(y = ((StaffGeometry.namesMiddle(room, under) - StaffGeometry.PILL_HEIGHT / 2) * s).dp)) { PillBarLine() }
    }
}

/**
 * A breath: no time, only a little room for the breath mark in the top space and the breathing face over the staff; no
 * name. With [onTap] (the writing staff, since 2026-11-24) it can be chosen like a step, and the [chosen] one has the
 * lit steps' yellow rectangle behind it, its slot wide, from over its face to just under the staff (since 2026-12-12; a
 * yellow ring round its face from 2026-11-28, a disc behind it before). [inPart] and [onPartFrom], [onPartTo]: the chosen
 * part to a screen reader, as a step's ([partActions]).
 */
@Composable
private fun BreathMark(
    ink: StaffInk,
    measurer: TextMeasurer,
    chosen: Boolean = false,
    onTap: (() -> Unit)? = null,
    writeAfter: Boolean = false,
    inPart: Boolean = false,
    onPartFrom: (() -> Unit)? = null,
    onPartTo: (() -> Unit)? = null,
    partSpeech: PartSpeech,
) {
    val s = LocalStaffScale.current
    val room = LocalStaffRoom.current
    val under = LocalStaffUnder.current
    val namesRow = LocalStaffNamesRow.current
    val description = stringResource(R.string.flute_breath_here) + partSpeech.inPart(inPart)
    val changeLabel = stepActionLabel(writeAfter)
    val currentOnTap by rememberUpdatedState(onTap)
    val tap = Modifier.stepTap(onTap)
    val fingerTaps = LocalStaffStepTaps.current
    val face = staffText(measurer, BREATH_EMOJI, BREATH_FACE_SIZE)
    Spacer(
        modifier = Modifier
            .size((BREATH_SLOT * s).dp, tuneStaffHeight(s, room, under, namesRow, LocalStaffMarksRow.current))
            // Chosen, it is drawn under the steps beside it, as a lit step is: a flag reaching past the step before stays whole.
            .zIndex(if (chosen) -1f else 0f)
            .clearAndSetSemantics {
                contentDescription = description
                if (onTap != null) stepAction(changeLabel, chosen) { currentOnTap?.invoke() }
                partActions(partSpeech, onPartFrom, onPartTo)
            }
            .then(if (onTap != null && fingerTaps) tap else Modifier)
            .drawBehind {
                atStaff(s, room) {
                    val x = BREATH_SLOT / 2
                    // A breath has no name: its rectangle ends just under the staff, its marks' room and the names row left out.
                    if (chosen) drawLitBand(BREATH_SLOT, BREATH_FACE_Y, ink, under = 0f, namesRow = false)
                    // The font's comma, at the size and place of the one drawn before 2026-11-24: its foot on the top line's 9.75.
                    drawMusicSymbol(
                        ink.symbols, MusicSymbols.BREATH, x, TOP_LINE_Y + 9.75f,
                        StaffGeometry.EM * StaffGeometry.BREATH_SHARE, ink.line, Paint.Align.CENTER,
                    )
                    drawTextCentered(face, Offset(x, BREATH_FACE_Y))
                }
            },
    )
}
