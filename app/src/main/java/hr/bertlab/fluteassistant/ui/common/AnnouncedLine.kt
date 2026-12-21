// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * The words a line says to a screen reader: [text] without the emoji it starts with and the space after it, every
 * character before its first letter or digit ("⬆️ A little higher" says "A little higher"). The screen keeps the emoji.
 */
fun spokenWords(text: String): String = text.trimStart { !it.isLetterOrDigit() }

/**
 * A tab's one line, said to a screen reader whenever it changes (since 2026-12-02; spec
 * `2026-12-02-announcing-lines-design.md`: with TalkBack the lines changed without a word, and the tuner spoke only
 * under a finger). [content] draws the visible line and must put the [Modifier] it is given last on its text: that
 * hides it from the screen reader, and last keeps the text's node at the bounds it had (first, it took the outer box
 * of the text's own sizes, and a fit test read a shrunk line as its whole box). Over it a layer of the same size says
 * [spokenWords] of [text] as a polite live region, the one thing TalkBack reads and announces there, so nothing is read
 * twice. [text] is what is said, which a caller may hold back ([rememberSteady], the tuner's second); the visible line
 * shows its own words.
 *
 * [modifier] is the caller's and goes on the box round both; the box hands its least size on to the text, so a caller's
 * width or height does to the text what it did when it was the text's own (the text's sizes then act within it).
 *
 * A screen reader is told of a change to a line it already knows, never of a line that comes onto the screen (Compose
 * sends no change for a node it has not seen). So a line must stay one line while its words change (one call, not two
 * branches), and one whose coming is news says its words [SAY_ANEW_MS] after it comes, with [sayOnArrival]: quiet until
 * then, so that the words are a change. The same pause says the same words again when [sayAgainFor] changes while the
 * words stay ("Try again" for a second miss); new words say themselves at once. With [onClick] the layer is a button a
 * screen reader presses ([onClickLabel]); a finger still reaches the visible line's own pointer input under it.
 */
@Composable
fun AnnouncedLine(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    sayOnArrival: Boolean = false,
    sayAgainFor: Any? = null,
    content: @Composable (hidden: Modifier) -> Unit,
) {
    val said = sayAnew(spokenWords(text), sayOnArrival, sayAgainFor)
    val currentOnClick by rememberUpdatedState(onClick)
    Box(modifier, propagateMinConstraints = true) {
        content(Modifier.semantics { hideFromAccessibility() })
        Spacer(
            Modifier
                .matchParentSize()
                .semantics {
                    if (said.isNotEmpty()) contentDescription = said
                    liveRegion = LiveRegionMode.Polite
                    if (onClick != null) {
                        role = Role.Button
                        onClick(label = onClickLabel) { currentOnClick?.invoke(); true }
                    }
                },
        )
    }
}

/**
 * [value] once it has held for [millis]; until then the value held before, so a flicker in between is never seen. At 0
 * it is [value] itself. The tuner holds its whole line with it, so what a screen reader hears and presses change
 * together (the final review of 2026-12-02: a held "Perfect!" was a "How to tune" button for a second).
 */
@Composable
fun <T> rememberSteady(value: T, millis: Long): T {
    var held by remember { mutableStateOf(value) }
    LaunchedEffect(value, millis) {
        if (millis > 0) delay(millis.milliseconds)
        held = value
    }
    return if (millis > 0) held else value
}

/**
 * [words], or nothing for [SAY_ANEW_MS]: after the line comes, with [onArrival], and when [again] changes while the
 * words stay what they were, so that a screen reader is told the words are new.
 */
@Composable
private fun sayAnew(words: String, onArrival: Boolean, again: Any?): String {
    var quiet by remember { mutableStateOf(onArrival) }
    val before = remember { arrayOfNulls<String>(1) } // the words of the composition before this one
    val wordsBefore = before[0]
    SideEffect { before[0] = words }
    val launched = remember { BooleanArray(1) }
    LaunchedEffect(again) {
        val arriving = !launched[0]
        launched[0] = true
        if (arriving && !onArrival) return@LaunchedEffect
        if (!arriving && wordsBefore != words) return@LaunchedEffect // new words say themselves
        quiet = true
        delay(SAY_ANEW_MS.milliseconds)
        quiet = false
    }
    return if (quiet) "" else words
}

/**
 * How long a line is quiet before it says its words on arriving or again: longer than Compose's 100 ms between the
 * changes it sends a screen reader, so the quiet and the words reach it as two states.
 */
internal const val SAY_ANEW_MS = 300L
