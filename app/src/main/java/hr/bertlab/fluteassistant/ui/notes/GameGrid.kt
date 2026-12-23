// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.graphics.Paint.Align as GlyphAlign
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.TabPadding
import hr.bertlab.fluteassistant.ui.common.TabPaddingHeight
import hr.bertlab.fluteassistant.ui.common.TabSide
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.drawMusicSymbol
import hr.bertlab.fluteassistant.ui.common.drawStaffLines
import hr.bertlab.fluteassistant.ui.common.drawTextCentered
import hr.bertlab.fluteassistant.ui.common.fitOrScroll
import hr.bertlab.fluteassistant.ui.common.labelRes
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.rememberMusicPaint
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.common.staffY
import hr.bertlab.fluteassistant.ui.common.tourTarget
import hr.bertlab.fluteassistant.ui.common.zoomedBy
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.Sun

/**
 * The notes tab's grid of games, which every visit opens on (2026-12-03, spec `2026-12-03-notes-game-grid-design.md`): a
 * tile for each of [games], filling the tab's room between the top bar and the tab bar. A tap on a tile is [onOpen] with
 * its game. Each tile is a `ChunkyButton`-style card with a small picture of its game over its emoji and word
 * ([GameTile]); a screen reader hears the group as "Game" (as the pills' was) and each tile as a button with its word.
 *
 * Upright ([GameGridUpright]) the tiles are two to a row; on a phone on its side ([GameGridSideways]) they stand in one.
 *
 * A tile sees no touch until a double tap's time has passed since the grid came up ([seesNoTouchForADoubleTap], nothing
 * shows it): the ⬅️ that closes a game, and Hold card's Not now, lie where a tile stands once the grid replaces the game, so
 * the second tap of a double tap would open a game the child did not choose. The wait is kept here, above the two layouts, so
 * a turn of the phone neither starts it again nor gives it a second one. A screen reader's own activation of a tile is not a
 * touch and is not held back.
 */
@Composable
internal fun GameGrid(games: List<NotesGame>, onOpen: (NotesGame) -> Unit, modifier: Modifier = Modifier) {
    val guarded = modifier.seesNoTouchForADoubleTap()
    if (LocalSideways.current) GameGridSideways(games, onOpen, guarded) else GameGridUpright(games, onOpen, guarded)
}

/**
 * Two tiles to a row, [GridGap] apart. An odd last tile stands centered under the others and as wide as they are, so three
 * games are two on top and one under, and four are two by two.
 *
 * Below [TileMinHeight] a row the grid scrolls, so a tile never shrinks under its picture and its word at large text
 * (`fitOrScroll`, as the tabs' columns).
 */
@Composable
private fun GameGridUpright(games: List<NotesGame>, onOpen: (NotesGame) -> Unit, modifier: Modifier) {
    val groupLabel = stringResource(R.string.notes_game)
    val rows = (games.size + 1) / 2
    val minHeight = rows * TileMinHeight + (rows - 1) * GridGap + TabPaddingHeight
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
            TileRows(games) { game -> GameTile(game, onClick = { onOpen(game) }, modifier = Modifier.width(tileWidth).fillMaxHeight()) }
        }
    }
}

/** [items]' tiles two to a row, [GridGap] apart, the rows sharing the column's height: the grid's and the scales game's four pictures'. */
@Composable
internal fun <T> ColumnScope.TileRows(items: List<T>, tile: @Composable (T) -> Unit) {
    items.chunked(2).forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(GridGap, Alignment.CenterHorizontally),
        ) {
            row.forEach { tile(it) }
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

/** The most and the least a tile's picture is drawn on its side, times its upright size ([sidePictureScale]). */
internal const val SidePictureMost = 1.5f
internal const val SidePictureLeast = 0.1f

/**
 * How many times its upright size a picture [pictureWidth] wide is drawn in [room]: as wide as the room, or [SidePictureMost]. Never
 * under [SidePictureLeast]: a tile narrower than its air (a window of many games) would make the scale negative, and a negative
 * [Density] is an error. The grid's sideways tiles and the four pictures' (`ScalesSidewaysGeometry.tilePictureScale`); both in dp.
 */
internal fun sidePictureScale(room: Float, pictureWidth: Float): Float =
    minOf(SidePictureMost, room / pictureWidth).coerceAtLeast(SidePictureLeast)

/** [sidePictureScale] of the grid's picture (150 x 100 dp upright) in a tile [tileWidth] wide: the tile less its air ([SidePictureAir]). */
private fun sidePictureScale(tileWidth: Dp): Float = sidePictureScale((tileWidth - SidePictureAir).value, TilePictureWidth.value)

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
internal val GridGap = 16.dp

/**
 * The least a tile is tall: its picture, the gap, and the word at twice the text (a size 26 sp word at 1.25 times its
 * size), with the outline and a little air. Below that many rows the grid scrolls.
 */
private val TileMinHeight = 200.dp

/** A tile's picture is about 150 x 100 dp (narrower on a narrow phone: the tile's width less its air), whatever the text size. */
internal val TilePictureHeight = 100.dp
internal val TilePictureWidth = 150.dp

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
internal class TileLook(val shape: Shape, val gap: Dp, val wordSize: TextUnit, val pictureScale: Float? = null)

internal val UprightLook = TileLook(TileShape, TileGap, TileWordSize)

/**
 * One game's tile ([PictureTile]): the game's picture over its emoji and word (`find_note`, `hear_game`, `hold_game`, as the pills
 * said them, and `scales_game`). The picture is hidden from a screen reader (the tile's word names the game) and tagged
 * `tile_picture_<game>` for a test. A sideways tile's picture is drawn at [TileLook.pictureScale] times its size ([PictureAtScale]),
 * so every dp of it, its ❓ and its balloon's letter grow together and its bounds are its true size.
 */
@Composable
private fun GameTile(game: NotesGame, onClick: () -> Unit, modifier: Modifier = Modifier, look: TileLook = UprightLook) {
    val marked = modifier.tourTarget(if (game.listens) TourTarget.GAMES_FLUTE else TourTarget.GAMES_FINGER)
    GridTile(stringResource(game.labelRes()), onClick, "tile_picture_${game.name.lowercase()}", marked, look) { GamePicture(game, it) }
}

/**
 * A tile of the grid's size and look ([PictureTile]) over any [picture], which is handed the modifier that sizes it, hides it from a screen
 * reader and tags it [pictureTag]: a game's ([GameTile]) and, since 2026-12-22, a kind's of the scales game (`ScaleKinds.kt`).
 */
@Composable
internal fun GridTile(
    word: String,
    onClick: () -> Unit,
    pictureTag: String,
    modifier: Modifier = Modifier,
    look: TileLook = UprightLook,
    wordModifier: Modifier = Modifier,
    picture: @Composable (Modifier) -> Unit,
) {
    PictureTile(
        word = word,
        onClick = onClick,
        shape = look.shape,
        depth = TileDepth,
        gap = look.gap,
        wordSize = look.wordSize,
        modifier = modifier,
        wordModifier = wordModifier,
    ) {
        val scale = look.pictureScale
        if (scale == null) {
            picture(
                Modifier
                    .widthIn(max = TilePictureWidth)
                    .fillMaxWidth()
                    .height(TilePictureHeight)
                    .clearAndSetSemantics { testTag = pictureTag },
            )
        } else {
            PictureAtScale(scale) {
                picture(Modifier.size(TilePictureWidth, TilePictureHeight).clearAndSetSemantics { testTag = pictureTag })
            }
        }
    }
}

/**
 * A tile's [picture] drawn at [scale] times its size, on its side: under a density [scale] times the one around it ([zoomedBy], as the
 * tablets' tab is zoomed), so every dp of it grows or shrinks together and its bounds are its true size. The grid's pictures and, since
 * 2026-12-04, the staves of the scales game's four pictures (`ScaleKinds.kt`).
 */
@Composable
internal fun PictureAtScale(scale: Float, picture: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides LocalDensity.current.zoomedBy(scale), content = picture)
}

/**
 * A picture tile of the notes tab, the grid's games' and the scales game's four pictures' (`ScaleKinds.kt`): a
 * [ChunkyButton]-style card in [shape] (white by day, the raised color by night, the ink outline, [depth] of shadow, the press) with
 * its [picture] over its [word], [gap] apart and [air] from the outline. The word is one line, at
 * [wordSize] at most, and shrinks to [WordFloor] before it is cut, in dp as the pills' did, since a floor in sp doubles at the largest
 * text; the picture keeps its size in dp. [wordModifier] goes on the word after its width (the four pictures hide it from a
 * screen reader, which hears it without its emoji).
 */
@Composable
internal fun PictureTile(
    word: String,
    onClick: () -> Unit,
    shape: Shape,
    depth: Dp,
    gap: Dp,
    wordSize: TextUnit,
    modifier: Modifier = Modifier,
    air: PaddingValues = PaddingValues(horizontal = TileAir),
    wordModifier: Modifier = Modifier,
    picture: @Composable () -> Unit,
) {
    val wordStyle = MaterialTheme.typography.titleLarge.copy(fontSize = wordSize, lineHeight = 1.25.em)
    ChunkyButton(
        onClick = onClick,
        shape = shape,
        color = FluteTheme.colors.raised,
        depth = depth,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
            modifier = Modifier.padding(air),
        ) {
            picture()
            Text(
                text = word,
                style = wordStyle,
                textAlign = TextAlign.Center,
                maxLines = 1,
                autoSize = shrinkTo(WordFloor, wordSize),
                modifier = Modifier.fillMaxWidth().then(wordModifier),
            )
        }
    }
}

/**
 * What [game] looks like, in the pieces its own screen draws: Find, a staff with Find's ❓ slot; Hear, a staff with two
 * heads placed in their letters' colors and the slot for the next; Hold, its balloon in G's color with its letter
 * ([BalloonStill], Hold's own drawing); Scales (2026-12-03), a rising run of four heads, E F G A in their letters'
 * colors, and the slot for the next note.
 */
@Composable
private fun GamePicture(game: NotesGame, modifier: Modifier) {
    when (game) {
        NotesGame.FIND -> MiniStaff(heads = emptyList(), slotAt = 0.5f, modifier = modifier)
        NotesGame.HEAR -> MiniStaff(heads = listOf(MiniHead(0.3f, PITCH_G4), MiniHead(0.5f, PITCH_B4)), slotAt = 0.7f, modifier = modifier)
        NotesGame.HOLD -> BalloonStill(NOTE_G4, modifier)
        NotesGame.SCALES -> MiniStaff(
            heads = listOf(MiniHead(0.2f, PITCH_E4), MiniHead(0.36f, PITCH_F4), MiniHead(0.52f, PITCH_G4), MiniHead(0.68f, PITCH_A4)),
            slotAt = 0.84f,
            modifier = modifier,
        )
    }
}

/**
 * The notes the pictures draw: G4 on the staff's second line and B4 on its third, and G's color on Hold's balloon; the
 * scales game's run E4 (the bottom line), F4, G4 and A4, a step apart.
 */
private const val NOTE_G4 = 67
private val PITCH_E4 = Pitch(Letter.E, 0, 4)
private val PITCH_F4 = Pitch(Letter.F, 0, 4)
private val PITCH_G4 = Pitch(Letter.G, 0, 4)
private val PITCH_A4 = Pitch(Letter.A, 0, 4)
private val PITCH_B4 = Pitch(Letter.B, 0, 4)

/** A tile's staff as drawn in the approved mockup: 70 dp tall in the middle of the picture, its lines [MiniGap] apart. */
private val MiniStaffHeight = 70.dp
private val MiniGap = 7.dp

/** Half a [MiniStaff] head's width and height, and the room between a head and the sharp before it. */
private val MiniHeadHalf = DpSize(5.4.dp, 4.dp)
private val MiniSignGap = 1.dp

/**
 * A head of a [MiniStaff]: where it stands across, [at] a share of the picture's width, and its written [pitch], which places it on the
 * staff and colors it (its letter's color, so G♯ is G's); a sharp pitch has its ♯ before it (the scales game's chromatic picture).
 */
internal data class MiniHead(val at: Float, val pitch: Pitch)

/**
 * A small staff for a tile: five lines in the theme's text color, a head at each of [heads] (in its letter's color with the ink edge
 * the staff's heads have, a sharp's ♯ in the music font before it, as the scales staff draws a sign) and, at the [slotAt] share of the
 * width, Find's slot, a pale yellow capsule with a dashed outline and its ❓, the note still to find; no slot with [slotAt] null (the
 * scales game's four pictures, `ScaleKinds.kt`). Sized in dp so it does not follow the text size.
 */
@Composable
internal fun MiniStaff(heads: List<MiniHead>, slotAt: Float?, modifier: Modifier) {
    val colors = FluteTheme.colors
    val measurer = rememberTextMeasurer()
    val symbols = rememberMusicPaint()
    val headColors = heads.map { noteColor(it.pitch) }
    Canvas(modifier) {
        val top = (size.height - MiniStaffHeight.toPx()) / 2
        val gap = MiniGap.toPx()
        // The bottom line, and a place's half gap each step up: the staff's own positions (the lines are 2, 4, 6, 8 and 10).
        val bottom = top + MiniStaffHeight.toPx() / 2 + 2 * gap
        drawStaffLines(colors.text, 4.dp.toPx(), size.width - 4.dp.toPx(), 1.4.dp.toPx()) { staffY(it, bottom, gap) }
        heads.forEachIndexed { index, head ->
            val center = Offset(head.at * size.width, staffY(head.pitch.place, bottom, gap))
            val half = Size(MiniHeadHalf.width.toPx(), MiniHeadHalf.height.toPx())
            if (head.pitch.alter > 0) {
                val x = center.x - half.width - MiniSignGap.toPx() - ScaleStaffGeometry.signHalfWidth(Accidental.SHARP, gap)
                drawMusicSymbol(symbols, MusicSymbols.SHARP, x, center.y, MusicSymbols.em(gap), colors.text, GlyphAlign.CENTER)
            }
            rotate(-20f, pivot = center) {
                drawOval(headColors[index], center - Offset(half.width, half.height), half * 2f)
                drawOval(colors.outline, center - Offset(half.width, half.height), half * 2f, style = Stroke(1.2.dp.toPx()))
            }
        }
        if (slotAt == null) return@Canvas
        val slotHalf = 10.dp.toPx()
        val slotTop = top + 6.dp.toPx()
        val slot = Size(slotHalf * 2, MiniStaffHeight.toPx() - 12.dp.toPx())
        val slotLeft = Offset(slotAt * size.width - slotHalf, slotTop)
        drawSlot(
            slotLeft, slot, Sun.copy(alpha = SLOT_FILL_ALPHA), colors.text,
            Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
        )
        // The emoji at 15 dp, whatever the text size: the canvas's own conversion keeps a dp a dp.
        val mark = measurer.measure(QUESTION_EMOJI, TextStyle(fontSize = 15.dp.toSp()))
        drawTextCentered(mark, Offset(slotLeft.x + slotHalf, slotTop + slot.height / 2))
    }
}
