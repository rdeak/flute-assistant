// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.tourTarget

/**
 * The scales game's four pictures, the first thing its tile opens, every time (2026-12-22, spec `2026-12-22-scales-tap-to-play-design.md`,
 * "The four pictures"; they were Pick's from 2026-12-04, with the chosen things' beads and OK): a tile for each kind, straight on the page
 * as the grid's tiles are and in their size and look, a small staff, the same for every child, over its emoji and word. A tap on one is
 * [onOpen], its stickers ([ScaleStickers]). A screen reader hears a button named by its word. [modifier] brings
 * the wait for a double tap (`OpenGame`'s): the grid's tile that opened them stood under the same finger.
 *
 * Upright they stand two by two ([TileRows]). On a phone on its side they stand in one row, each a quarter of it less the gaps
 * ([ScalesSidewaysGeometry.tileWidth]) and as tall as the room: there the emoji stands over the bare word as a picture, so the word has the
 * tile's whole width ("🔻 Septakordi" in one line does not fit a tile at 640 or 595 dp).
 */
@Composable
internal fun ScaleKindTiles(onOpen: (ScaleKind) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.tourTarget(TourTarget.SCALE_CHOICES)) {
        if (LocalSideways.current) {
            val scale = ScalesSidewaysGeometry.tilePictureScale(ScalesSidewaysGeometry.tileWidth(maxWidth.value))
            Row(horizontalArrangement = Arrangement.spacedBy(ScalesSidewaysGeometry.PICTURES_GAP.dp), modifier = Modifier.fillMaxSize()) {
                ScaleKind.entries.forEach { kind ->
                    SidewaysKindTile(kind, scale, onClick = { onOpen(kind) }, modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
        } else {
            val tileWidth = (maxWidth - GridGap) / 2
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(GridGap)) {
                TileRows(ScaleKind.entries) { kind ->
                    val title = stringResource(scaleKindRes(kind))
                    GridTile(
                        word = title,
                        onClick = { onOpen(kind) },
                        pictureTag = pictureTag(kind),
                        modifier = Modifier.width(tileWidth).fillMaxHeight().kindTile(kind, emojiAndWords(title).second),
                        wordModifier = Modifier.semantics { hideFromAccessibility() },
                    ) { picture -> KindPicture(kind, picture) }
                }
            }
        }
    }
}

/** A tile's tag, and its name for a screen reader: its [words] without the emoji. */
private fun Modifier.kindTile(kind: ScaleKind, words: String): Modifier =
    testTag("scale_tile_${kind.name}").semantics { contentDescription = words }

private fun pictureTag(kind: ScaleKind) = "scale_tile_picture_${kind.name}"

/** A kind's tile on its side: its staff drawn whole at [scale] times its size ([PictureAtScale]), its emoji under it and its word last. */
@Composable
private fun SidewaysKindTile(kind: ScaleKind, scale: Float, onClick: () -> Unit, modifier: Modifier) {
    val (emoji, words) = emojiAndWords(stringResource(scaleKindRes(kind)))
    PictureTile(
        word = words,
        onClick = onClick,
        shape = SideKindShape,
        depth = SideKindDepth,
        gap = SideKindGap,
        wordSize = SideKindWord,
        air = PaddingValues(horizontal = ScalesSidewaysGeometry.SIDEWAYS_TILE_AIR.dp),
        modifier = modifier.padding(bottom = SideKindDepth).kindTile(kind, words),
        wordModifier = Modifier.semantics { hideFromAccessibility() },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(SideKindGap)) {
            PictureAtScale(scale) {
                KindPicture(kind, Modifier.size(TilePictureWidth, TilePictureHeight).clearAndSetSemantics { testTag = pictureTag(kind) })
            }
            Emoji(emoji, size = ScalesSidewaysGeometry.TILE_EMOJI.dp)
        }
    }
}

/** The sideways tile's corners, shadow, gaps and word at its most: a little tighter than the grid's, whose tiles are wider. */
private val SideKindShape = RoundedCornerShape(24.dp)
private val SideKindDepth = 5.dp
private val SideKindGap = 6.dp
private val SideKindWord = 20.sp

/** A kind's word with its emoji, its tile's and its stickers' title: 🪜 Scales, 🔺 Arpeggios, 🌈 Chromatic, 🔻 Sevenths. */
@StringRes
internal fun scaleKindRes(kind: ScaleKind): Int = when (kind) {
    ScaleKind.SCALE -> R.string.scale_kind_scales
    ScaleKind.ARPEGGIO -> R.string.scale_kind_arpeggios
    ScaleKind.CHROMATIC -> R.string.scale_kind_chromatic
    ScaleKind.SEVENTH -> R.string.scale_kind_sevenths
}

/**
 * A kind's picture on its tile, a fixed drawing: a scale's steps G A B C D, an arpeggio's skips G B D G, a chromatic scale's half steps
 * G G♯ A A♯ with their sharps, a seventh's chord D F♯ A C, each head in its letter's color on the grid's small staff ([MiniStaff], with no
 * slot).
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
