// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.common.BottomDrawer
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.DrawerChrome
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.FluteInWords
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.ScrimRoom
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.common.tourTarget
import hr.bertlab.fluteassistant.ui.common.withDrawnFlute
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** The line's words (the mockup's `.line`: 19 px, semibold) and the slot's number after them ([SlotNumber]'s size: the sweet's, which it replaced), in dp: large text grows neither. */
internal val LoadLineSize = 19.dp
private val LoadLineNumber = 24.dp

/** Between the line and the tiles, and between two tiles upright (the mockup's 12). */
internal val LoadGap = 12.dp

/** A tile's height, upright and on its side where the room holds it (the mockup's 132). */
internal val LoadTileHeight = 132.dp

/** A tile's emoji over its words (the mockup's 44), and the air round what it holds. */
private val LoadTileEmoji = 44.dp
private val LoadTilePadding = 8.dp

/** A tile's corners (the mockup's `.tile2`, 26). */
private val LoadTileShape = RoundedCornerShape(26.dp)

/**
 * The Load drawer (since 2026-12-11, stage 6 of the redesign; spec `2026-12-10-flute-tab-redesign-design.md`, "Load"),
 * opened by the tune's tab's 📂: a [BottomDrawer] over the tab, as the slot drawer is, with one line, "🎵 The new tune goes
 * into" and the open [slot]'s number ([SlotNumber]; its sweet until 2026-12-12), so the child sees where a tune brought in goes, and two tiles side by side:
 * 🌍 the website's tunes ([onWeb]) and 📂 a file on the phone ([onFile]). The phone's Back, a swipe down and a tap outside are
 * [onDismiss], which changes nothing. A screen reader hears "Bring in a tune" as it opens (its pane title, never drawn), the
 * line as one sentence with the slot by its name ("The new tune goes into Book 3"), and each tile as a button named by its
 * words.
 *
 * The tiles are [LoadTileHeight] tall, less where the room under [ScrimRoom] would not hold them (two apps side by side on a
 * phone on its side): they take what the line leaves, the line as tall as the phone draws it, measured and never counted (the
 * final review of 2026-12-11: counted at 1.2 times the sweet's size, where an emoji's line on a phone is about 1.37);
 * [LoadGap] apart upright and [SidewaysGeometry.MARGIN] on its side. Sizes are in dp, so large text grows nothing but the
 * words, which shrink to [WordFloor] before a word is cut.
 */
@Composable
internal fun LoadDrawer(slot: Int, onWeb: () -> Unit, onFile: () -> Unit, onDismiss: () -> Unit) {
    val spoken = stringResource(R.string.flute_load_line_spoken, slotNumber(slot))
    TwoTileDrawer(
        title = stringResource(R.string.flute_load_button),
        onDismiss = onDismiss,
        target = TourTarget.LOAD_TILES,
        line = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { contentDescription = spoken },
            ) {
                DrawerLine(
                    stringResource(R.string.flute_load_line),
                    Modifier
                        .weight(1f, fill = false)
                        .semantics { hideFromAccessibility() },
                )
                SlotNumber(slot, size = LoadLineNumber)
            }
        },
    ) {
        DrawerTile(LOAD_WEB_EMOJI, stringResource(R.string.flute_load_web), onWeb, Modifier.weight(1f))
        DrawerTile(LOAD_EMOJI, stringResource(R.string.flute_load_file), onFile, Modifier.weight(1f))
    }
}

/**
 * A flute drawer of two tiles side by side (the Load drawer and, since 2026-12-17, the clear drawer): its [line] of words
 * over the [tiles], and a [note] under them where it has one. The lines take what they measure and the tiles what is left
 * under the scrim's room ([ScrimRoom]), [LoadTileHeight] at the most; the tiles stand [LoadGap] apart upright and
 * [SidewaysGeometry.MARGIN] on a phone on its side, each given its share of the row by its caller's `weight`.
 * [target] is what the robot's help lights the tiles as, the Load drawer's alone.
 */
@Composable
internal fun TwoTileDrawer(
    title: String,
    onDismiss: () -> Unit,
    line: @Composable () -> Unit,
    note: (@Composable () -> Unit)? = null,
    target: TourTarget? = null,
    tiles: @Composable RowScope.() -> Unit,
) {
    val sideways = LocalSideways.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gap = if (sideways) SidewaysGeometry.MARGIN.dp else LoadGap
        val most = (maxHeight - ScrimRoom - DrawerChrome).coerceAtLeast(0.dp)
        BottomDrawer(title = title, onDismiss = onDismiss) {
            Column(Modifier.fillMaxWidth().heightIn(max = most)) {
                line()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    modifier = Modifier
                        // Weighted and not filling: as tall as its tiles, at most what the lines leave.
                        .weight(1f, fill = false)
                        .padding(top = LoadGap)
                        .fillMaxWidth()
                        .tourTarget(target)
                        .heightIn(max = LoadTileHeight),
                    content = tiles,
                )
                note?.invoke()
            }
        }
    }
}

/**
 * A line of a flute drawer's words: muted, [LoadLineSize] in dp, shrinking to [WordFloor] before a word is cut. [bold] where
 * it says or asks, plain where it notes. A flute in the words is the drawn one ([withDrawnFlute]).
 */
@Composable
internal fun DrawerLine(text: String, modifier: Modifier = Modifier, maxLines: Int = 1, bold: Boolean = true) {
    val words = LoadLineSize.asTextSize()
    Text(
        text = AnnotatedString(text).withDrawnFlute(),
        inlineContent = FluteInWords,
        style = MaterialTheme.typography.bodyLarge,
        fontSize = words,
        lineHeight = words * 1.2f,
        fontWeight = if (bold) FontWeight.SemiBold else null,
        color = FluteTheme.colors.mutedText,
        textAlign = TextAlign.Center,
        maxLines = maxLines,
        autoSize = shrinkTo(WordFloor, words),
        modifier = modifier,
    )
}

/**
 * One tile of a flute drawer, the Load drawer's and since 2026-12-17 the clear drawer's ([ClearDrawer]): [emoji] over its
 * [words], a raised button ([ChunkyButton]: the plain raised fill, the ink outline and its shadow, as the slot drawer's covers
 * and the mockup's `.tile2`; the final review of 2026-12-11, after a build in the card's colors with its pale border and no
 * shadow, which is what a place that cannot be pressed looks like), named by its words. [color] is its fill (the raised
 * white unless told), [textColor] its words' (the theme's text unless told: white on the clear drawer's red Erase).
 */
@Composable
internal fun DrawerTile(
    emoji: String,
    words: String,
    onClick: () -> Unit,
    modifier: Modifier,
    color: Color = FluteTheme.colors.raised,
    textColor: Color = FluteTheme.colors.text,
) {
    val most = MaterialTheme.typography.titleMedium.fontSize.value.dp.asTextSize()
    ChunkyButton(onClick = onClick, shape = LoadTileShape, color = color, modifier = modifier.fillMaxHeight()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            modifier = Modifier.fillMaxSize().padding(LoadTilePadding),
        ) {
            Emoji(emoji, size = LoadTileEmoji)
            Text(
                text = words,
                style = MaterialTheme.typography.titleMedium.copy(lineHeight = most * 1.2f),
                fontSize = most,
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                autoSize = shrinkTo(WordFloor, most),
            )
        }
    }
}

/** The Load drawer's website tile: the globe, as the credits' Tune library button had it. */
private const val LOAD_WEB_EMOJI = "🌍" // earth globe europe-africa
