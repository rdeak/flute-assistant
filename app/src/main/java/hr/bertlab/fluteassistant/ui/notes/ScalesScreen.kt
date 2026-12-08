// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleLine
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.ui.common.AnnouncedLine
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.BigActionButton
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.FINGERING_ASPECT_RATIO
import hr.bertlab.fluteassistant.ui.common.FingeringDiagram
import hr.bertlab.fluteassistant.ui.common.LineLook
import hr.bertlab.fluteassistant.ui.common.TabLine
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.fitOrScroll
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteInWords
import hr.bertlab.fluteassistant.ui.common.noteName
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.common.tintOf
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import java.util.Locale

/**
 * The scales game's own pieces of the notes tab (2026-12-03, spec `docs/superpowers/specs/2026-12-03-notes-scales-game-design.md`,
 * "What she sees" and "The end"): its one line, its hero row, its summary and a thing's sticker. The tab's back row (whose room
 * the line fills, beside the ⬅️), Pick, the staff ([ScaleStaff]) and the dots ([ScaleDots]) are placed by `OpenGame`; on a phone on its
 * side `ScalesSideways.kt` places the same pieces ([ScalesSideways], [ScalesPickerSideways], [ScalesSummarySideways]) and `NotesSideways`
 * hands the game over to it.
 */

/**
 * The words of the line for [scales]: the note a line names (the tonic at the start, the one shown after a second miss) is the
 * round's wanted note as written, with its octave figure raised as the flute's "Get ready" has it, and [spoken] the same
 * words as one plain string for [AnnouncedLine], which says them without the emoji. A line that names a note has one to
 * name: [ScaleState.line] is worked out from the notes played, and its last is "That's it!".
 */
private class ScaleLineWords(val shown: AnnotatedString, val spoken: String)

@Composable
private fun scaleLineWords(scales: ScaleUiState): ScaleLineWords {
    val resources = LocalResources.current
    val res = if (scales.micFailed) R.string.mic_failed else when (scales.round.line) {
        ScaleLine.START -> R.string.scale_start
        ScaleLine.THIS_ONE -> R.string.scale_this_one
        ScaleLine.TRY_AGAIN -> R.string.scale_try_again
        ScaleLine.DONE -> R.string.scale_done
        ScaleLine.NEXT -> R.string.scale_next
    }
    if (res != R.string.scale_start && res != R.string.scale_this_one) {
        val words = resources.getString(res)
        return ScaleLineWords(AnnotatedString(words), words)
    }
    val shown = noteInWords(res, checkNotNull(scales.round.wanted))
    return ScaleLineWords(shown, shown.text)
}

/**
 * The tab's one line in the scales game, in [FeedbackLine]'s place (the back row's, beside the ⬅️) and sizes: "🪈 Start on G4"
 * before the first note, "❓ Play the next note", "👀 Try again", "👀 This one: F♯5" and "🎉 That's it!" ([ScaleLine]), or, in
 * the error colour, that the microphone failed, as on the tuner and in Hold. "That's it!" bounces in. It shrinks to
 * [WordFloor] before it cuts a word (the longest Croatian line stays whole at twice the text on a 360 dp phone), and a caller
 * short of room breaks it between words ([maxLines]). A screen reader hears each new line by itself, without its emoji
 * ([AnnouncedLine], since 2026-12-02), "Try again" again for each new miss ([ScaleState.missCount]: the words are the same
 * for a miss on another note), and the line as it comes ([sayOnArrival], as Hold's does): the staff's spoken name names no
 * note, so "Start on G4" is how a screen reader's user is told the tonic, and nothing else says it on the tile, on Yes at the
 * microphone card or on Again. The line is quiet for [hr.bertlab.fluteassistant.ui.common.SAY_ANEW_MS] first, so the words are
 * a change to a line the screen reader knows.
 */
@Composable
internal fun ScalesLine(
    scales: ScaleUiState,
    modifier: Modifier = Modifier,
    maxFont: TextUnit = 32.sp,
    maxLines: Int = 1,
    height: Dp = FeedbackLineHeight,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
) {
    val words = scaleLineWords(scales)
    TabLine(
        words.shown, words.spoken, bounces = scales.round.line == ScaleLine.DONE && !scales.micFailed, modifier = modifier,
        error = scales.micFailed, sayOnArrival = true, sayAgainFor = scales.round.missCount,
        look = LineLook(maxFont, WordFloor.asTextSize(), maxLines, height, style),
    )
}

/**
 * The title of [item], the hero row's name and a sticker's spoken name ([scaleTitle] with the phone's own resources). A key's
 * scale or arpeggio: "D major" / "D-dur", a minor "E minor" / "e-mol", and a minor scale with a [form] "E minor, harmonic" /
 * "e-mol, harmonijska" (a major takes no form, nor an arpeggio: a minor's is the natural minor's, whatever forms were chosen).
 * Since 2026-12-04 a chromatic scale, "Chromatic from G" / "Kromatska od g", a dominant seventh, "Seventh in G" / "Septakord u
 * G-duru", and the diminished one, "Seventh from E♭" / "Septakord od es" ([form] is read by a minor scale only). A key's own name
 * is [scaleKeyInTitle], a note's [scaleNoteInTitle] (the dominant's key is a major's, capital in both languages).
 */
internal fun scaleTitle(resources: Resources, item: ScaleItem, form: Mode? = null): String = when (item) {
    is KeyScale -> keyTitle(resources, item.key, form)
    is KeyArpeggio -> keyTitle(resources, item.key, form = null)
    is ChromaticScale -> resources.getString(R.string.scale_title_chromatic, scaleNoteInTitle(resources, item.note))
    is SeventhChord -> if (item.shape == Shape.DOMINANT_SEVENTH) {
        resources.getString(R.string.scale_title_dominant, noteName(resources, item.note))
    } else {
        resources.getString(R.string.scale_title_diminished, scaleNoteInTitle(resources, item.note))
    }
}

/** [scaleTitle] in the screen's language. */
@Composable
internal fun scaleTitle(item: ScaleItem, form: Mode? = null): String = scaleTitle(LocalResources.current, item, form)

/**
 * What a screen reader calls [item] where it hears a thing by itself (a sticker's description, a Pick tile's, the name button's; never
 * shown): its [scaleTitle], and for a key's arpeggio that title with the word, "G major arpeggio" / "G-dur, akord", since a key's scale
 * and its arpeggio have stickers of their own and the same title (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`: with the
 * title alone a screen reader heard both stickers as "E minor", and both rounds' name buttons as "E minor, one octave").
 */
internal fun scaleSpokenName(resources: Resources, item: ScaleItem, form: Mode? = null): String {
    val title = scaleTitle(resources, item, form)
    return if (item is KeyArpeggio) resources.getString(R.string.scale_spoken_arpeggio, title) else title
}

/** [scaleSpokenName] in the screen's language. */
@Composable
internal fun scaleSpokenName(item: ScaleItem, form: Mode? = null): String = scaleSpokenName(LocalResources.current, item, form)

/**
 * The name button's second line (2026-12-04): how far [item] goes over [span], in words ("one octave", "a twelfth", "two octaves"),
 * and for a seventh its kind before them, "dominant, two octaves" / "dominantni, dvije oktave", "diminished, one octave".
 */
internal fun scaleRangeWords(resources: Resources, item: ScaleItem, span: Span): String {
    val range = resources.getString(spanRes(span))
    if (item !is SeventhChord) return range
    val kind = if (item.shape == Shape.DOMINANT_SEVENTH) R.string.scale_seventh_dominant else R.string.scale_seventh_diminished
    return resources.getString(R.string.scale_name_parts, resources.getString(kind), range)
}

/** [scaleRangeWords] in the screen's language. */
@Composable
internal fun scaleRangeWords(item: ScaleItem, span: Span): String = scaleRangeWords(LocalResources.current, item, span)

/** A key's title: "D major", "E minor", or with a [form] "E minor, harmonic" (a major key takes no form). */
private fun keyTitle(resources: Resources, key: ScaleKey, form: Mode?): String {
    val name = scaleKeyInTitle(resources, key)
    return when {
        !key.minor -> resources.getString(R.string.scale_title_major, name)
        form == null -> resources.getString(R.string.scale_title_minor, name)
        else -> resources.getString(R.string.scale_title_minor_form, name, resources.getString(formRes(form)))
    }
}

/**
 * A key's short name, a sticker's and a bead's label: its tonic as that note is written ([noteName]: B♭, F♯; Croatian B, Fis),
 * a minor key's in small letters (a, f♯; h, fis), as musicians write a minor key. Worked out from the note names, so a key
 * needs no word of its own in any language and nothing is kept in step with [ScaleKey]'s order.
 */
internal fun scaleKeyLabel(resources: Resources, key: ScaleKey): String =
    noteName(resources, key.tonic).let { if (key.minor) it.lowercase(Locale.ROOT) else it }

/**
 * A thing's short name, its sticker's and its bead's label (since 2026-12-04): a key's scale and arpeggio their key's
 * ([scaleKeyLabel]), a chromatic scale and a seventh the note on their sticker, capital with its sign (G, C♯, B♭, E♭; Croatian
 * G, Cis, B, Es).
 */
internal fun scaleItemLabel(resources: Resources, item: ScaleItem): String = when (item) {
    is KeyScale -> scaleKeyLabel(resources, item.key)
    is KeyArpeggio -> scaleKeyLabel(resources, item.key)
    is ChromaticScale, is SeventhChord -> noteName(resources, item.note)
}

/**
 * A key's name in a title or a spoken name: its tonic, which Croatian writes small for a minor ("fis-mol", as on a sticker)
 * and English does not ("F♯ minor"): `scale_minor_small_in_title` says which.
 */
internal fun scaleKeyInTitle(resources: Resources, key: ScaleKey): String =
    if (resources.getBoolean(R.bool.scale_minor_small_in_title)) scaleKeyLabel(resources, key) else noteName(resources, key.tonic)

/**
 * A note's name in a title, where a chromatic scale and the diminished seventh start (since 2026-12-04): Croatian writes a note
 * small ("od cis", "od es"), English capital ("from C♯"): `scale_note_small_in_title` says which.
 */
internal fun scaleNoteInTitle(resources: Resources, note: Pitch): String =
    noteName(resources, note).let { if (resources.getBoolean(R.bool.scale_note_small_in_title)) it.lowercase(Locale.ROOT) else it }

/**
 * The words of a minor's forms: the hero row's name says the round's ("F♯ minor, harmonic"), and the chips of Minor as on the scales
 * page of Pick say all three.
 */
@StringRes
internal fun formRes(mode: Mode): Int = when (mode) {
    Mode.HARMONIC_MINOR -> R.string.scale_form_harmonic
    Mode.MELODIC_MINOR -> R.string.scale_form_melodic
    Mode.MAJOR, Mode.NATURAL_MINOR -> R.string.scale_form_natural
}

/** The words of how far a scale climbs: the name button says them in its second line ([scaleRangeWords]), not the picker. */
@StringRes
internal fun spanRes(span: Span): Int = when (span) {
    Span.OCTAVE -> R.string.scale_span_octave
    Span.TWELFTH -> R.string.scale_span_twelfth
    Span.TWO_OCTAVES -> R.string.scale_span_two_octaves
}

/**
 * The scales game's hero row, [HeroRowHeight] tall like the tab's other screens': the scale's name, a button since 2026-12-04
 * ([ScaleNameButton]: a tap takes the thing one step further, [onFurther]), the whole width since 2026-12-08 (spec
 * `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The hero row upright": Pick, which stood at its end, is the tray under it,
 * [ScaleRowAndTray]). After a second miss the name gives its place to the wanted note's fingering ([FingeringDiagram], lit in the
 * note's colour, named as the note is written), in the middle of the row, until she plays it.
 */
@Composable
internal fun ScalesHeroRow(scales: ScaleUiState, onFurther: () -> Unit) {
    // The fingering is no wider than the row's height lets it be at its shape, so on a row wider than that (a tablet's) it stands in
    // the middle: held to a wider box it would be drawn from the box's start.
    val fingering = scales.round.revealed && scales.round.wanted != null
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(HeroRowHeight),
    ) {
        ScaleName(
            scales,
            onFurther,
            if (fingering) Modifier.widthIn(max = HeroRowHeight * FINGERING_ASPECT_RATIO).fillMaxWidth() else Modifier.fillMaxWidth(),
        )
    }
}

/**
 * What the hero row says of the scale, in [modifier]'s width: the name's button ([ScaleNameButton], whose tap is [onFurther]) or,
 * after a second miss, the wanted note's fingering in its place until she plays it, and no button then. A phone on its side puts it
 * under the line, in the card, with Pick in the column.
 */
@Composable
internal fun ScaleName(scales: ScaleUiState, onFurther: () -> Unit, modifier: Modifier = Modifier) {
    val wanted = scales.round.wanted
    if (scales.round.revealed && wanted != null) {
        FingeringDiagram(pitch = wanted, modifier = modifier.testTag("scale_fingering"))
    } else {
        ScaleNameButton(scales, onFurther, modifier)
    }
}

/**
 * The scale's name as a button (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "How far"; it was a white pill from
 * 2026-12-03): a tap takes the round's thing one step further ([onFurther]: one octave, a twelfth, two octaves and round again; a
 * seventh's two steps). The app's button look as Pick has it ([ChunkyButton]: the ink outline, the shadow under it, the press),
 * its face Pick's 60 dp and its shadow's 4 under it, so it stands where the pill stood.
 *
 * Inside, two lines, each a picture and its words: the kind's emoji at 22 dp (🪜 a scale, 🔺 an arpeggio, 🌈 a chromatic scale,
 * 🔻 a seventh; 26 until 2026-12-07, [NamePicture]) and the title; under them the bars of how far ([RangeBars]) and the range in
 * words, small and muted ("two octaves"; a seventh's kind before it, "dominant, two octaves": [scaleRangeWords]). The pictures stand in one narrow column and the words
 * in the other, so the words line up under the title (2026-12-04, in place of the drawing's emoji centred over both lines: beside
 * the bars and the emoji both, a seventh's second line could not be whole on a 360 dp phone, "dominantni, dvije oktave" needing 134
 * dp at [WordFloor] where the bars beside the emoji left under 120). The words shrink to [WordFloor] before they are cut and keep to their lines' heights at large text; the
 * pictures are sized in dp. No figure anywhere.
 *
 * A screen reader hears one button named by the thing's spoken name and the second line ("Seventh in G, dominant, two octaves", a key's
 * arpeggio "G major arpeggio, one octave": [scaleSpokenName], as a sticker is named, since the 🔺 that tells it from its key's scale says
 * nothing), its click "Go further" / "Idi dalje" (`scale_further`). The pictures say nothing, and the two lines' words are hidden from it,
 * as a Pick tile's word is, so the button does not carry them beside its name.
 */
@Composable
internal fun ScaleNameButton(scales: ScaleUiState, onFurther: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val turn = scales.turn
    val title = scaleTitle(turn.item, form = turn.scale.mode)
    val range = scaleRangeWords(turn.item, turn.scale.span)
    // Its spoken name, so a key's arpeggio is not heard as its scale: the 🔺 that tells them apart says nothing.
    val name = stringResource(R.string.scale_name_parts, scaleSpokenName(turn.item, form = turn.scale.mode), range)
    val further = stringResource(R.string.scale_further)
    val (emoji, tag) = kindEmoji(turn.item.kind)
    ChunkyButton(
        onClick = onFurther,
        shape = CircleShape,
        modifier = modifier
            .testTag("scale_hero_pill")
            .padding(bottom = NameDepth)
            .height(NameFace)
            .semantics {
                contentDescription = name
                // ChunkyButton's click has no label of its own: this one names it, for the same tap.
                onClick(label = further) { onFurther(); true }
            },
    ) {
        Row(modifier = Modifier.padding(start = NameStart, end = NameSide), horizontalArrangement = Arrangement.spacedBy(NameGap)) {
            // The pictures' column, the emoji's own width: the emoji centred on its line over the bars, which stand at the column's end,
            // a dp further from the curve that their foot comes near (1 dp right of the emoji's middle, which the eye does not see).
            Column(modifier = Modifier.width(NamePicture), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.height(NameTitleLine), contentAlignment = Alignment.Center) {
                    // A picture, in dp as the tab's other emoji; told apart by its tag in a test, silent for a screen reader. Its text box
                    // is wider than the picture (a third of it empty sides), and stands over the column's edges rather than widen it.
                    Emoji(emoji, size = NamePicture, modifier = Modifier.wrapContentWidth(unbounded = true).testTag(tag))
                }
                Box(Modifier.fillMaxWidth().height(NameRangeLine), contentAlignment = Alignment.CenterEnd) {
                    RangeBars(filled = barsFor(turn.scale.span))
                }
            }
            // The words' column: the title over the range, which starts where the title does.
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Box(Modifier.height(NameTitleLine), contentAlignment = Alignment.CenterStart) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 1.15.em),
                        maxLines = 1,
                        autoSize = shrinkTo(WordFloor, 24.sp),
                        modifier = Modifier.heightIn(max = NameTitleHeight).semantics { hideFromAccessibility() },
                    )
                }
                Box(Modifier.height(NameRangeLine), contentAlignment = Alignment.CenterStart) {
                    Text(
                        text = range,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 1.15.em),
                        color = colors.mutedText,
                        maxLines = 1,
                        autoSize = shrinkTo(WordFloor, 14.sp),
                        modifier = Modifier.heightIn(max = NameRangeLine).semantics { hideFromAccessibility() },
                    )
                }
            }
        }
    }
}

/**
 * The kind's emoji on the name button and its tag in the tests: the ladder, the triangle, the rainbow, the triangle pointed down. The
 * tray's kinds are marked by the same emoji (2026-12-08, [ScalePickRows]), without the name button's tags.
 */
internal fun kindEmoji(kind: ScaleKind): Pair<String, String> = when (kind) {
    ScaleKind.SCALE -> SCALE_EMOJI to "scale_hero_scale"
    ScaleKind.ARPEGGIO -> ARPEGGIO_EMOJI to "scale_hero_arpeggio"
    ScaleKind.CHROMATIC -> CHROMATIC_EMOJI to "scale_hero_chromatic"
    ScaleKind.SEVENTH -> SEVENTH_EMOJI to "scale_hero_seventh"
}

/** How many of the three bars are filled for [span]: one for an octave, two for a twelfth, three for two octaves (a seventh's two looks are one and three). */
private fun barsFor(span: Span): Int = when (span) {
    Span.OCTAVE -> 1
    Span.TWELFTH -> 2
    Span.TWO_OCTAVES -> 3
}

private const val SCALE_EMOJI = "🪜" // ladder
private const val ARPEGGIO_EMOJI = "🔺" // red triangle, pointed up
private const val CHROMATIC_EMOJI = "🌈" // rainbow, the chromatic page's tile
private const val SEVENTH_EMOJI = "🔻" // red triangle, pointed down, the sevenths' page's tile

/** The button's face, Pick's height, and its shadow's room under it: 64 dp in all, the pill's height before it. */
private val NameFace = 60.dp
private val NameDepth = 4.dp

/**
 * The room the two lines keep from the button's ends. The face's ends are half circles, whose 3 dp outline's inner edge reaches 12 dp
 * in at the second line's letters' foot and 15.1 at the bars' foot, so a line that ran to the pill's old 8 dp touched the curve (the
 * end of "dominantni, dvije oktave" at 360 dp, 2026-12-04). The end keeps [NameSide], 13 dp since 2026-12-08 (11 before): a line that
 * shrinks to fit fills its room and ends there whatever the button's width, and at 11 the fullest second lines stood under a dp from
 * the outline at their letters' foot ("dominantni, jedna oktava" 0.2 dp past it); at 13 every line keeps a dp at 360 dp. The start
 * keeps [NameStart], 16.5 dp since the same day (11 until 2026-12-07, when the first bar's foot ran 0.7 dp into the outline with the
 * words filling their room, then 15.5), which with the bars at their column's end stands the first bar's drawn foot nearly 3 dp clear
 * of the outline's inner edge, whatever the words take.
 */
private val NameSide = 13.dp
private val NameStart = 16.5.dp

/**
 * Between the pictures' column and the words (6 dp until 2026-12-07, with a 26 dp column and 11 at the start): narrower, with the
 * column the emoji's own width, so the words have the room "dominantni, jedna oktava" needs at [WordFloor] on a 360 dp phone (138.3 dp;
 * it lost "oktava" in 137.2). Upright the button has the hero row's whole width since 2026-12-08 (it shared the row with Pick), so
 * the words have 265.5 dp there; on its side the button keeps its own width.
 */
private val NameGap = 3.dp

/**
 * The kind's emoji, and the pictures' column as wide (2026-12-07): an emoji's text box is about 1.37 times its size, so at 26 dp the
 * box (35 dp) was cut to its 32 dp line, the picture drawn from the line's top with its foot on the line's, and on the emulator the 🌈
 * stood 1.9 dp over the tallest bar. At 22 the box (30 dp) stands whole in the line and keeps 2.6 dp over the bars' box, and the
 * picture's foot is inside its box. The column holds it and the 20 dp bars.
 */
private val NamePicture = 22.dp

/**
 * The two lines' heights: the first holds the emoji (its box, about 1.37 of its 22 dp, stands whole in it) and the title, at most
 * [NameTitleHeight] tall; the second the bars and the range. 50 dp of the face's 54 inside its outline, whatever the text size, which
 * only shrinks the words.
 */
private val NameTitleLine = 32.dp
private val NameTitleHeight = 30.dp
private val NameRangeLine = 18.dp

/** How many of [RangeBars]' three bars are filled, as the tests read it. */
internal val RangeBarsDrawnKey = SemanticsPropertyKey<Int>("RangeBarsDrawn")
private var SemanticsPropertyReceiver.rangeBarsDrawn by RangeBarsDrawnKey

/**
 * How far a scale goes, as a picture (2026-12-04, the spec's "How far"): three bars rising left to right, the first [filled] in the
 * text's colour and the rest outlined in the border's, as the approved drawing has them (20 x 15 dp, bars 4.5 wide and 5, 9 and 13
 * tall). A picture in dp, so large text does not grow it into the words; a screen reader hears nothing of it (the button says the
 * range in words) and no number.
 */
@Composable
internal fun RangeBars(filled: Int, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    Canvas(modifier.size(RangeBarsSize).semantics { rangeBarsDrawn = filled }) {
        val stroke = Stroke(width = BAR_STROKE.dp.toPx())
        val corner = CornerRadius(BAR_CORNER.dp.toPx())
        BAR_HEIGHTS.forEachIndexed { index, tall ->
            val topLeft = Offset((BAR_LEFT + index * BAR_STEP).dp.toPx(), (BAR_FOOT - tall).dp.toPx())
            val bar = Size(BAR_WIDTH.dp.toPx(), tall.dp.toPx())
            if (index < filled) {
                drawRoundRect(colors.text, topLeft, bar, corner)
                drawRoundRect(colors.text, topLeft, bar, corner, style = stroke)
            } else {
                drawRoundRect(colors.border, topLeft, bar, corner, style = stroke)
            }
        }
    }
}

private val RangeBarsSize = DpSize(20.dp, 15.dp)
private val BAR_HEIGHTS = listOf(5f, 9f, 13f)
private const val BAR_LEFT = 1f
private const val BAR_STEP = 6.5f
private const val BAR_WIDTH = 4.5f
private const val BAR_FOOT = 14f
private const val BAR_STROKE = 1.2f
private const val BAR_CORNER = 1.2f

/**
 * What the scales game's round came to, in place of the staff, as one message like the notes game's (the user's pick of
 * 2026-11-10): a hopping trophy (higher, with a sparkle either side, after a round with every note right first time), the
 * sticker of the thing played large, its colour rising from where the round began ([ScaleUiState.startProgress]) to where it stands now,
 * and one big button to go again. The headline is the hero row's; no number is on the screen, and a screen reader hears the
 * round's score on the trophy and the thing's name on the sticker. It fits as the notes game's summary does ([fitSummary]):
 * the trophy gives way to the room that leaves, and only below its floor does the column scroll.
 */
@Composable
internal fun ScalesSummary(scales: ScaleUiState, onPlayAgain: () -> Unit, modifier: Modifier = Modifier) {
    val round = scales.round
    BoxWithConstraints(modifier) {
        val fit = rememberSummaryFit(room = maxHeight, rows = 1, keyHeight = SummaryStickerSize.height)
        Column(
            modifier = Modifier.fitOrScroll(fits = maxHeight >= fit.minHeight, minHeight = fit.minHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            SummaryTrophy(round.score, round.notes.size, fontSize = fit.trophySize)
            SummarySticker(scales)
            BigActionButton(
                icon = AppIcons.Again,
                text = stringResource(R.string.play_again),
                color = ActionGo,
                onClick = onPlayAgain,
                modifier = Modifier.padding(bottom = AgainPadding),
            )
        }
    }
}

/** The summary's sticker: the thing played alone is the reward, so it is larger than the notes' largest key (62 x 70), in the same shape. */
internal val SummaryStickerSize = DpSize(88.dp, 100.dp)

/**
 * The summary's sticker in its row, upright and on its side: the thing of the round, its colour rising from where the round
 * began. The room over it keeps its star off what stands above it (the trophy, the headline), and the row is as tall as the
 * key and its shadow, as the keys' rows are.
 */
@Composable
internal fun SummarySticker(scales: ScaleUiState) {
    Box(Modifier.padding(top = NoteKeyOverhang).height(SummaryStickerSize.height + NoteKeyDepth)) {
        ScaleSticker(
            item = scales.turn.item,
            progress = scales.progress,
            width = SummaryStickerSize.width,
            height = SummaryStickerSize.height,
            modifier = Modifier.testTag("scale_sticker"),
            from = scales.startProgress,
        )
    }
}

/**
 * What [ScaleSticker] draws, as the tests read it ([ScaleStickerDrawnKey]): the [letter]'s colour that fills it, the [tint]
 * under the fill, how much it is filled ([share], 0 to 1, as it is now while it rises) and whether it is [learned].
 */
internal data class ScaleStickerDrawn(val letter: Color, val tint: Color, val share: Float, val learned: Boolean)

internal val ScaleStickerDrawnKey = SemanticsPropertyKey<ScaleStickerDrawn>("ScaleStickerDrawn")
private var SemanticsPropertyReceiver.scaleStickerDrawn by ScaleStickerDrawnKey

/**
 * A thing of the scales game as a sticker (a key's scale or arpeggio, since 2026-12-04 also a chromatic scale or a seventh), [NoteKey]'s
 * look ([StickerFace], the one both draw): the pale tint of its note's letter ([noteColor] of [ScaleItem.note], the letter it is written
 * on, so A♭ major is A's and F♯ minor F's), which the letter's colour fills from the bottom as far as the thing is learned (a fifth of it
 * for each, [ScaleProgress.fifthsOf]), a star over the corner once it is learned ([ScaleProgress.isLearned]), and its label
 * ([scaleItemLabel]) in ink on a light ground and the theme's text on a dark one (both where the fill's edge crosses the name, as a
 * note's key draws it). The progress is a picture, so no number is on it; a screen reader hears its spoken name ("F♯ minor", an
 * arpeggio's "F♯ minor arpeggio": [scaleSpokenName]), and "learned" after it once the star is there. With [onClick] it is the picker's button, to switch it off; without, a plain sticker in
 * the same look, for the summary. With [from], the progress a round began with, the colour starts as high as the thing was then and
 * rises (or sinks, after a miss) to where [progress] has it, a little after the sticker appears. The star hangs outside the outline:
 * whatever holds a sticker must not clip it.
 *
 * [modifier] is the first optional parameter, as Compose has it, so [from], [onClick] and [button] are passed by name. [button] goes on
 * the node a screen reader hears and a tap switches (Pick's pages tag it with the thing, since 2026-12-04), [modifier] on the sticker's room.
 */
@Composable
internal fun ScaleSticker(
    item: ScaleItem,
    progress: ScaleProgress,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    from: ScaleProgress? = null,
    onClick: (() -> Unit)? = null,
    button: Modifier = Modifier,
) {
    val letter = noteColor(item.note)
    val tint = tintOf(letter)
    val share = risingShare(shareOf(progress, item), from?.let { shareOf(it, item) })
    val learned = progress.isLearned(item)
    val label = scaleItemLabel(LocalResources.current, item)
    // Its spoken name, so an arpeggio's sticker is not heard as its key's scale's (2026-12-04, [scaleSpokenName]).
    val title = scaleSpokenName(item)
    val description = if (learned) stringResource(R.string.note_known, title) else title
    // The name and the star are pictures, in dp, so large text does not grow them out of the key.
    val labelSize = (height * LABEL_SHARE).asTextSize()
    StickerFace(
        letter = letter,
        tint = tint,
        share = share,
        learned = learned,
        width = width,
        height = height,
        corner = StickerCorner * (height / NoteKeyHeight),
        modifier = modifier,
        inner = Modifier.semantics { scaleStickerDrawn = ScaleStickerDrawn(letter, tint, share, learned) },
        onClick = onClick,
        button = button,
    ) { color, picture ->
        StickerLabel(label, color, labelSize, if (picture) Modifier.clearAndSetSemantics { } else Modifier.semantics { contentDescription = description })
    }
}

/** A sticker's label: the thing's short name in one line, shrinking before it is cut (a three-letter Croatian "fis" in a small key). The picker's stickers that are off draw it too. */
@Composable
internal fun StickerLabel(label: String, color: Color, size: TextUnit, modifier: Modifier) {
    Text(
        text = label,
        style = MaterialTheme.typography.titleLarge.copy(fontSize = size),
        color = color,
        maxLines = 1,
        autoSize = shrinkTo(StickerLabelFloor, size),
        modifier = modifier.padding(horizontal = 4.dp),
    )
}

/** How much of a sticker the colour fills for [item]: nothing at 0, all of it at [ScaleProgress.LEARNED_AT]. */
private fun shareOf(progress: ScaleProgress, item: ScaleItem): Float =
    progress.fifthsOf(item).coerceIn(0, ScaleProgress.LEARNED_AT).toFloat() / ScaleProgress.LEARNED_AT

/** The label is this share of the sticker's height (22 dp on the picker's 50), the star the notes' 14 dp at that size. */
internal const val LABEL_SHARE = 0.44f
private val StickerCorner = 14.dp

/** The least a sticker's label shrinks to, in dp. */
private val StickerLabelFloor = 8.dp
