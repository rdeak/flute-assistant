// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.common.BottomDrawer
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.chunky
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.common.spokenWords
import hr.bertlab.fluteassistant.ui.theme.ActionStop
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/**
 * The drawer a 🗑️ of the first screen opens (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`, "The
 * drawer"; the user's pick G1, a drawer that asks): the Load drawer's shape ([LoadDrawer]), one line that asks ("🗑️ Erase
 * the whole tune?" or "🗑️ Erase the piano?", by [what]), two tiles side by side, 🗑️ Erase in the Stop button's red with
 * white words ([onErase]) and ↩️ Keep, white ([onKeep]), and under them what goes ("🪈 and 🎹", or "🪈 stays"). The phone's
 * Back, a swipe down and a tap outside are [onDismiss], which erases nothing. A screen reader hears the key's own words as it
 * opens (its pane title, never drawn).
 *
 * The lines take what they measure and the tiles what is left, [LoadTileHeight] at the most, as in the Load drawer; sizes are
 * in dp, so large text grows nothing but the words, which shrink to [WordFloor] before a word is cut.
 */
@Composable
internal fun ClearDrawer(what: ClearWhat, onErase: () -> Unit, onKeep: () -> Unit, onDismiss: () -> Unit) {
    val sideways = LocalSideways.current
    val colors = FluteTheme.colors
    val (title, ask, note) = when (what) {
        ClearWhat.ALL -> Triple(R.string.flute_clear_all, R.string.flute_clear_all_ask, R.string.flute_clear_all_note)
        ClearWhat.PIANO -> Triple(R.string.flute_clear_piano, R.string.flute_clear_piano_ask, R.string.flute_clear_piano_note)
    }
    // To a screen reader the lines say words (the final review of stage 2): the ask without its 🗑️, the note its own words,
    // as an older phone has no name for 🪈.
    val askSpoken = spokenWords(stringResource(ask))
    val noteSpoken = stringResource(if (what == ClearWhat.ALL) R.string.flute_clear_all_note_spoken else R.string.flute_clear_piano_note_spoken)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gap = if (sideways) SidewaysGeometry.MARGIN.dp else LoadGap
        // What the drawer may hold under the scrim's room: the two lines take what they measure, the tiles what is left.
        val most = (maxHeight - ScrimRoom - DrawerChrome).coerceAtLeast(0.dp)
        BottomDrawer(title = stringResource(title), onDismiss = onDismiss) {
            Column(Modifier.fillMaxWidth().heightIn(max = most)) {
                val words = LoadLineSize.asTextSize()
                Text(
                    text = stringResource(ask),
                    style = MaterialTheme.typography.bodyLarge,
                    fontSize = words,
                    lineHeight = words * 1.2f,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.mutedText,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    autoSize = shrinkTo(WordFloor, words),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = askSpoken },
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    modifier = Modifier
                        // Weighted and not filling: as tall as its tiles, at most what the lines leave.
                        .weight(1f, fill = false)
                        .padding(top = LoadGap)
                        .fillMaxWidth()
                        .heightIn(max = LoadTileHeight),
                ) {
                    DrawerTile(
                        emoji = ERASE_EMOJI,
                        words = stringResource(R.string.flute_clear_erase),
                        onClick = onErase,
                        modifier = Modifier.weight(1f),
                        color = ActionStop,
                        textColor = Color.White,
                    )
                    DrawerTile(KEEP_EMOJI, stringResource(R.string.flute_clear_keep), onKeep, Modifier.weight(1f))
                }
                Text(
                    text = stringResource(note),
                    style = MaterialTheme.typography.bodyLarge,
                    fontSize = words,
                    lineHeight = words * 1.2f,
                    color = colors.mutedText,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    autoSize = shrinkTo(WordFloor, words),
                    modifier = Modifier.fillMaxWidth().padding(top = LoadGap).semantics { contentDescription = noteSpoken },
                )
            }
        }
    }
}

/** The flute's 🗑️ (since 2026-12-17), under the clef: the whole tune. */
internal const val CLEAR_ALL_TAG = "flute_clear_all"

/** The open piano's 🗑️ (since 2026-12-17), on its band before ▴: the piano. */
internal const val CLEAR_PIANO_TAG = "flute_clear_piano"

/** The keys' drawn sizes (the spec's 40 and 36 dp) in their [PageGeometry.BIN_TOUCH] box, the picture a share of them. */
internal val ClearAllFace = PageGeometry.BIN_FACE.dp
internal val ClearPianoFace = 36.dp
private const val CLEAR_EMOJI_SHARE = 0.55f

/** A key's shadow, the app's round keys' ([ChunkyButton]'s). */
private val ClearKeyDepth = 4.dp

/**
 * A 🗑️ of the first screen (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`, "The two clear keys"):
 * the app's round key ([chunky]: the raised white face, the ink outline and its shadow, 🗑️ sized in dp, no word), the
 * flute's [ClearAllFace] for [ClearWhat.ALL], the piano's [ClearPianoFace] for [ClearWhat.PIANO], in a
 * [PageGeometry.BIN_TOUCH] box that takes the whole tap, as ▴'s does. A tap [onAsk]s: its drawer asks before anything is
 * erased ([ClearDrawer]). To a screen reader a button, "Erase the whole tune" or "Erase the piano". The page places it and
 * sets its touch box in `PartTouch` (`bin`, `pianoBin`), so a hold on it is its tap at the lift, never a part chosen.
 */
@Composable
internal fun ClearKey(what: ClearWhat, onAsk: (ClearWhat) -> Unit, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val face = if (what == ClearWhat.ALL) ClearAllFace else ClearPianoFace
    val label = stringResource(if (what == ClearWhat.ALL) R.string.flute_clear_all else R.string.flute_clear_piano)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ask by rememberUpdatedState(onAsk)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(PageGeometry.BIN_TOUCH.dp)
            .testTag(if (what == ClearWhat.ALL) CLEAR_ALL_TAG else CLEAR_PIANO_TAG)
            .clickable(source, indication = null, role = Role.Button) { ask(what) }
            .semantics { contentDescription = label },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(face).chunky(CircleShape, colors.raised, colors.outline, ClearKeyDepth, pressed),
        ) {
            Emoji(ERASE_EMOJI, size = face * CLEAR_EMOJI_SHARE, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

/** The red tile's picture, the keys' own. */
private const val ERASE_EMOJI = "🗑️" // wastebasket

/** The white tile's picture: back, and nothing changes. */
private const val KEEP_EMOJI = "↩️" // right arrow curving left
