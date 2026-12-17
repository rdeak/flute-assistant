// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.Flight
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.RETRY_STAR_ALPHA
import hr.bertlab.fluteassistant.ui.common.STAR_EMOJI
import hr.bertlab.fluteassistant.ui.common.dashedBorder
import hr.bertlab.fluteassistant.ui.common.drawTextCentred
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteName
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import hr.bertlab.fluteassistant.ui.theme.Sun
import kotlin.math.roundToInt

/**
 * One place per note of the round: a star when found on the first try, a faint star when it
 * took more, a yellow dot for the one being asked and a dashed circle for the rest. The
 * score and the accuracy at a glance, without a number. Upright they are one row under the
 * stage; with [twoColumns], in the right column of a phone on its side, two columns of five,
 * the first five down the left one, each [place] large and [gap] apart (28 and 7 on every phone since 2026-12-03, when the
 * ⬅️ took the game pills' place; 23 and 4 on a short phone before).
 */
@Composable
fun RoundProgress(
    results: List<Boolean>,
    roundOver: Boolean,
    modifier: Modifier = Modifier,
    twoColumns: Boolean = false,
    place: Dp = PlaceSize,
    gap: Dp = 7.dp,
) {
    val description = pluralStringResource(
        R.plurals.round_progress,
        NotesRound.ROUND_LENGTH,
        results.size,
        NotesRound.ROUND_LENGTH,
    )
    if (twoColumns) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = modifier.clearAndSetSemantics { contentDescription = description },
        ) {
            repeat(2) { column ->
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(NotesRound.ROUND_LENGTH / 2) { row ->
                        Place(index = column * (NotesRound.ROUND_LENGTH / 2) + row, results = results, roundOver = roundOver, size = place)
                    }
                }
            }
        }
        return
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        repeat(NotesRound.ROUND_LENGTH) { index -> Place(index, results, roundOver) }
    }
}

/** One note's place, [size] large: its star, the yellow dot of the note being asked, or an empty dashed circle. */
@Composable
private fun Place(index: Int, results: List<Boolean>, roundOver: Boolean, size: Dp = PlaceSize) {
    val colors = FluteTheme.colors
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        when {
            index < results.size -> Emoji(
                STAR_EMOJI,
                fontSize = (STAR_FONT * (size / PlaceSize)).roundToInt(),
                modifier = Modifier.alpha(if (results[index]) 1f else RETRY_STAR_ALPHA),
            )
            index == results.size && !roundOver -> Box(
                Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Sun)
                    .border(OutlineWidth, colors.outline, CircleShape),
            )
            else -> Box(
                Modifier
                    .size(size)
                    .dashedBorder(OutlineWidth / 2, colors.border, CircleShape),
            )
        }
    }
}

private val PlaceSize = 28.dp

/** A place's star, at the full place: it shrinks with a smaller one. */
private const val STAR_FONT = 22

/**
 * Hold's round (2026-11-28): one place per balloon, a small balloon in its note's colour for each flown, its letter in
 * its middle (since 2026-12-01), as big as its note was long ([HoldGeometry.placeShare]) and pale when it flew at a
 * second try, the faint star's meaning; the yellow dot for the balloon up now and a dashed circle for the rest.
 * Described as the stars are. Upright one row under the card; with [column], in the right column of a phone on its
 * side, one column. Find's and Hear's [RoundProgress] is not changed by it.
 */
@Composable
internal fun BalloonRow(
    flights: List<Flight>,
    roundOver: Boolean,
    modifier: Modifier = Modifier,
    column: Boolean = false,
    place: Dp = PlaceSize,
    gap: Dp = 6.dp,
) {
    val length = HoldRules().roundLength
    val description = pluralStringResource(R.plurals.round_progress, length, flights.size, length)
    val letters = rememberMiniLetters(flights, place)
    if (column) {
        Column(
            verticalArrangement = Arrangement.spacedBy(gap),
            modifier = modifier.clearAndSetSemantics {
                contentDescription = description
                miniLetters = letters
            },
        ) {
            repeat(length) { BalloonPlace(it, flights, letters, roundOver, place) }
        }
        return
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .clearAndSetSemantics {
                contentDescription = description
                miniLetters = letters
            },
    ) {
        repeat(length) { BalloonPlace(it, flights, letters, roundOver, place) }
    }
}

/**
 * A flown balloon's letter as drawn, for a test ([MiniLettersKey]): its size and its width at that size, in the units of
 * [MiniBalloon]'s 28-unit grid, so the share a balloon is drawn at does not change them.
 */
internal data class MiniLetter(val size: Float, val width: Float)

internal val MiniLettersKey = SemanticsPropertyKey<List<MiniLetter>>("MiniLetters")
private var SemanticsPropertyReceiver.miniLetters by MiniLettersKey

/** The body of [MiniBalloon] on its grid: its half width and half height, and its outline. */
private const val MINI_RX = 8.6f
private const val MINI_RY = 10f
private const val MINI_OUTLINE = 2.2f

/** A letter's size on the grid where it fits the body ([HoldGeometry.nameFont]). */
private const val MINI_LETTER = 12f

/** Each of [flights]' letters fitted to its small balloon, a [place] across ([HoldGeometry.nameFont], as Hold's own balloon's name). */
@Composable
private fun rememberMiniLetters(flights: List<Flight>, place: Dp): List<MiniLetter> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val resources = LocalResources.current
    return remember(flights, place, density, resources) {
        with(density) {
            val unit = place.value / 28f
            fun widthAt(letter: String, size: Float): Float =
                measurer.measure(letter, TextStyle(fontSize = (size * unit).dp.toSp(), fontWeight = FontWeight.Black)).size.width.toDp().value / unit
            flights.map { flight ->
                val letter = noteName(resources, flight.midi)
                val whole = widthAt(letter, MINI_LETTER)
                val size = HoldGeometry.nameFont(MINI_LETTER, whole, MINI_RX, MINI_RY, MINI_OUTLINE)
                MiniLetter(size, if (size == MINI_LETTER) whole else widthAt(letter, size))
            }
        }
    }
}

/** One balloon's place: its small balloon, the yellow dot of the balloon up now, or an empty dashed circle. */
@Composable
private fun BalloonPlace(index: Int, flights: List<Flight>, letters: List<MiniLetter>, roundOver: Boolean, place: Dp) {
    val colors = FluteTheme.colors
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(place)) {
        when {
            index < flights.size -> MiniBalloon(flights[index], letters[index].size, Modifier.size(place))
            index == flights.size && !roundOver -> Box(
                Modifier
                    .size(place)
                    .clip(CircleShape)
                    .background(Sun)
                    .border(OutlineWidth, colors.outline, CircleShape),
            )
            else -> Box(
                Modifier
                    .size(place)
                    .dashedBorder(OutlineWidth / 2, colors.border, CircleShape),
            )
        }
    }
}

/**
 * A flown balloon in a place, on a 28-unit grid (the mockups'), scaled from its foot to its share, with its note's letter
 * in its middle (since 2026-12-01, the user's pick A; spec `2026-12-01-letters-on-balloons-and-beads-design.md`: to a
 * red-green colour-blind child C, D, E and F are like mustard balloons). The letter is ink, 12 units, so it grows and
 * shrinks with the balloon and not with the text size, and fades with a balloon flown at a second try.
 */
@Composable
private fun MiniBalloon(flight: Flight, letterSize: Float, modifier: Modifier) {
    val fill = noteColor(flight.midi)
    val ink = FluteTheme.colors.outline
    val share = HoldGeometry.placeShare(flight.beats)
    val measurer = rememberTextMeasurer()
    val letter = noteName(flight.midi)
    Canvas(modifier.alpha(if (flight.firstTry) 1f else PALE_BALLOON_ALPHA)) {
        val u = size.width / 28f
        scale(share, pivot = Offset(size.width / 2, size.height)) {
            val string = Path().apply {
                moveTo(14 * u, 22 * u)
                relativeQuadraticTo(3 * u, 3 * u, 0f, 6 * u)
            }
            drawPath(string, ink, style = Stroke(1.6f * u, cap = StrokeCap.Round))
            val tie = Path().apply {
                moveTo(14 * u, 20.5f * u)
                lineTo(11 * u, 24.5f * u)
                lineTo(17 * u, 24.5f * u)
                close()
            }
            drawPath(tie, fill)
            drawPath(tie, ink, style = Stroke(1.8f * u, join = StrokeJoin.Round))
            val body = Offset((14 - 8.6f) * u, (11 - 10) * u)
            drawOval(fill, body, Size(17.2f * u, 20 * u))
            drawOval(ink, body, Size(17.2f * u, 20 * u), style = Stroke(2.2f * u))
            // In px through sp, so the text size's scale cancels out: 12 units whatever the phone's text size, or fewer where the
            // letter is wider than the body ([rememberMiniLetters]).
            val text = measurer.measure(letter, TextStyle(fontSize = (letterSize * u).toSp(), fontWeight = FontWeight.Black, color = InkOnFill))
            drawTextCentred(text, Offset(14 * u, 11 * u))
        }
    }
}

/** A balloon flown at a second try, pale (the mockups' 0.4). */
private const val PALE_BALLOON_ALPHA = 0.4f
