// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit

/**
 * How a tab's one line of words is set ([TabLine], [LineText]): the largest its words are and their floor in dp ([asTextSize]), how many lines it
 * may take, how tall its box is (null where the caller's own modifier gives the line its room, as the refused file's does) and its
 * style. [centred]: its words sit in the middle of that box; more than one line does, as one line would at the top of it.
 */
class LineLook(
    val maxFont: TextUnit,
    val floor: Dp,
    val maxLines: Int,
    val height: Dp?,
    val style: TextStyle,
    val centred: Boolean = maxLines > 1,
)

/**
 * A tab's one line of words (`ui/CLAUDE.md`, "The one line speaks"), written once for every tab since 2026-12-03 (the notes
 * tab's games had it as `GameLine` and the tuner's `StatusLine` was a copy of it): [shown] is drawn ([LineText]) and
 * [spoken], the same words as one plain string, is what a screen reader hears, each new line by itself and without its emoji
 * ([AnnouncedLine]), as it comes when [sayOnArrival], and the same words again each time [sayAgainFor] changes. The line
 * bounces in while it [bounces] ("That's it!", "Perfect!") and is in the error colour for an [error] (the microphone
 * failed), else in [color]. It keeps its height always, so nothing jumps, shrinks to its floor before it cuts a word, and
 * where it may take more than one line it breaks between words and sits in the middle of its box ([look]).
 *
 * A line that is a button gives the finger's way in as [tap], a pointer input on the visible words, and the screen
 * reader's as [onClick] with its [onClickLabel] (the tuner's line opens its guide; the two may differ, as what a screen
 * reader hears may be held back).
 */
@Composable
fun TabLine(
    shown: AnnotatedString,
    spoken: String,
    bounces: Boolean,
    look: LineLook,
    modifier: Modifier = Modifier,
    error: Boolean = false,
    color: Color = Color.Unspecified,
    sayOnArrival: Boolean = false,
    sayAgainFor: Any? = null,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    tap: Modifier = Modifier,
) {
    val scale = rememberBounce(on = bounces)
    AnnouncedLine(
        text = spoken,
        modifier = modifier,
        onClick = onClick,
        onClickLabel = onClickLabel,
        sayOnArrival = sayOnArrival,
        sayAgainFor = sayAgainFor,
    ) { hidden ->
        LineText(shown, look, hidden, color = if (error) MaterialTheme.colorScheme.error else color, tap = tap, scale = scale)
    }
}

/**
 * The words of a tab's one line as they are drawn, for a caller that keeps its own [AnnouncedLine] round them (the flute's
 * advice line, which is one line through a turn of the phone; the refused file's): centred across the line's width, in the box
 * [look] gives them, shrinking to their floor before a word is cut. [hidden] is [AnnouncedLine]'s, the last modifier on the
 * text; [tap] is the line's own pointer input, inside its box; [scale] draws it larger for a moment ([rememberBounce]).
 */
@Composable
fun LineText(
    shown: AnnotatedString,
    look: LineLook,
    hidden: Modifier,
    color: Color = Color.Unspecified,
    tap: Modifier = Modifier,
    scale: (() -> Float)? = null,
) {
    Text(
        text = shown,
        color = color,
        style = look.style,
        textAlign = TextAlign.Center,
        maxLines = look.maxLines,
        // Its own steps, not [shrinkTo]'s: that one tries the largest size first, and these lines' words are drawn where the
        // plain steps land them.
        autoSize = TextAutoSize.StepBased(minFontSize = look.floor.asTextSize(), maxFontSize = look.maxFont),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (look.height != null) Modifier.height(look.height) else Modifier)
            .then(tap)
            // Two lines sit in the middle of their box, as one line would at the top of it.
            .then(if (look.centred) Modifier.wrapContentHeight(Alignment.CenterVertically) else Modifier)
            .then(if (scale != null) Modifier.bounce(scale) else Modifier)
            .then(hidden),
    )
}
