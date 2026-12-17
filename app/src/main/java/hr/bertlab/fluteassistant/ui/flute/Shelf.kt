// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.NoteBubble
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.dashedBorder
import hr.bertlab.fluteassistant.ui.common.rememberNoteMarkWidths
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill

/** Slot [slot]'s number as the child reads it, 1 to [Songbook.SIZE]: the slots are 0 to 5 in the code and the files. */
internal fun slotNumber(slot: Int): Int = slot + 1

/** What a screen reader calls slot [slot]: "Book 3" / "Pjesmica 3" (`flute_slot_name`). */
@Composable
internal fun slotName(slot: Int): String = stringResource(R.string.flute_slot_name, slotNumber(slot))

/** The number's text size, as a share of the [SlotNumber]'s size: the drawing the user picked (2026-12-12). */
private const val SLOT_NUMBER_FONT = 1.1f

/**
 * The mark of slot [slot]: its number ([slotNumber], 1 to 6) in the app's font, bold, in [color] (the text's, or [InkOnFill] on
 * a bright fill: at night the chosen colour is as light as the text), at [SLOT_NUMBER_FONT] times [size], the room a sweet of
 * that size took, in dp, so large text grows nothing. Silent: its caller says [slotName].
 *
 * Since 2026-12-12 the slots are numbered, a bare figure with no #, where a sweet stood from 2026-11-04 (`SONGBOOK.md`,
 * "The slots' numbers"; root CLAUDE.md, "Kid-friendly UI constraint", for the numbers a main screen may show).
 */
@Composable
internal fun SlotNumber(slot: Int, size: Dp, modifier: Modifier = Modifier, color: Color = FluteTheme.colors.text) {
    val font = (size * SLOT_NUMBER_FONT).asTextSize()
    Text(
        text = slotNumber(slot).toString(),
        style = MaterialTheme.typography.titleLarge.copy(fontSize = font, lineHeight = font),
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.clearAndSetSemantics { },
    )
}

/**
 * The sizes of a little book, the slot drawer's covers' ([ShelfBook]), drawn by [LittleBook]. The staff's book button (`BookButton`,
 * at about half the size) was the same book until it went with the old screens on its side (stage 5 of the redesign, 2026-12-11).
 */
private class BookLook(
    val spine: Dp,
    /** How far the page edges stand out past the cover's open edge; they reach [pagesHidden] further in, behind it. */
    val pagesShow: Dp,
    val pagesHidden: Dp,
    /** The page edges stand this much in from the cover's top, and [pagesBottom] from its bottom. */
    val pagesTop: Dp,
    val pagesBottom: Dp,
    spineCorner: Dp,
    edgeCorner: Dp,
    pagesCorner: Dp,
    val depth: Dp,
) {
    /** The cover: square at the spine, round at the edge that opens. */
    val shape = RoundedCornerShape(topStart = spineCorner, bottomStart = spineCorner, topEnd = edgeCorner, bottomEnd = edgeCorner)
    val pagesShape = RoundedCornerShape(topEnd = pagesCorner, bottomEnd = pagesCorner)
}

/** A book in the slot drawer, as on the shelf it replaced (`sweets-shelf-v2.html`). */
private val ShelfBook = BookLook(
    spine = 12.dp, pagesShow = 8.dp, pagesHidden = 12.dp, pagesTop = 6.dp, pagesBottom = 3.dp,
    spineCorner = 6.dp, edgeCorner = 18.dp, pagesCorner = 8.dp, depth = 4.dp,
)

private val PagesOutline = 2.dp

/** One page's edge and the line after it, across the page edges. */
private val PageEdge = 3.dp
private val PageLine = 1.dp

/**
 * A little book drawn at [look]'s sizes: the page edges (thin lines on paper, the way a closed
 * book's pages show) standing out past the cover's open edge, and over them the cover, a
 * [ChunkyButton] in [color] with a dark spine down its start edge, [content] in the room between
 * the spine and the cover's outline at its other edge. [coverModifier] goes on the cover, the
 * pressable part.
 */
@Composable
private fun LittleBook(
    look: BookLook,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier,
    selected: Boolean? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = FluteTheme.colors
    Box(modifier) {
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(top = look.pagesTop, bottom = look.pagesBottom)
                .width(look.pagesShow + look.pagesHidden)
                .clip(look.pagesShape)
                .background(colors.raised)
                .drawBehind {
                    val step = PageEdge.toPx()
                    val line = PageLine.toPx()
                    var x = step - line
                    while (x < size.width) {
                        drawRect(colors.border, topLeft = Offset(x, 0f), size = Size(line, size.height))
                        x += step
                    }
                }
                .border(PagesOutline, colors.outline, look.pagesShape),
        )
        ChunkyButton(
            onClick = onClick,
            shape = look.shape,
            color = color,
            depth = look.depth,
            selected = selected,
            fade = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(end = look.pagesShow)
                .then(coverModifier),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(look.spine)
                    .background(colors.outline),
            )
            Box(Modifier.fillMaxSize().padding(start = look.spine, end = OutlineWidth), content = content)
        }
    }
}

/** The mark's share of its cover's height: the mockup's 36 px sweet on a 112 px cover. */
private const val MARK_SHARE = 0.32f

/** The mark on a short cover, where a third would be smaller. */
private val MarkMinSize = 40.dp

/**
 * The share of the label room the mark may take: the tiles are narrow (and the sideways shelf's books were, until
 * 2026-12-10, 300 dp tall), so half the width left the sweet at 46 dp on the 915 dp phone where the mockup draws 58
 * ([width] 92.8 dp times this is 58), and the mark is a child's only cue for "my school tune".
 */
private const val MARK_WIDTH_SHARE = 0.625f

/**
 * The most of the room the mark may take where the cover is too narrow to reach [MarkMinSize] by [MARK_WIDTH_SHARE]: a
 * sweet was about 1.05 times as wide as its size, so 0.85 left it a little air in the room, which already stands 6 dp clear
 * of the spine and the edge; a number ([SlotNumber]) is narrower than the sweet was.
 */
private const val MARK_FITS_SHARE = 0.85f

/**
 * How big a cover's mark is drawn, in dp, on a cover whose room between the spine and the other edge is [width] wide and
 * [height] tall: the size a sweet was drawn at, and the number takes it as it stands ([SlotNumber]: the drawing the user
 * picked on 2026-12-12). About a third of the height ([MARK_SHARE], as the mockup draws it), at least [MarkMinSize], across
 * at most [MARK_WIDTH_SHARE] of the [width] (58 dp at 915 x 411, 47 at 800 x 360, on the sideways shelf's 300 dp books;
 * the slot drawer's tiles are lower, and the third of their height is then the less: about 45 dp on a 412 dp phone),
 * and where the books are narrowest (640 x 360, 44 to 48 dp of room, a label of one bubble; a 360 dp phone upright, 64) not
 * less than [MarkMinSize], or as near it as [MARK_FITS_SHARE] of the room lets it. Every tile's since 2026-12-10, the
 * drawer's tiles being narrow both ways (the final review of stage 2; upright's half of the width, `sweetSize`, gave
 * the 360 dp phone's tiles 32 dp, under the mockup's 40).
 */
internal fun coverMarkSize(width: Dp, height: Dp): Dp {
    val tall = maxOf(height * MARK_SHARE, MarkMinSize)
    val wide = maxOf(width * MARK_WIDTH_SHARE, minOf(MarkMinSize, width * MARK_FITS_SHARE))
    return minOf(tall, wide)
}

/** The least room left between the label and the spine, and between the label and the cover's other edge. */
private val LabelMargin = 6.dp

/** A cover note's bubble, smaller on a phone too narrow for five of these on the label. */
private val CoverNoteSize = 22.dp
private val CoverNoteGap = 2.dp

/** A bubble's name, as a share of the bubble. */
private const val COVER_NOTE_FONT = 0.5f
private val LabelPadding = 3.dp
private val LabelOutline = 2.dp
private val LabelShape = RoundedCornerShape(7.dp)

/** What the label's padding and outline take from its width, both sides. */
private val LabelInset = (LabelPadding + LabelOutline) * 2

/**
 * How many [CoverNoteSize] bubbles, [CoverNoteGap] apart, fit on a label whose room is
 * [labelWidth] wide after its padding and outline: a phone on its side has narrower books than
 * upright's and show that many of the tune's first notes instead of shrinking five. At least one,
 * so a book is never without a label, and at most [Songbook.COVER_NOTES], all a [Book] has to show.
 */
internal fun coverNotesThatFit(labelWidth: Dp): Int =
    ((labelWidth - LabelInset + CoverNoteGap) / (CoverNoteSize + CoverNoteGap))
        .toInt()
        .coerceIn(1, Songbook.COVER_NOTES)

/**
 * One slot's book in the slot drawer ([SlotDrawer], since 2026-12-10; a book of the shelf before), drawn as a little book (`sweets-shelf-v2.html`): a cover with a dark
 * spine down its start edge and the page edges showing past its other edge, its [slot]'s number large in
 * the middle ([SlotNumber] at [coverMarkSize]: about a third of the cover's height; a sweet until 2026-12-12) and under it a label with the tune's first notes ([Book.coverNotes]) in their
 * letters' colours, or for a book with only a piano ([Book.pianoOnly], since 2026-12-10) the piano's picture. An empty book has its number whole, as every book, and a blank label with a dashed, pale
 * outline, the app's sign for an empty place (since 2026-11-10; its sweet was faded before, and faded is
 * what a button that cannot be pressed looks like, where an empty book is the one to tap for a new tune);
 * the [open] one's cover is the chosen colour (`FluteColors.chosen`, yellow until 2026-12-01), its number in [InkOnFill]. The book is one radio button whose description says it all ("Book 2, 3 notes"), so the number and the bubbles stay silent.
 */
@Composable
internal fun BookCover(
    slot: Int,
    book: Book,
    open: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluteTheme.colors
    val name = slotName(slot)
    val description = when {
        open -> stringResource(R.string.flute_book_open, name)
        book.isEmpty -> stringResource(R.string.flute_book_empty, name)
        book.pianoOnly -> stringResource(R.string.flute_book_piano, name)
        else -> pluralStringResource(R.plurals.flute_book_notes, book.noteCount, name, book.noteCount)
    }
    LittleBook(
        look = ShelfBook,
        color = if (open) colors.chosen else colors.raised,
        onClick = onClick,
        selected = open,
        coverModifier = Modifier.semantics { contentDescription = description },
        modifier = modifier,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                // Centred between the spine and the cover's outline at its other edge.
                .padding(horizontal = LabelMargin)
                .clearAndSetSemantics { },
        ) {
            // In dp, not sp: the number grows with its cover, and a large font scale cannot push it out.
            val mark = coverMarkSize(maxWidth, maxHeight)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                modifier = Modifier.fillMaxSize(),
            ) {
                SlotNumber(slot, size = mark, color = if (open) InkOnFill else colors.text)
                CoverLabel(book.coverNotes, empty = book.isEmpty, piano = book.pianoOnly)
            }
        }
    }
}

/** A cover note's mark, for a test: its bubble, its pill or its colour alone ([coverMarks]). */
internal const val COVER_MARK_TAG = "cover_mark"

/** How a cover's note stands on its label: [width] dp across (a bubble's size, or a pill's), [named] or its colour alone. */
internal data class CoverMark(val width: Float, val named: Boolean)

/**
 * The marks a label [room] dp across shows of its first notes, which need [needs] dp each (a [bubble]'s size where the name stands
 * inside the circle, more for a pill: `rememberNoteMarkWidths`): the first that fit, in order, [gap] apart; where not even the first
 * fits, that note's bubble with its colour alone (since 2026-12-17, four more languages, the user's yes: a 22 dp bubble holds no
 * "Sol³", and the 18 dp label of a 640 dp phone on its side no pill).
 */
internal fun coverMarks(needs: List<Float>, bubble: Float, room: Float, gap: Float): List<CoverMark> {
    val marks = mutableListOf<CoverMark>()
    var used = 0f
    for (need in needs) {
        val across = if (marks.isEmpty()) need else used + gap + need
        if (across > room + ROOM_SLACK) break
        marks += CoverMark(need, named = true)
        used = across
    }
    if (marks.isEmpty() && needs.isNotEmpty()) marks += CoverMark(bubble, named = false)
    return marks
}

/** What a sum of dp may be over its room by, from whole pixels. */
private const val ROOM_SLACK = 0.01f

/**
 * The cover's white label: the [notes] as small bubbles in a solid ink outline, and for an [empty] book
 * blank in a dashed, pale one ([dashedBorder], as the staff's hint and every other empty place). For a book with only a
 * [piano] (since 2026-12-10, the user's pick A) the outline is solid and the instrument tabs' own piano picture stands where the
 * bubbles go, a bubble tall, and smaller where the label is narrower than it (one bubble, a phone on its side at 640 dp).
 * The label is as wide as the [coverNotesThatFit] full-size bubbles the cover has room for, and shows that many of the
 * notes, so every tile's label is the same size, an empty one too: three on a 412 dp phone, two at 360, three on its side
 * at 915 and one at 640. Since 2026-12-10 upright too (the final review of stage 2): the shelf's wide books showed five,
 * and five squeezed onto a drawer tile were 9 to 13 dp across, their letters too small to read.
 */
@Composable
private fun CoverLabel(notes: List<WrittenPitch>, empty: Boolean, piano: Boolean = false) {
    val colors = FluteTheme.colors
    BoxWithConstraints {
        val slots = coverNotesThatFit(maxWidth)
        val gaps = CoverNoteGap * (slots - 1)
        val bubble = minOf(CoverNoteSize, (maxWidth - LabelInset - gaps) / slots)
        // In dp, not sp: a name must stay inside its little bubble whatever the font scale.
        val fontSize = with(LocalDensity.current) { (bubble * COVER_NOTE_FONT).toSp() }
        Row(
            horizontalArrangement = Arrangement.spacedBy(CoverNoteGap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .size(bubble * slots + gaps + LabelInset, bubble + LabelInset)
                .clip(LabelShape)
                .background(colors.card)
                // The dashes are drawn twice as wide on the outline and the clip keeps the inner half, the outline's own width.
                .then(if (empty) Modifier.dashedBorder(LabelOutline, colors.border, LabelShape) else Modifier.border(LabelOutline, colors.outline, LabelShape))
                .padding(LabelPadding + LabelOutline),
        ) {
            if (piano) {
                // Fitted into the label's room: a bubble tall at its own shape, or the room's width where that is less.
                Image(painterResource(R.drawable.ic_part_piano), contentDescription = null, modifier = Modifier.fillMaxSize())
            } else {
                // A name too long for its bubble widens it into a pill, so fewer may fit ([coverMarks]).
                val widths = rememberNoteMarkWidths(notes.take(slots), bubble, fontSize)
                val marks = coverMarks(widths.map { it.value }, bubble.value, (bubble * slots + gaps).value, CoverNoteGap.value)
                marks.forEachIndexed { index, mark ->
                    NoteBubble(
                        pitch = notes[index],
                        size = bubble,
                        fontSize = fontSize,
                        modifier = Modifier.testTag(COVER_MARK_TAG),
                        depth = 0.dp,
                        width = mark.width.dp,
                        named = mark.named,
                    )
                }
            }
        }
    }
}
