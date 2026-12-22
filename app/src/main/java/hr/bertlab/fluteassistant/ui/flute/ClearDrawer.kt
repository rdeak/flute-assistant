// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.common.ChunkyDepth
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.chunky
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
 * The lines take what they measure and the tiles what is left, as in the Load drawer ([TwoTileDrawer]); sizes are in dp, so
 * large text grows nothing but the words, which shrink before a word is cut ([DrawerLine]).
 */
@Composable
internal fun ClearDrawer(what: ClearWhat, onErase: () -> Unit, onKeep: () -> Unit, onDismiss: () -> Unit) {
    val look = what.look
    // To a screen reader the lines say words (the final review of stage 2): the ask without its 🗑️, the note its own words,
    // as an older phone has no name for 🪈.
    val askSpoken = spokenWords(stringResource(look.ask))
    val noteSpoken = stringResource(look.noteSpoken)
    TwoTileDrawer(
        title = stringResource(look.title),
        onDismiss = onDismiss,
        line = {
            DrawerLine(stringResource(look.ask), Modifier.fillMaxWidth().semantics { contentDescription = askSpoken }, maxLines = 2)
        },
        note = {
            DrawerLine(
                stringResource(look.note),
                Modifier.fillMaxWidth().padding(top = LoadGap).semantics { contentDescription = noteSpoken },
                bold = false,
            )
        },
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
}

/** The flute's 🗑️ (since 2026-12-17), under the clef: the whole tune. */
internal const val CLEAR_ALL_TAG = "flute_clear_all"

/** The open piano's 🗑️ (since 2026-12-17), on its band before ▴: the piano. */
internal const val CLEAR_PIANO_TAG = "flute_clear_piano"

/**
 * The keys' drawn sizes (the flute's the spec's 40 dp; the piano's its band's height, 28 dp, since 2026-12-22, the
 * spec's 36 before) in their [PageGeometry.TOUCH] box, the picture a share of them.
 */
internal val ClearAllFace = PageGeometry.BIN_FACE.dp
internal val ClearPianoFace = PageGeometry.PIANO_BIN_FACE.dp
private const val CLEAR_EMOJI_SHARE = 0.55f

/**
 * What a [ClearWhat] says and looks like: its key's name, which is its drawer's title too ([title]), the drawer's line that asks and
 * the line of what goes ([note], and as a screen reader says it), and its key's drawn size and tag.
 */
private class ClearLook(
    @StringRes val title: Int,
    @StringRes val ask: Int,
    @StringRes val note: Int,
    @StringRes val noteSpoken: Int,
    val face: Dp,
    val tag: String,
)

private val ClearAllLook = ClearLook(
    R.string.flute_clear_all, R.string.flute_clear_all_ask, R.string.flute_clear_all_note, R.string.flute_clear_all_note_spoken,
    ClearAllFace, CLEAR_ALL_TAG,
)
private val ClearPianoLook = ClearLook(
    R.string.flute_clear_piano, R.string.flute_clear_piano_ask, R.string.flute_clear_piano_note, R.string.flute_clear_piano_note_spoken,
    ClearPianoFace, CLEAR_PIANO_TAG,
)

private val ClearWhat.look: ClearLook
    get() = when (this) {
        ClearWhat.ALL -> ClearAllLook
        ClearWhat.PIANO -> ClearPianoLook
    }

/**
 * A 🗑️ of the first screen (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`, "The two clear keys"):
 * the app's round key ([chunky]: the raised white face, the ink outline and its shadow, 🗑️ sized in dp, no word), the
 * flute's [ClearAllFace] for [ClearWhat.ALL], the piano's [ClearPianoFace] for [ClearWhat.PIANO], in a
 * [PageGeometry.TOUCH] box that takes the whole tap, as ▴'s does. A tap [onAsk]s: its drawer asks before anything is
 * erased ([ClearDrawer]). To a screen reader a button, "Erase the whole tune" or "Erase the piano". The page places it and
 * sets its touch box in `PartTouch` (`bin`, `pianoBin`), so a hold on it is its tap at the lift, never a part chosen.
 */
@Composable
internal fun ClearKey(what: ClearWhat, onAsk: (ClearWhat) -> Unit, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val look = what.look
    val face = look.face
    val label = stringResource(look.title)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ask by rememberUpdatedState(onAsk)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(PageGeometry.TOUCH.dp)
            .testTag(look.tag)
            .clickable(source, indication = null, role = Role.Button) { ask(what) }
            .semantics { contentDescription = label },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(face).chunky(CircleShape, colors.raised, colors.outline, ChunkyDepth, pressed),
        ) {
            Emoji(ERASE_EMOJI, size = face * CLEAR_EMOJI_SHARE, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

/** The red tile's picture, the keys' own. */
private const val ERASE_EMOJI = "🗑️" // wastebasket

/** The white tile's picture: back, and nothing changes. */
private const val KEEP_EMOJI = "↩️" // right arrow curving left
