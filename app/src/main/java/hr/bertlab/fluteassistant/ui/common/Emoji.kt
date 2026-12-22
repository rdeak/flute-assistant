// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp

/**
 * An emoji used as an icon. Decorative: the words next to it, or the content description of
 * the control it sits in, carry the meaning.
 *
 * At a [size] in dp, exactly: a picture that large text must not grow out of its room (the callers' own conversions to a
 * whole number of sp went on 2026-11-23: 19.67 dp was drawn at 19). It is the one way to draw an emoji since 2026-12-22,
 * when the same call with a size in sp went: fourteen places still used it (the round's stars, the metronome's animal and
 * knob, the tuner's sparkles and guide, the microphone card, the picker's speaker, the trophy), each a picture in a room
 * of dp that large text grew it out of.
 */
@Composable
fun Emoji(emoji: String, size: Dp, modifier: Modifier = Modifier) {
    val font = size.asTextSize()
    Text(
        text = emoji,
        style = MaterialTheme.typography.titleLarge.copy(fontSize = font, lineHeight = font * 1.2f),
        modifier = modifier.clearAndSetSemantics { },
    )
}

/**
 * Draws this, an emoji the phone draws black, all in [color]: its shape kept, every drawn pixel [color] (the notes
 * tab's 🎼 at night, `FluteColors.blackEmoji`). In a layer of its own, so the tint takes nothing drawn under it, and as
 * large again on every side, as an emoji's picture can stand past its text's box and a layer of the box's size cut it.
 */
fun Modifier.drawnIn(color: Color): Modifier = drawWithCache {
    val paint = Paint().apply { colorFilter = ColorFilter.tint(color) }
    val room = Rect(-size.width, -size.height, size.width * 2, size.height * 2)
    onDrawWithContent {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(room, paint)
            drawContent()
            canvas.restore()
        }
    }
}

/** The star a note earns, in the notes game's round and under a step of the flute's "Your turn". */
const val STAR_EMOJI = "⭐" // star

/** The speaker on whatever plays a note when tapped: the notes game's Hear and Sound, the tuning guide's "tap the note". */
const val SPEAKER_EMOJI = "🔊" // speaker, loud

/** A star for a note that took more than one try: still earned, but faint. */
const val RETRY_STAR_ALPHA = 0.35f

/** Sparkles: a note in tune, a perfect round, a note that moved up, the staff's found note. */
const val SPARKLES_EMOJI = "✨"
