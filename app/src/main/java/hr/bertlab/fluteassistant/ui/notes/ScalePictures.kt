// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.dashedBorder
import hr.bertlab.fluteassistant.ui.common.fitOrScroll
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/**
 * Pick's first level (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick"; the approved drawing `lighter-pick.html`): four
 * picture tiles, two by two in the card over OK, one for each kind of thing the scales game asks ([ScaleKind]: Scales, Arpeggios,
 * Chromatic, Sevenths). Each shows what is chosen in it as beads ([ScaleTile]), so the whole choice is in sight; a tap on one opens its
 * page ([onOpen]: `ScalesPage`), and OK ([onDone]) closes Pick. Pick opens here every time. The tiles take the room the card gives
 * above OK, never under [ScalesPickerGeometry.TILE_MIN_HEIGHT] (below it the column scrolls, which the tab's minimum, 602 dp tall,
 * does not need: [ScalesPickerGeometry.PICTURES_MIN_HEIGHT]). The tiles and OK take no touch for a double tap's time after the four
 * pictures come up ([seesNoTouchForADoubleTap]), as Pick opens or as a page's OK, which stands where theirs does, brings them back. On a
 * phone on its side the same tiles stand in one row ([ScalePicturesRow]).
 */
@Composable
internal fun ScalePictures(
    choice: ScaleChoice,
    progress: ScaleProgress,
    onOpen: (ScaleKind) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.seesNoTouchForADoubleTap()) {
        val holds = ScalesPickerGeometry.tileBeads(ScalesPickerGeometry.tileWidth(maxWidth))
        val least = ScalesPickerGeometry.PICTURES_MIN_HEIGHT
        Column(
            modifier = Modifier
                .fitOrScroll(fits = maxHeight >= least, minHeight = least)
                .padding(
                    start = ScalesPickerGeometry.SIDE_PAD,
                    end = ScalesPickerGeometry.SIDE_PAD,
                    top = ScalesPickerGeometry.TOP_PAD,
                    bottom = ScalesPickerGeometry.BOTTOM_PAD,
                ),
            verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.SECTION_GAP),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.TILE_GAP)) {
                ScaleKind.entries.chunked(2).forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.TILE_GAP),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        row.forEach { kind ->
                            ScaleTile(kind, choice, progress, holds, onClick = { onOpen(kind) }, modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
            PickerOk(onDone)
        }
    }
}

/**
 * Pick's four pictures on a phone on its side (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick": "one row of four on its
 * side"): the same tiles as upright ([ScaleTile]) in one row across the room, as the grid's tiles stand on their side, each a quarter of it
 * less the gaps and as tall as the room. The tile's width is [ScalesSidewaysGeometry.tileWidth] of the row, which sizes its beads and its
 * picture ([ScalesSidewaysGeometry.tilePictureScale]); on its side a tile's emoji stands over its word as a picture
 * ([ScalesSidewaysGeometry.TILE_EMOJI] dp), so the bare word has the tile's whole width ("🔻 Septakordi" in one line does not fit a tile at
 * 640 or 595 dp), and its air across is [ScalesSidewaysGeometry.SIDEWAYS_TILE_AIR]. The title and OK are the sideways picker's
 * (`ScalesPickerSideways`: the title in the card, OK in the column), and so is the wait for a double tap.
 */
@Composable
internal fun ScalePicturesRow(
    choice: ScaleChoice,
    progress: ScaleProgress,
    onOpen: (ScaleKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val tile = ScalesSidewaysGeometry.tileWidth(maxWidth.value)
        val holds = ScalesPickerGeometry.tileBeads(tile.dp, ScalesSidewaysGeometry.SIDEWAYS_TILE_AIR.dp)
        val scale = ScalesSidewaysGeometry.tilePictureScale(tile)
        Row(horizontalArrangement = Arrangement.spacedBy(ScalesSidewaysGeometry.PICTURES_GAP.dp), modifier = Modifier.fillMaxSize()) {
            ScaleKind.entries.forEach { kind ->
                ScaleTile(kind, choice, progress, holds, onClick = { onOpen(kind) }, modifier = Modifier.weight(1f).fillMaxHeight(), pictureScale = scale)
            }
        }
    }
}

/** The labels on a tile's beads, as the tests read them: its things' labels in its page's order, "…" last when there are more than it holds. */
internal val ScaleTileBeadsKey = SemanticsPropertyKey<List<String>>("ScaleTileBeads")
private var SemanticsPropertyReceiver.scaleTileBeads by ScaleTileBeadsKey

/**
 * One kind's tile, the notes tab's game tile ([PictureTile]: the ink outline, the shadow, the press): its picture ([KindPicture], a
 * small staff, the same for every child), its emoji and word ("🪜 Scales", the word shrinking to [WordFloor] before it is cut, the emoji
 * with it as the grid's tiles have theirs), and under them the beads of what is chosen in it ([BeadRow], each a [PickBead], the bead the Pick
 * button draws): as many as the tile [holds], the plain "…" bead last among them when there are more, one empty dashed bead when nothing is chosen.
 * A screen reader hears a button named by its word and the spoken names of what is chosen in it ("Arpeggios: G major arpeggio, E minor
 * arpeggio", no count; its word alone when nothing is): the word and the beads are hidden from it. On its side, with a [pictureScale] (null
 * upright, as the grid's tiles' `TileLook`), the picture is drawn at that scale, the emoji stands over the bare word and the air across is
 * [ScalesSidewaysGeometry.SIDEWAYS_TILE_AIR] ([ScalePicturesRow]).
 */
@Composable
private fun ScaleTile(
    kind: ScaleKind,
    choice: ScaleChoice,
    progress: ScaleProgress,
    holds: Int,
    onClick: () -> Unit,
    modifier: Modifier,
    pictureScale: Float? = null,
) {
    val resources = LocalResources.current
    val title = stringResource(scaleKindRes(kind))
    val (emoji, words) = emojiAndWords(title)
    val chosen = choice.of(kind)
    val spoken = scaleTileSpokenName(resources, words, chosen)
    val more = chosen.size > holds
    val shown = if (more) chosen.take(holds - 1) else chosen
    val beads = shown.map { item -> scaleItemBead(resources, item, progress) }
    val labels = beads.map { it.label } + if (more) listOf(MORE_BEAD) else emptyList()
    PictureTile(
        word = if (pictureScale == null) title else words,
        onClick = onClick,
        shape = TileShape,
        depth = ScalesPickerGeometry.TILE_DEPTH,
        gap = ScalesPickerGeometry.TILE_INNER_GAP,
        wordSize = TileWord,
        modifier = modifier
            .padding(bottom = ScalesPickerGeometry.TILE_DEPTH)
            .testTag("scale_tile_${kind.name}")
            .semantics {
                contentDescription = spoken
                scaleTileBeads = labels
            },
        air = PaddingValues(
            horizontal = if (pictureScale == null) ScalesPickerGeometry.TILE_AIR else ScalesSidewaysGeometry.SIDEWAYS_TILE_AIR.dp,
            vertical = ScalesPickerGeometry.TILE_AIR_DOWN,
        ),
        wordModifier = Modifier
            .heightIn(max = ScalesPickerGeometry.TILE_WORD_LINE)
            .semantics { hideFromAccessibility() },
        under = {
            if (chosen.isEmpty()) {
                EmptyBead()
            } else {
                BeadRow(beads, more, size = ScalesPickerGeometry.TILE_BEAD, gap = ScalesPickerGeometry.TILE_BEAD_GAP)
            }
        },
    ) {
        if (pictureScale == null) {
            KindPicture(
                kind,
                Modifier
                    .widthIn(max = ScalesPickerGeometry.TILE_PICTURE.width)
                    .fillMaxWidth()
                    .height(ScalesPickerGeometry.TILE_PICTURE.height)
                    .clearAndSetSemantics { testTag = "scale_tile_picture_${kind.name}" },
            )
        } else {
            SidewaysTilePicture(kind, emoji, pictureScale)
        }
    }
}

/**
 * A tile's picture on its side: its staff drawn whole at [scale] times its upright size ([PictureAtScale], as the grid's sideways pictures
 * are: every dp of it, its heads and its sharps grow or shrink together), and its [emoji] under it as a picture in dp,
 * [ScalesPickerGeometry.TILE_INNER_GAP] apart. The staff is tagged `scale_tile_picture_<KIND>`, as upright's; its box is in its own dp, so a
 * test reads it from its pixels. Both are hidden from a screen reader, which hears the tile's name.
 */
@Composable
private fun SidewaysTilePicture(kind: ScaleKind, emoji: String, scale: Float) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ScalesPickerGeometry.TILE_INNER_GAP),
    ) {
        PictureAtScale(scale) {
            KindPicture(kind, Modifier.size(ScalesPickerGeometry.TILE_PICTURE).clearAndSetSemantics { testTag = "scale_tile_picture_${kind.name}" })
        }
        Emoji(emoji, size = ScalesSidewaysGeometry.TILE_EMOJI.dp)
    }
}

/** A tile's word at its most (the drawing's 20), its corners (the drawing's 24, a little tighter than the grid's larger tiles' 32). */
private val TileWord = 20.sp
private val TileShape = RoundedCornerShape(24.dp)

/** What a tile says when nothing of its kind is chosen: one bead's room, its outline dashed in the border's colour, as a sticker that is off. */
@Composable
private fun EmptyBead() {
    Box(
        Modifier
            .size(ScalesPickerGeometry.TILE_BEAD)
            .dashedBorder(1.dp, FluteTheme.colors.border, CircleShape)
            .testTag("scale_tile_empty_bead"),
    )
}

/**
 * A tile as a screen reader hears it: its [word] and, after it, the spoken names of [chosen] ([scaleSpokenName]: an arpeggio says so),
 * joined as a name's parts are ([R.string.scale_name_parts]); its word alone when nothing is chosen. No count: the tab says no number.
 */
internal fun scaleTileSpokenName(resources: Resources, word: String, chosen: List<ScaleItem>): String {
    if (chosen.isEmpty()) return word
    val names = chosen.map { scaleSpokenName(resources, it) }.reduce { joined, next -> resources.getString(R.string.scale_name_parts, joined, next) }
    return resources.getString(R.string.scale_tile_spoken, word, names)
}

/** A kind's tile word with its emoji, which is its page's title too: 🪜 Scales, 🔺 Arpeggios, 🌈 Chromatic, 🔻 Sevenths. */
@StringRes
internal fun scaleKindRes(kind: ScaleKind): Int = when (kind) {
    ScaleKind.SCALE -> R.string.scale_kind_scales
    ScaleKind.ARPEGGIO -> R.string.scale_kind_arpeggios
    ScaleKind.CHROMATIC -> R.string.scale_kind_chromatic
    ScaleKind.SEVENTH -> R.string.scale_kind_sevenths
}

/**
 * A kind's picture on its tile, a fixed drawing and not her choice (the spec's "a staff with a few heads"): a scale's steps G A B C D, an
 * arpeggio's skips G B D G, a chromatic scale's half steps G G♯ A A♯ with their sharps, a seventh's chord D F♯ A C, each head in its
 * letter's colour on the grid's small staff ([MiniStaff], with no slot).
 */
@Composable
private fun KindPicture(kind: ScaleKind, modifier: Modifier) {
    MiniStaff(heads = KIND_HEADS.getValue(kind), slotAt = null, modifier = modifier)
}

/** Where the heads stand across a picture, as the drawing spaces them: five from a sixth of the width to five sixths, or four. */
private val FIVE_HEADS = listOf(0.167f, 0.339f, 0.51f, 0.682f, 0.854f)
private val FOUR_HEADS = listOf(0.167f, 0.396f, 0.625f, 0.854f)

private fun heads(vararg pitches: Pitch): List<MiniHead> =
    pitches.toList().zip(if (pitches.size == 5) FIVE_HEADS else FOUR_HEADS) { pitch, at -> MiniHead(at, pitch) }

private val KIND_HEADS: Map<ScaleKind, List<MiniHead>> = mapOf(
    ScaleKind.SCALE to heads(Pitch(Letter.G, 0, 4), Pitch(Letter.A, 0, 4), Pitch(Letter.B, 0, 4), Pitch(Letter.C, 0, 5), Pitch(Letter.D, 0, 5)),
    ScaleKind.ARPEGGIO to heads(Pitch(Letter.G, 0, 4), Pitch(Letter.B, 0, 4), Pitch(Letter.D, 0, 5), Pitch(Letter.G, 0, 5)),
    ScaleKind.CHROMATIC to heads(Pitch(Letter.G, 0, 4), Pitch(Letter.G, 1, 4), Pitch(Letter.A, 0, 4), Pitch(Letter.A, 1, 4)),
    ScaleKind.SEVENTH to heads(Pitch(Letter.D, 0, 4), Pitch(Letter.F, 1, 4), Pitch(Letter.A, 0, 4), Pitch(Letter.C, 0, 5)),
)
