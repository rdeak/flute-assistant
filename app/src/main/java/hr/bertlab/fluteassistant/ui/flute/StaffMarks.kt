// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.flute.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.RETRY_STAR_ALPHA
import hr.bertlab.fluteassistant.ui.common.STAR_EMOJI
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteText
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill

// The marks' row under the names: what a step earned in "Your turn", the note heard instead, and the bubble while the
// phone listens.

/** A step's room in the marks' row, a beat's, for the tests to see where what it earned stands. */
internal const val MARK_ROW_TAG = "staff_mark_row"

/** A bubble in the marks' row (the heard note's, the listening dots'), for the tests to measure. */
internal const val MARK_BUBBLE_TAG = "staff_mark_bubble"

/** The arrow beside the live bubble, for the tests to see where it stands. */
internal const val PITCH_ARROW_TAG = "staff_pitch_arrow"

/**
 * The picture a mark is drawn with; a retry's star is the first try's, drawn faint ([RETRY_STAR_ALPHA]). Another note and
 * nothing have none of their own: the heard note's bubble and the listening dots stand for them.
 */
private val StepMark.emoji: String?
    get() = when (this) {
        StepMark.FIRST_TRY, StepMark.RETRY -> STAR_EMOJI
        StepMark.HIGH -> HIGH_EMOJI
        StepMark.LOW -> LOW_EMOJI
        StepMark.SHORT -> SHORT_EMOJI
        StepMark.LONG -> LONG_EMOJI
        StepMark.TONGUED -> TONGUED_EMOJI
        StepMark.EARLY -> EARLY_EMOJI
        StepMark.LATE -> LATE_EMOJI
        StepMark.OTHER, StepMark.NOTHING -> null
    }

/** What a screen reader says a step earned. */
@get:StringRes
internal val StepMark.spoken: Int
    get() = when (this) {
        StepMark.FIRST_TRY -> R.string.flute_mark_first_try
        StepMark.RETRY -> R.string.flute_mark_retry
        StepMark.HIGH -> R.string.flute_mark_high
        StepMark.LOW -> R.string.flute_mark_low
        StepMark.SHORT -> R.string.flute_mark_short
        StepMark.LONG -> R.string.flute_mark_long
        StepMark.TONGUED -> R.string.flute_mark_tongued
        StepMark.EARLY -> R.string.flute_mark_early
        StepMark.LATE -> R.string.flute_mark_late
        StepMark.OTHER -> R.string.flute_mark_other
        StepMark.NOTHING -> R.string.flute_mark_nothing
    }

/**
 * The marks row of one step, in the first beat's room so what stands there stands under the head
 * and the name: under the note whose time it is, the note the phone hears right now ([heardNow]) as a
 * bubble, else the wrong note [heard] for it as a bubble; otherwise the star the step earned ([mark], faint after a
 * retry) or, since 2026-11-14, the sign in its place for the right note played off (too high, too low, let go too
 * early), since 2026-11-27 ⬅️ or ➡️ for one begun before or after its time, the bubble of the note
 * heard [instead] for one marked "another note", and the grey listening dots for one "not heard", else nothing. (The
 * dots under a step the animal waited on in silence went with the run that waited, 2026-11-27.) A note sounding off its
 * pitch ([pitch]) has its arrow just right of its bubble, over the next step's marks room, which is empty then; the
 * bubble does not move. Sized in dp like the staff's other text, so large text never pushes it out of the row.
 */
@Composable
internal fun MarkRow(
    mark: StepMark?,
    heard: Int?,
    heardNow: Int?,
    pitch: Pitch?,
    modifier: Modifier = Modifier,
    instead: Int? = null,
    written: WrittenPitch? = null,
) {
    val s = LocalStaffScale.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size((StaffGeometry.BEAT_WIDTH * s).dp, (StaffGeometry.MARKS_HEIGHT * s).dp).testTag(MARK_ROW_TAG),
    ) {
        when {
            heardNow != null -> HeardBubble(heardNow, written, arrow = pitch)
            heard != null -> HeardBubble(heard, written)
            mark == StepMark.OTHER && instead != null -> HeardBubble(instead, written)
            mark == StepMark.NOTHING -> ListeningBubble()
            mark != null -> mark.emoji?.let { emoji ->
                Emoji(
                    emoji,
                    size = (StaffGeometry.MARK_SIZE * s).dp,
                    modifier = if (mark == StepMark.RETRY) Modifier.alpha(RETRY_STAR_ALPHA) else Modifier,
                )
            }
        }
    }
}

/** The smallest a bubble's name is drawn, in dp: under it a bubble widens into a pill ([bubbleWidth]). */
private val BUBBLE_FLOOR = 9.dp

/**
 * How wide a bubble in the marks row is: its circle, as tall as the row, where [text] is whole in it at [BUBBLE_FLOOR];
 * else a pill as wide as the text needs there, [inset] either side (since 2026-12-17, four more languages: "Sol♯³" and,
 * on a page drawn small, "G♯⁴"; one rule, as the staff's steps widen for their names).
 */
@Composable
private fun bubbleWidth(text: AnnotatedString, inset: Dp): Dp {
    val s = LocalStaffScale.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleMedium.copy(fontSize = BUBBLE_FLOOR.asTextSize())
    val name = remember(text, style, density) {
        with(density) { measurer.measure(text, style, softWrap = false, maxLines = 1).size.width.toDp() }
    }
    return maxOf((StaffGeometry.MARKS_HEIGHT * s).dp, name + inset * 2 + MEASURED_NAME_AIR.dp)
}

/**
 * A note heard for a step, under it in the marks row: the note the phone hears right now under
 * the note whose time it is (the child sees the phone listening, and what it makes of their
 * sound, before anything is judged), or the wrong note last heard for it, left while its line
 * stands so there is time to read it: a round bubble as tall as the marks row, filled in
 * the heard letter's colour with its name, the way the tuner shows another note under the home
 * ring. The child reads "written G, heard A" from the pill and the bubble. Chosen on 2026-11-04
 * over the ❌ (which said nothing about what came out) and over the names in green (which doubled
 * the pill above and broke the one-colour-per-letter code); live since the same night, after a
 * child whose repeat went unheard saw nothing happen at all.
 */
@Composable
private fun HeardBubble(midi: Int, written: WrittenPitch?, arrow: Pitch? = null) {
    // The written note's spelling when it is that note (D♯ under a written D♯, since 2026-12-02), else the app's.
    val heard = WrittenPitch.spelledLike(midi, written)
    val text = noteText(heard)
    // The name stands inside the outline, so the octave figure never meets it.
    val width = bubbleWidth(text, OutlineWidth)
    MarkBubble(text, fill = noteColor(heard), edge = FluteTheme.colors.outline, ink = InkOnFill, inset = OutlineWidth, width = width)
    if (arrow != null) PitchArrow(arrow, width)
}

/**
 * A round bubble in the marks' row under a step: [text] in [ink] on [fill] inside an [edge], the text [inset] from the edge;
 * [width] wider than the row is tall makes it a pill, centred where the circle stands.
 */
@Composable
private fun MarkBubble(text: AnnotatedString, fill: Color, edge: Color, ink: Color, inset: Dp = 0.dp, width: Dp? = null) {
    val s = LocalStaffScale.current
    val height = (StaffGeometry.MARKS_HEIGHT * s).dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .requiredSize(width ?: height, height)
            .testTag(MARK_BUBBLE_TAG)
            .clip(CircleShape)
            .background(fill)
            .border(OutlineWidth, edge, CircleShape)
            .padding(horizontal = inset),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = ink,
            maxLines = 1,
            autoSize = shrinkTo(BUBBLE_FLOOR, (14 * s).sp),
        )
    }
}

/**
 * The arrow beside the live bubble of the right note sounding off its pitch ([Pitch.HIGH]: down, a little lower), its
 * middle just right of the bubble's edge, overlapping it by a dp as in the mockup the user picked from on 2026-11-14:
 * [StaffGeometry.PITCH_ARROW_X] beside the circle, and as far past a pill's edge ([bubble], the bubble's width).
 */
@Composable
private fun PitchArrow(pitch: Pitch, bubble: Dp) {
    val s = LocalStaffScale.current
    val x = bubble.value / 2 / s + StaffGeometry.PITCH_ARROW_X - StaffGeometry.MARKS_HEIGHT / 2
    Emoji(
        // The arrow the note will earn if it stays there.
        when (pitch) {
            Pitch.HIGH -> HIGH_EMOJI
            Pitch.LOW -> LOW_EMOJI
        },
        size = (StaffGeometry.PITCH_ARROW_SIZE * s).dp,
        modifier = Modifier.offset(x = (x * s).dp).testTag(PITCH_ARROW_TAG),
    )
}

/**
 * The phone listened and heard nothing, under a step marked [StepMark.NOTHING]: the [HeardBubble]'s shape in grey with
 * "…", the tuner's home ring in silence. (Until 2026-11-27 it also stood under the step the old run's animal waited
 * over in silence; that went with that run.)
 */
@Composable
private fun ListeningBubble() {
    val colors = FluteTheme.colors
    MarkBubble(AnnotatedString("…"), fill = colors.card, edge = colors.border, ink = colors.mutedText)
}


/**
 * The signs a step of "Your turn" earns in the star's place when the right note was played off (since 2026-11-14, the
 * user's pick "2C" and the hourglass): too high (and the arrow beside a note sounding high), too low, let go before it
 * was long enough. Drawn as the star is.
 */
private const val HIGH_EMOJI = "⬇️" // down arrow: a little lower
private const val LOW_EMOJI = "⬆️" // up arrow: a little higher
private const val SHORT_EMOJI = "⏳" // hourglass: hold it longer

/** The sign of a note held past its written length (since 2026-11-16, the user's pick "3A"), drawn as the others. */
private const val LONG_EMOJI = "✋" // raised hand: let go sooner
private const val TONGUED_EMOJI = "✂️" // scissors: a joined note started with the tongue (since 2026-11-16)

/** The signs of the right note begun before or after its time (since 2026-11-27, the beat run): left and right, the way the staff runs. */
private const val EARLY_EMOJI = "⬅️" // left arrow: wait for the tick
private const val LATE_EMOJI = "➡️" // right arrow: a little sooner
