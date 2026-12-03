// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.TabPadding
import hr.bertlab.fluteassistant.ui.common.TabPaddingHeight
import hr.bertlab.fluteassistant.ui.common.TabSide
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.fitOrScroll
import hr.bertlab.fluteassistant.ui.common.labelRes
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.Sun
import kotlinx.coroutines.delay

/**
 * The notes tab's grid of games, which every visit opens on (2026-12-03, spec `2026-12-03-notes-game-grid-design.md`): a
 * tile for each of [games], filling the tab's room between the top bar and the tab bar. A tap on a tile is [onOpen] with
 * its game. Each tile is a `ChunkyButton`-style card with a small picture of its game over its emoji and word
 * ([GameTile]); a screen reader hears the group as "Game" (as the pills' was) and each tile as a button with its word.
 *
 * Upright ([GameGridUpright]) the tiles are two to a row; on a phone on its side ([GameGridSideways]) they stand in one.
 *
 * A tile sees no touch until a double tap's time has passed since the grid came up (`doubleTapTimeoutMillis`, nothing
 * shows it): the ⬅️ that closes a game, and Hold card's Not now, lie where a tile stands once the grid replaces the game, so
 * the second tap of a double tap would open a game the child did not choose. It is a pointer filter on the grid, in the
 * initial pass, that consumes every touch while the wait lasts, so a tile never sees the press (no press look, no click) and
 * a press that began in the wait does not become a click when it is let go after it, as a slow double tap's second tap is. The
 * wait is kept here, above the two layouts, so a turn of the phone neither starts it again nor gives it a second one. A screen
 * reader's own activation of a tile is not a touch and is not held back.
 */
@Composable
internal fun GameGrid(games: List<NotesGame>, onOpen: (NotesGame) -> Unit, modifier: Modifier = Modifier) {
    val waitMillis = LocalViewConfiguration.current.doubleTapTimeoutMillis
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(waitMillis)
        waited = true
    }
    val guarded = modifier.pointerInput(waited) {
        if (waited) return@pointerInput
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
    if (LocalSideways.current) GameGridSideways(games, onOpen, guarded) else GameGridUpright(games, onOpen, guarded)
}

/**
 * Two tiles to a row, [GridGap] apart. An odd last tile stands centred under the others and as wide as they are, so three
 * games are two on top and one under, and four are two by two.
 *
 * Below [TileMinHeight] a row the grid scrolls, so a tile never shrinks under its picture and its word at large text
 * (`fitOrScroll`, as the tabs' columns).
 */
@Composable
private fun GameGridUpright(games: List<NotesGame>, onOpen: (NotesGame) -> Unit, modifier: Modifier) {
    val groupLabel = stringResource(R.string.notes_game)
    val rows = games.chunked(2)
    val minHeight = rows.size * TileMinHeight + (rows.size - 1) * GridGap + TabPaddingHeight
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Every tile as wide as the others: two across the column's width, less the gap between them.
        val tileWidth = (maxWidth - 2 * TabSide - GridGap) / 2
        Column(
            modifier = Modifier
                .fitOrScroll(fits = maxHeight >= minHeight, minHeight = minHeight)
                .padding(TabPadding)
                .semantics { contentDescription = groupLabel },
            verticalArrangement = Arrangement.spacedBy(GridGap),
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(GridGap, Alignment.CenterHorizontally),
                ) {
                    row.forEach { game ->
                        GameTile(game, onClick = { onOpen(game) }, modifier = Modifier.width(tileWidth).fillMaxHeight())
                    }
                }
            }
        }
    }
}

/**
 * A phone on its side (spec `2026-12-03-notes-game-grid-design.md`, "The grid"; the drawing `side_grid`): the tiles in ONE
 * row beside the tab rail, [SideGap] apart and [SidewaysGeometry.MARGIN] from the room's edges, each as tall as the room
 * between the margins and as wide as the room divides among the [games]: a third each for three, a quarter for four, so the
 * scales game's fourth tile needs no new rule. Its picture grows with the tile, [sidePictureScale], and its word is the
 * size [sideWordSize] says; the corners and the air under the picture are a little tighter than upright's ([SideTileShape],
 * [SideTileGap]). The tab never scrolls at 360 dp tall or more, and this does not scroll at all: the tiles are the room.
 */
@Composable
private fun GameGridSideways(games: List<NotesGame>, onOpen: (NotesGame) -> Unit, modifier: Modifier) {
    val groupLabel = stringResource(R.string.notes_game)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val margin = SidewaysGeometry.MARGIN.dp
        val tileWidth = (maxWidth - 2 * margin - SideGap * (games.size - 1)) / games.size
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(margin)
                .semantics { contentDescription = groupLabel },
            horizontalArrangement = Arrangement.spacedBy(SideGap),
        ) {
            games.forEach { game ->
                GameTile(
                    game,
                    onClick = { onOpen(game) },
                    modifier = Modifier.width(tileWidth).fillMaxHeight(),
                    look = TileLook(SideTileShape, SideTileGap, sideWordSize(tileWidth), pictureScale = sidePictureScale(tileWidth)),
                )
            }
        }
    }
}

/** The room between the sideways tiles (the drawing's 12), and the corners and the gap under the picture it draws them with. */
private val SideGap = 12.dp
private val SideTileShape = RoundedCornerShape(28.dp)
private val SideTileGap = 14.dp

/** A sideways picture is as wide as its tile less this (the drawing's 24: the tile's air and outline, each side), at most [SidePictureMost] times its upright size. */
private val SidePictureAir = 24.dp
private const val SidePictureMost = 1.5f

/**
 * How many times its upright size (150 x 100 dp) a picture is drawn in a tile [tileWidth] wide: as wide as the tile less its
 * air, or [SidePictureMost]. Never under [SidePictureLeast]: a tile narrower than its air (a window of many games) would make
 * the scale negative, and a negative [Density] is an error.
 */
private fun sidePictureScale(tileWidth: Dp): Float =
    minOf(SidePictureMost, (tileWidth - SidePictureAir) / TilePictureWidth).coerceAtLeast(SidePictureLeast)

private const val SidePictureLeast = 0.1f

/**
 * The most a sideways tile's word is, by the tile's width (the drawing's): 24 sp where the tile is 150 dp or wider, 20 from
 * 120 dp and 18 under it, where a quarter of a 640 dp phone's room is about 126 dp. The word shrinks from there to
 * its floor in dp ([WordFloor]) before it is cut.
 */
private fun sideWordSize(tileWidth: Dp): TextUnit = when {
    tileWidth >= 150.dp -> 24.sp
    tileWidth >= 120.dp -> 20.sp
    else -> 18.sp
}

/** The room between the tiles, across and down. */
private val GridGap = 16.dp

/**
 * The least a tile is tall: its picture, the gap, and the word at twice the text (a size 26 sp word at 1.25 times its
 * size), with the outline and a little air. Below that many rows the grid scrolls.
 */
private val TileMinHeight = 200.dp

/** A tile's picture is about 150 x 100 dp (narrower on a narrow phone: the tile's width less its air), whatever the text size. */
private val TilePictureHeight = 100.dp
private val TilePictureWidth = 150.dp

/** The air between a tile's outline and its picture and word, each side; the outline is 3 dp and the picture would touch it on a 360 dp phone. */
private val TileAir = 10.dp

/** Between a tile's picture and its word. */
private val TileGap = 18.dp

/** The largest a tile's word is, and the corners and shadow of the card. */
private val TileWordSize = 26.sp
private val TileShape = RoundedCornerShape(32.dp)
private val TileDepth = 6.dp

/**
 * How a tile is drawn where it is not the upright one: its corners, the [gap] between its picture and its word, the largest
 * its [wordSize] is and, for a picture that grows with the tile (sideways), its [pictureScale]; null keeps the upright
 * picture, which fills the tile's width up to [TilePictureWidth].
 */
private class TileLook(val shape: Shape, val gap: Dp, val wordSize: TextUnit, val pictureScale: Float? = null)

private val UprightLook = TileLook(TileShape, TileGap, TileWordSize)

/**
 * One game's tile: a [ChunkyButton]-style card (white by day, the raised colour by night, the ink outline and the shadow)
 * with the game's picture over its emoji and word (`find_note`, `hear_game`, `hold_game`, as the pills said them, and
 * `scales_game`). The
 * word shrinks to [WordFloor] before it is cut, in dp as the pills' did, since a floor in sp doubles at the largest text;
 * the picture keeps its size in dp. The picture is hidden from a screen reader (the tile's word names the game) and tagged
 * `tile_picture_<game>` for a test. A sideways tile's picture is drawn at [TileLook.pictureScale] times its size by
 * raising the density under it (as the tablets' zoom does), so every dp of it, its ❓ and its balloon's letter grow
 * together and its bounds are its true size.
 */
@Composable
private fun GameTile(game: NotesGame, onClick: () -> Unit, modifier: Modifier = Modifier, look: TileLook = UprightLook) {
    val wordStyle = MaterialTheme.typography.titleLarge.copy(fontSize = look.wordSize, lineHeight = 1.25.em)
    val tag = "tile_picture_${game.name.lowercase()}"
    ChunkyButton(
        onClick = onClick,
        shape = look.shape,
        color = FluteTheme.colors.raised,
        depth = TileDepth,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(look.gap, Alignment.CenterVertically),
            modifier = Modifier.padding(horizontal = TileAir),
        ) {
            val scale = look.pictureScale
            if (scale == null) {
                GamePicture(
                    game,
                    Modifier
                        .widthIn(max = TilePictureWidth)
                        .fillMaxWidth()
                        .height(TilePictureHeight)
                        .clearAndSetSemantics { testTag = tag },
                )
            } else {
                val outer = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(outer.density * scale, outer.fontScale)) {
                    GamePicture(game, Modifier.size(TilePictureWidth, TilePictureHeight).clearAndSetSemantics { testTag = tag })
                }
            }
            Text(
                text = stringResource(game.labelRes()),
                style = wordStyle,
                textAlign = TextAlign.Center,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = WordFloor.asTextSize(), maxFontSize = look.wordSize),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * What [game] looks like, in the pieces its own screen draws: Find, a staff with Find's ❓ slot; Hear, a staff with two
 * heads placed in their letters' colours and the slot for the next; Hold, its balloon in G's colour with its letter
 * ([BalloonStill], Hold's own drawing); Scales (2026-12-03), a rising run of four heads, E F G A in their letters'
 * colours, and the slot for the next note.
 */
@Composable
private fun GamePicture(game: NotesGame, modifier: Modifier) {
    when (game) {
        NotesGame.FIND -> MiniStaff(heads = emptyList(), slotAt = 0.5f, modifier = modifier)
        NotesGame.HEAR -> MiniStaff(heads = listOf(0.3f to NOTE_G4, 0.5f to NOTE_B4), slotAt = 0.7f, modifier = modifier)
        NotesGame.HOLD -> BalloonStill(NOTE_G4, modifier)
        NotesGame.SCALES -> MiniStaff(
            heads = listOf(0.2f to NOTE_E4, 0.36f to NOTE_F4, 0.52f to NOTE_G4, 0.68f to NOTE_A4),
            slotAt = 0.84f,
            modifier = modifier,
        )
    }
}

/**
 * The notes the pictures draw: G4 on the staff's second line and B4 on its third, and G's colour on Hold's balloon; the
 * scales game's run E4 (the bottom line), F4, G4 and A4, a step apart.
 */
private const val NOTE_E4 = 64
private const val NOTE_F4 = 65
private const val NOTE_G4 = 67
private const val NOTE_A4 = 69
private const val NOTE_B4 = 71

/** A tile's staff as drawn in the approved mockup: 70 dp tall in the middle of the picture, its lines [MiniGap] apart. */
private val MiniStaffHeight = 70.dp
private val MiniGap = 7.dp

/**
 * A small staff for a tile: five lines in the theme's text colour, a head at each of [heads] (a share of the width and a
 * note, in the note's letter colour with the ink edge the staff's heads have) and, at the [slotAt] share of the width, Find's
 * slot, a pale yellow capsule with a dashed outline and its ❓, the note still to find. Sized in dp so it does not follow the
 * text size.
 */
@Composable
private fun MiniStaff(heads: List<Pair<Float, Int>>, slotAt: Float, modifier: Modifier) {
    val colors = FluteTheme.colors
    val measurer = rememberTextMeasurer()
    val headColours = heads.map { (_, midi) -> noteColor(midi) }
    Canvas(modifier) {
        val top = (size.height - MiniStaffHeight.toPx()) / 2
        val gap = MiniGap.toPx()
        // The bottom line, and a place's half gap each step up: the staff's own positions (the lines are 2, 4, 6, 8 and 10).
        val bottom = top + MiniStaffHeight.toPx() / 2 + 2 * gap
        val lowest = StaffNotes.LINE_POSITIONS.first()
        StaffNotes.LINE_POSITIONS.forEach { position ->
            val y = bottom - (position - lowest) * gap / 2
            drawLine(colors.text, Offset(4.dp.toPx(), y), Offset(size.width - 4.dp.toPx(), y), 1.4.dp.toPx())
        }
        heads.forEachIndexed { index, (share, midi) ->
            val centre = Offset(share * size.width, bottom - (StaffNotes.positionOf(midi) - lowest) * gap / 2)
            val half = Size(5.4.dp.toPx(), 4.dp.toPx())
            rotate(-20f, pivot = centre) {
                drawOval(headColours[index], centre - Offset(half.width, half.height), half * 2f)
                drawOval(colors.outline, centre - Offset(half.width, half.height), half * 2f, style = Stroke(1.2.dp.toPx()))
            }
        }
        val slotHalf = 10.dp.toPx()
        val slotTop = top + 6.dp.toPx()
        val slot = Size(slotHalf * 2, MiniStaffHeight.toPx() - 12.dp.toPx())
        val slotCorner = CornerRadius(slotHalf)
        val slotLeft = Offset(slotAt * size.width - slotHalf, slotTop)
        drawRoundRect(Sun.copy(alpha = SLOT_FILL_ALPHA), slotLeft, slot, slotCorner)
        drawRoundRect(
            colors.text, slotLeft, slot, slotCorner,
            style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
        )
        // The emoji at 15 dp, whatever the text size: the canvas's own conversion keeps a dp a dp.
        val mark = measurer.measure(QUESTION_MARK, TextStyle(fontSize = 15.dp.toSp()))
        drawText(mark, topLeft = Offset(slotLeft.x + slotHalf - mark.size.width / 2f, slotTop + slot.height / 2 - mark.size.height / 2f))
    }
}

private const val QUESTION_MARK = "❓" // red question mark: the slot's symbol, as on the staff
