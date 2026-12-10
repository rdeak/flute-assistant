// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.annotation.StringRes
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.NoteBubble
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.dashedBorder
import hr.bertlab.fluteassistant.ui.common.fadedUnless
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/**
 * The picture and name of each of the six books (the slots), in their order, so that
 * `Sweet.entries[book]` names a book. A book keeps its sweet for good: the child finds a tune by
 * its sweet, never by a number, and a screen reader says the [nameRes] ("Cookie").
 */
enum class Sweet(val emoji: String, @StringRes val nameRes: Int) {
    LOLLIPOP("🍭", R.string.book_lollipop),
    COOKIE("🍪", R.string.book_cookie),
    CUPCAKE("🧁", R.string.book_cupcake),
    DONUT("🍩", R.string.book_donut),
    ICE_CREAM("🍦", R.string.book_ice_cream),
    CANDY("🍬", R.string.book_candy),
}

/**
 * The open book in the staff's left corner, under the treble clef and beside the names row, while a tune runs and on a
 * phone on its side (upright at rest the tune's tab, [TuneTab], stands in its place since 2026-12-10): the slot drawer's
 * little book at about half its size ([CornerBook]: spine, page edges, the [sweet] on the
 * cover, no label, since the tune is on the staff beside it), in the chosen colour (`FluteColors.chosen`, yellow until 2026-12-01) as the open book is in the
 * drawer, so the child sees on the staff the very book they picked, and the speed knob's
 * twin one corner down. It is [StaffGeometry.CORNER_BUTTON] wide with its page edges and
 * [StaffGeometry.BOOK_BUTTON_HEIGHT] tall, always shown. A tap on the cover is [onClick] and
 * opens the slot drawer ([SlotDrawer]). While the tune is [running] (Play or Your turn) the book stays, faded as one
 * and not pressable, as the knob does. A screen reader hears the sweet's name ("Tune: Cookie,
 * tap to change"), never a number.
 */
@Composable
fun BookButton(
    sweet: Sweet,
    running: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.flute_slot_button, stringResource(sweet.nameRes))
    LittleBook(
        look = CornerBook,
        color = FluteTheme.colors.chosen,
        onClick = onClick,
        enabled = !running,
        coverModifier = Modifier.semantics { contentDescription = description },
        modifier = modifier.size(StaffGeometry.CORNER_BUTTON.dp, StaffGeometry.BOOK_BUTTON_HEIGHT.dp),
    ) {
        // In dp, not sp, as in the drawer: a large font scale cannot push the sweet off the narrow cover.
        Emoji(sweet.emoji, size = CornerSweetSize, modifier = Modifier.align(Alignment.Center))
    }
}

/** The sweet on the book button: the round button's 26, which fits the room between the spine and the cover's edge. */
internal val CornerSweetSize = 26.dp

/**
 * The sizes of a little book. The slot drawer's covers ([ShelfBook]) and the staff's book button
 * ([CornerBook]) are the same book drawn at two sizes by [LittleBook].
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

/**
 * The book button under the staff's clef, about half a shelf book (`book-button-shape.html`, the
 * user's pick of 2026-11-04), with the speed knob's shadow.
 */
private val CornerBook = BookLook(
    spine = 7.dp, pagesShow = 6.dp, pagesHidden = 8.dp, pagesTop = 4.dp, pagesBottom = 2.dp,
    spineCorner = 4.dp, edgeCorner = 12.dp, pagesCorner = 6.dp, depth = StaffGeometry.CORNER_SHADOW.dp,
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
 * pressable part. A disabled book fades once, page edges and cover together as one layer, so the
 * page edges never show through a faded cover.
 */
@Composable
private fun LittleBook(
    look: BookLook,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = FluteTheme.colors
    Box(modifier.fadedUnless(enabled, look.depth)) {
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
            enabled = enabled,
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

/** The sweet's share of its cover's height: the mockup's 36 px sweet on a 112 px cover. */
private const val SWEET_SHARE = 0.32f

/** The sweet on a short cover, where a third would be smaller. */
private val SweetMinSize = 40.dp

/**
 * The share of the label room the sweet may take: the tiles are narrow (and the sideways shelf's books were, until
 * 2026-12-10, 300 dp tall), so half the width left the sweet at 46 dp on the 915 dp phone where the mockup draws 58
 * ([width] 92.8 dp times this is 58), and the sweet is the only cue a child who cannot read has for a tune.
 */
private const val SWEET_WIDTH_SHARE = 0.625f

/**
 * The most of the room the sweet may take where the cover is too narrow to reach [SweetMinSize]
 * by [SWEET_WIDTH_SHARE]: the emoji is about 1.05 times as wide as its size, so 0.85
 * leaves it a little air in the room, which already stands 6 dp clear of the spine and the edge.
 */
private const val SWEET_FITS_SHARE = 0.85f

/**
 * How big a cover's sweet is drawn, in dp, on a cover whose room between the spine and the other edge is [width] wide and
 * [height] tall: about a third of the height ([SWEET_SHARE], as the mockup draws it), at least [SweetMinSize], across at
 * most [SWEET_WIDTH_SHARE] of the [width] (58 dp at 915 x 411, 47 at 800 x 360, on the sideways shelf's 300 dp books;
 * the slot drawer's tiles are lower, and the third of their height is then the less: about 45 dp on a 412 dp phone),
 * and where the books are narrowest (640 x 360, 44 to 48 dp of room, a label of one bubble; a 360 dp phone upright, 64) not
 * less than [SweetMinSize], or as near it as [SWEET_FITS_SHARE] of the room lets it. Every tile's since 2026-12-10, the
 * drawer's tiles being narrow both ways (the final review of stage 2; upright's half of the width, `sweetSize`, gave
 * the 360 dp phone's tiles 32 dp, under the mockup's 40). That
 * keeps it over the book button's [CornerSweetSize] for every sideways window: it holds for any
 * [width] of 31 dp or more (0.85 of it is 26), and the narrowest sideways window, 600 dp wide,
 * still leaves 41.7.
 */
internal fun coverSweetSize(width: Dp, height: Dp): Dp {
    val tall = maxOf(height * SWEET_SHARE, SweetMinSize)
    val wide = maxOf(width * SWEET_WIDTH_SHARE, minOf(SweetMinSize, width * SWEET_FITS_SHARE))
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
 * spine down its start edge and the page edges showing past its other edge, its [sweet] large in
 * the middle ([coverSweetSize]: about a third of the cover's height) and under it a label with the tune's first notes ([Book.coverNotes]) in their
 * letters' colours, or for a book with only a piano ([Book.pianoOnly], since 2026-12-10) the piano's picture. An empty book has its sweet whole, as every book, and a blank label with a dashed, pale
 * outline, the app's sign for an empty place (since 2026-11-10; its sweet was faded before, and faded is
 * what a button that cannot be pressed looks like, where an empty book is the one to tap for a new tune);
 * the [open] one's cover is the chosen colour (`FluteColors.chosen`, yellow until 2026-12-01). The book is one radio button whose description says it all, so the bubbles stay silent.
 */
@Composable
internal fun BookCover(
    sweet: Sweet,
    book: Book,
    open: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluteTheme.colors
    val name = stringResource(sweet.nameRes)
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
            // In dp, not sp: the sweet grows with its cover, and a large font scale cannot push it out.
            val picture = coverSweetSize(maxWidth, maxHeight)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                modifier = Modifier.fillMaxSize(),
            ) {
                Emoji(sweet.emoji, size = picture)
                CoverLabel(book.coverNotes, empty = book.isEmpty, piano = book.pianoOnly)
            }
        }
    }
}

/**
 * The cover's white label: the [notes] as small bubbles in a solid ink outline, and for an [empty] book
 * blank in a dashed, pale one ([dashedBorder], as the staff's hint and every other empty place). For a book with only a
 * [piano] (since 2026-12-10, the user's pick A) the outline is solid and the toggle's own piano picture stands where the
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
                notes.take(slots).forEach { pitch -> NoteBubble(pitch = pitch, size = bubble, fontSize = fontSize, depth = 0.dp) }
            }
        }
    }
}
