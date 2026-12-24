// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.em
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/**
 * Where a string has the flute. It is never drawn as an emoji (since 2026-12-24, the user: "everytime use just concert flute
 * everywhere"): phones draw a wooden flute that reads as a recorder, and a phone before Android 14 an empty box. The drawn
 * concert flute stands in its place, [FlutePicture] on a tab and [withDrawnFlute] in a line of words.
 */
const val FLUTE_EMOJI = "\uD83E\uDE88" // flute

/** The test tag of a [FlutePicture]. */
const val FLUTE_PICTURE_TAG = "flute_picture"

/** A [FlutePicture]'s width over its height, the drawing's own (`ic_part_flute`). */
const val FLUTE_PICTURE_ASPECT = 120f / 74f

/** The drawn flute's width in a line of words, as a share of the words' size: about as large as the emoji beside it was. */
private const val FLUTE_IN_WORDS = 1.7f

/**
 * The concert flute, as large as [modifier] says. Decorative, as an [Emoji] is. [drawing] is the theme's for the page, the card
 * and the bar; a place that is light at night too names the day's.
 */
@Composable
fun FlutePicture(modifier: Modifier = Modifier, @DrawableRes drawing: Int = FluteTheme.colors.flute) {
    Image(painterResource(drawing), contentDescription = null, modifier = modifier.testTag(FLUTE_PICTURE_TAG))
}

/**
 * These words with room for the drawn flute wherever they have [FLUTE_EMOJI]; a `Text` that shows them is given
 * [FluteInWords], which draws it there. Read as plain text they are unchanged, so a screen reader's words and a test's are too.
 */
fun AnnotatedString.withDrawnFlute(): AnnotatedString {
    if (FLUTE_EMOJI !in text) return this
    val words = this
    return buildAnnotatedString {
        var from = 0
        while (true) {
            val at = words.text.indexOf(FLUTE_EMOJI, from)
            if (at < 0) break
            append(words.subSequence(from, at))
            appendInlineContent(FLUTE_IN_WORDS_ID, FLUTE_EMOJI)
            from = at + FLUTE_EMOJI.length
        }
        append(words.subSequence(from, words.length))
    }
}

private const val FLUTE_IN_WORDS_ID = "flute"

/** What draws the flute in words [withDrawnFlute]: sized by the words, so it shrinks with them. */
val FluteInWords: Map<String, InlineTextContent> = mapOf(
    FLUTE_IN_WORDS_ID to InlineTextContent(
        Placeholder(FLUTE_IN_WORDS.em, (FLUTE_IN_WORDS / FLUTE_PICTURE_ASPECT).em, PlaceholderVerticalAlign.TextCenter),
    ) { FlutePicture(Modifier.fillMaxSize()) },
)
