// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import kotlin.math.roundToInt

/** The folded piano's strip at the foot of the first screen's page, for the tests. */
internal const val PIANO_FOLD_TAG = "flute_piano_fold"

/** The glimpse of the piano's lines in the folded strip, for the tests. */
internal const val PIANO_GLIMPSE_TAG = "flute_piano_glimpse"

/** The ▴ on the open piano's band, which folds it, for the tests. */
internal const val FOLD_CHIP_TAG = "flute_fold_chip"

/** The glimpse of the piano's lines in the folded strip: its height, and how strong it is drawn (the spec's drawing). */
internal const val GLIMPSE_HEIGHT = 36f
internal const val GLIMPSE_ALPHA = 0.7f

/** The ▾ and ▴ chips: drawn, and to the touch. */
private const val CHIP = 28f
private const val CHIP_TOUCH = 48f
private val ChipRing = 2.5.dp
private val ChipSign = 15.dp

/** How far in from the strip's ends the picture's slot and the chip stand. */
private val StripInset = 6.dp
private val ChipInset = 10.dp

/**
 * The piano folded (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`, "The piano folded"; the user: "user
 * is always actually interested on flute notes"): a strip [PageGeometry.PIANO_STRIP] tall at the foot of a page with a piano,
 * where the 🎹 ＋ strip stands on a flute-only tune's, with a solid outline (dashed means "add"). Left to right: the piano's
 * picture, a glimpse of its lines ([PianoGlimpse]) and ▾ ([FoldChip]).
 *
 * At rest it is one button, "Show the piano": a tap [onOpen]s the piano, today's two staves, and never opens writing. In Play
 * its picture is the piano's nap key ([PartCorner], [onNap]) where the picture stood, the one thing in it that takes a tap, and
 * ▾'s room stays blank, so nothing moves when Play starts ([running]; [pianoAsleep] greys the key and fades the glimpse).
 * Composed while [FluteUiState.pianoFolded]: at rest and in Play, never in Listen to me, which has no piano.
 */
@Composable
internal fun PianoFoldStrip(
    running: Boolean,
    pianoAsleep: Boolean,
    page: Score,
    row: StaffRow,
    scale: Float,
    listState: LazyListState,
    onOpen: (reader: Boolean) -> Unit,
    onNap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluteTheme.colors
    val label = stringResource(R.string.flute_piano_show)
    val open by rememberUpdatedState(onOpen)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(PageGeometry.PIANO_STRIP.dp)
            .testTag(PIANO_FOLD_TAG)
            .then(
                if (running) {
                    Modifier
                } else {
                    Modifier
                        .clearAndSetSemantics {
                            contentDescription = label
                            role = Role.Button
                            onClick { open(true); true }
                        }
                        .pointerInput(Unit) { detectTapGestures(onTap = { open(false) }) }
                },
            )
            .drawBehind {
                drawRoundRect(colors.border, cornerRadius = CornerRadius(StripRadius.toPx()), style = Stroke(StripStroke.toPx()))
            },
    ) {
        // The picture's slot, a nap key wide: the key in Play stands round the picture's middle, as on the duet's band.
        Box(Modifier.padding(start = StripInset).size(CORNER_KEY.dp), contentAlignment = Alignment.Center) {
            if (running) {
                PartCorner(Part.PIANO, awake = !pianoAsleep, onNap = onNap)
            } else {
                PartCorner(Part.PIANO)
            }
        }
        PianoGlimpse(
            page = page,
            row = row,
            scale = scale,
            listState = listState,
            awake = !(running && pianoAsleep),
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        // ▾ at rest; its room blank in a run.
        Box(Modifier.padding(end = ChipInset).size(CHIP.dp)) {
            if (!running) FoldChip(open = false)
        }
    }
}

/**
 * A glimpse of the piano's lines in the folded strip: the open piano's own drawing ([PianoStaff], Play's card's height, on
 * the page's own [row] and [listState]), shrunk about its top left to [GLIMPSE_HEIGHT] tall and cut at the strip's end. So
 * it is the piano under the flute's own place: at rest the tune's start, or a chosen part's first step (the plan's call P2;
 * a list of its own, laid out nowhere, would draw no notes). Decoration, at [GLIMPSE_ALPHA]: it must not look asleep (the
 * spec's call 3); only a piano asleep in Play ([awake] false) fades it further. Silent, the strip says what it is; found by
 * [PIANO_GLIMPSE_TAG], never as the piano's lines.
 */
@Composable
internal fun PianoGlimpse(
    page: Score,
    row: StaffRow,
    scale: Float,
    listState: LazyListState,
    awake: Boolean,
    modifier: Modifier = Modifier,
) {
    val shrink = GLIMPSE_HEIGHT / PianoGeometry.CARD
    Box(modifier.height(GLIMPSE_HEIGHT.dp).clipToBounds().clearAndSetSemantics { }) {
        PianoStaff(
            score = page,
            row = row,
            lit = null,
            awake = awake,
            scale = scale,
            listState = listState,
            height = PianoGeometry.CARD,
            tag = PIANO_GLIMPSE_TAG,
            modifier = Modifier.layout { measurable, constraints ->
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                // Laid out at full size, the box's width over the shrink, and drawn shrunk into the box.
                val full = measurable.measure(Constraints.fixed((width / shrink).roundToInt(), (height / shrink).roundToInt()))
                layout(width, height) {
                    full.placeWithLayer(0, 0) {
                        scaleX = shrink
                        scaleY = shrink
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = GLIMPSE_ALPHA
                        clip = true
                    }
                }
            },
        )
    }
}

/**
 * ▾ (the piano folded, [open] false) or ▴ (open): a [CHIP] dp circle in the card's fill with a ring and the sign in the text's
 * colour, the sign sized in dp. A picture: the caller gives the tap.
 */
@Composable
internal fun FoldChip(open: Boolean, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val sign = ChipSign.asTextSize()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(CHIP.dp)
            .background(colors.card, CircleShape)
            .border(ChipRing, colors.text, CircleShape),
    ) {
        Text(
            if (open) "▴" else "▾",
            color = colors.text,
            fontSize = sign,
            lineHeight = sign,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

/**
 * The ▴ on the open piano's band (since 2026-12-17): [FoldChip] at the band's right end, its middle on the divider's line,
 * [CHIP_TOUCH] dp to the touch, "Fold the piano" to a screen reader. A tap [onFold]s the piano. The page composes it after
 * the piano's half, as the piano's corner key, so its touch box's lower edge takes its own taps and not the piano's lines';
 * the page sets its place in `PartTouch.fold`, and the page's watcher of fingers leaves the whole box alone, so a hold on it
 * is its tap at the lift, as on the folded strip, never a part chosen (the final review of stage 1). Not composed while a
 * tune runs.
 */
@Composable
internal fun FoldKey(onFold: (reader: Boolean) -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.flute_piano_fold)
    val fold by rememberUpdatedState(onFold)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(CHIP_TOUCH.dp)
            .testTag(FOLD_CHIP_TAG)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { fold(true); true }
            }
            .pointerInput(Unit) { detectTapGestures(onTap = { fold(false) }) },
    ) {
        FoldChip(open = true)
    }
}

/** How far the ▴'s touch box stands out right of the drawn chip, whose right edge is the band's. */
internal val FoldKeyOut = ((CHIP_TOUCH - CHIP) / 2).dp

/** The ▴'s touch box, for its place on the band. */
internal val FoldKeyTouch = CHIP_TOUCH.dp
