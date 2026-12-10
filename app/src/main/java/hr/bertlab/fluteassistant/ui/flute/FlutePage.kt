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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.ui.common.AnnouncedLine
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.LineLook
import hr.bertlab.fluteassistant.ui.common.LineText
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.labelRes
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
 */
@Composable
internal fun FlutePage(
    state: FluteUiState,
    scale: Float,
    staffPlace: RowPlace,
    actions: FluteActions,
    modifier: Modifier = Modifier,
) {
    val needed = remember(state.shownScore) { StaffGeometry.roomOver(state.tune) }
    val under = remember(state.shownScore) { MarkGeometry.under(state.tune) }
    val onWrite by rememberUpdatedState(actions.onWriteOpen)
    val writeFlute = { onWrite(Part.FLUTE) }
    val writePiano = { onWrite(Part.PIANO) }
    val flute: @Composable (Modifier) -> Unit = { fluteModifier ->
        Box(fluteModifier.fillMaxWidth()) {
            TuneStaff(
                score = state.shownScore,
                litIndex = null,
                heldIndex = null,
                marks = state.marks,
                heardInstead = state.heardInstead,
                scale = scale,
                place = staffPlace,
                fromStart = true,
                room = needed,
                onStepTap = { writeFlute() },
                // The row starts where the writing staff's does, as it did while the book button stood here (until
                // 2026-12-10): no note moves with the tab. Stage 3's page, which Play shares, settles it.
                writing = true,
                under = under,
                names = false,
                hint = R.string.flute_first_hint,
                onHintTap = writeFlute,
                modifier = Modifier.testTag(FIRST_FLUTE_TAG),
            )
            if (state.hasPiano) PartCorner(Part.FLUTE, Modifier.align(Alignment.TopStart))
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
            .pointerInput(Unit) { detectTapGestures(onTap = { writeFlute() }) }
            .padding(StagePadding),
    ) {
        if (state.hasPiano) {
            val split = PageGeometry.split(maxHeight.value, scale, needed, under)
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(split.flute.dp), contentAlignment = Alignment.Center) {
                    flute(Modifier)
                }
                LineBand()
                // To a screen reader the piano's lines say what their tap does, as the strip does (the review of stage 1).
                val pianoLabel = stringResource(R.string.flute_write_piano)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(split.piano.dp)
                        .semantics {
                            contentDescription = pianoLabel
                            role = Role.Button
                            onClick { writePiano(); true }
                        }
                        .pointerInput(Unit) { detectTapGestures(onTap = { writePiano() }) },
                ) {
                    PianoStaff(
                        score = state.shownScore,
                        lit = null,
                        awake = !state.pianoAsleep,
                        scale = scale,
                        listState = staffPlace.list,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PianoGeometry.CARD.dp),
                    )
                }
            }
        } else {
            flute(Modifier.align(Alignment.TopStart))
            PianoStrip(onClick = writePiano, modifier = Modifier.align(Alignment.BottomCenter))
        }
        state.refused?.let { refusal ->
            RefusalLine(
                refusal,
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(RefusalLineHeight)
                    .background(FluteTheme.colors.card),
            )
        }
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
internal fun RefusalLine(refusal: Refusal, modifier: Modifier = Modifier, maxLines: Int = 2) {
    val text = stringResource(refusal.labelRes())
    AnnouncedLine(text = text, modifier = modifier, sayOnArrival = true) { hidden ->
        LineText(
            AnnotatedString(text),
            LineLook(22.sp, WordFloor.asTextSize(), maxLines, height = null, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.15.em), centred = true),
            hidden,
            color = FluteTheme.colors.mutedText,
        )
    }
}

/**
 * The band between the flute's half and the piano's, [PageGeometry.LINE] tall: the piano's corner picture at its left end
 * and a thin line in the card's border colour from [DIVIDER_AFTER_PICTURE] right of it to the page's edge. In Play
 * (stage 3) "Get ready" stands on it.
 */
@Composable
private fun LineBand() {
    val colors = FluteTheme.colors
    Box(Modifier.fillMaxWidth().height(PageGeometry.LINE.dp)) {
        PartCorner(Part.PIANO, Modifier.align(Alignment.CenterStart))
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = (PageGeometry.CORNER_PICTURE + DIVIDER_AFTER_PICTURE).dp)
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
        Emoji(PLUS, size = StripPlusSize)
    }
}

private const val PLUS = "＋" // fullwidth plus: a piano can be added here

private val StripRadius = 16.dp
private val StripStroke = 3.dp
private val StripPlusSize = 22.dp
