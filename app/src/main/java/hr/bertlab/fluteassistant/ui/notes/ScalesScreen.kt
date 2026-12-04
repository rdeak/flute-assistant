// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleLine
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.ui.common.AnnouncedLine
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.BigActionButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.FingeringDiagram
import hr.bertlab.fluteassistant.ui.common.LineLook
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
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
 * "What she sees" and "The end"): its one line, its hero row, its summary and the key's sticker. The tab's back row (whose room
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
 * The title of [key]'s scale, "D major" / "D-dur", or of a minor one, "E minor" / "e-mol", and with a [form] "E minor, harmonic"
 * / "e-mol, harmonijska" (a major key takes no form). The hero row says it with the turn's form, none for a minor arpeggio (it
 * is the natural minor's, whatever forms were chosen), and a sticker's spoken name is it with no form. The key's own name is
 * [scaleKeyInTitle].
 */
@Composable
internal fun scaleTitle(key: ScaleKey, form: Mode? = null): String {
    val name = scaleKeyInTitle(LocalResources.current, key)
    return when {
        !key.minor -> stringResource(R.string.scale_title_major, name)
        form == null -> stringResource(R.string.scale_title_minor, name)
        else -> stringResource(R.string.scale_title_minor_form, name, stringResource(formRes(form)))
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
 * A key's name in a title or a spoken name: its tonic, which Croatian writes small for a minor ("fis-mol", as on a sticker)
 * and English does not ("F♯ minor"): `scale_minor_small_in_title` says which.
 */
internal fun scaleKeyInTitle(resources: Resources, key: ScaleKey): String =
    if (resources.getBoolean(R.bool.scale_minor_small_in_title)) scaleKeyLabel(resources, key) else noteName(resources, key.tonic)

/** The words of a minor's forms and of how far a scale climbs: the hero row says them, and so does the scales picker's chips. */
@StringRes
internal fun formRes(mode: Mode): Int = when (mode) {
    Mode.HARMONIC_MINOR -> R.string.scale_form_harmonic
    Mode.MELODIC_MINOR -> R.string.scale_form_melodic
    Mode.MAJOR, Mode.NATURAL_MINOR -> R.string.scale_form_natural
}

@StringRes
internal fun spanRes(span: Span): Int = when (span) {
    Span.OCTAVE -> R.string.scale_span_octave
    Span.TWELFTH -> R.string.scale_span_twelfth
    Span.TWO_OCTAVES -> R.string.scale_span_two_octaves
}

/**
 * The scales game's hero row, [HeroRowHeight] tall like the tab's other screens': the scale's name in a white pill with the
 * Pick button ([pick]) at the end. In the pill, the ladder 🪜 (a scale) or the triangle 🔺 (an arpeggio) at 26 dp, the title
 * and, small and muted under it, how far the scale climbs, in words (no figure). After a second miss the pill gives its place
 * to the wanted note's fingering ([FingeringDiagram], lit in the note's colour, named as the note is written), until she
 * plays it. The title and the range shrink to [WordFloor] before they are cut, and keep to the pill's height at large text.
 */
@Composable
internal fun ScalesHeroRow(scales: ScaleUiState, pick: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HeroGap),
        modifier = Modifier
            .fillMaxWidth()
            .height(HeroRowHeight),
    ) {
        ScaleName(scales, Modifier.weight(1f))
        pick()
    }
}

/**
 * What the hero row says of the scale, in [modifier]'s width: the name's pill ([ScaleNamePill]) or, after a second miss, the wanted
 * note's fingering in its place until she plays it. A phone on its side puts it under the line, in the card, with Pick in the column.
 */
@Composable
internal fun ScaleName(scales: ScaleUiState, modifier: Modifier = Modifier) {
    val wanted = scales.round.wanted
    if (scales.round.revealed && wanted != null) {
        FingeringDiagram(pitch = wanted, modifier = modifier.testTag("scale_fingering"))
    } else {
        ScaleNamePill(scales, modifier)
    }
}

/** The white pill of the hero row: 64 dp tall as Pick is with its shadow, the card's fill and the border's colour, as the streak's flames' pill is. */
@Composable
private fun ScaleNamePill(scales: ScaleUiState, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val arpeggio = scales.turn.scale.shape == Shape.ARPEGGIO
    val turn = scales.turn
    val title = scaleTitle(turn.key, form = turn.scale.mode.takeUnless { arpeggio })
    val range = stringResource(spanRes(scales.turn.scale.span))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PillGap, Alignment.CenterHorizontally),
        modifier = modifier
            .testTag("scale_hero_pill")
            .height(PillHeight)
            .clip(PillShape)
            .background(colors.card)
            .border(OutlineWidth, colors.border, PillShape)
            .padding(horizontal = PillSide),
    ) {
        // A picture, in dp as the tab's other emoji; the pill is told apart by its tag in a test, and a screen reader hears the words.
        Emoji(
            if (arpeggio) ARPEGGIO_EMOJI else SCALE_EMOJI,
            size = PillEmoji,
            modifier = Modifier.testTag(if (arpeggio) "scale_hero_arpeggio" else "scale_hero_scale"),
        )
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 1.15.em),
                maxLines = 1,
                autoSize = shrinkTo(WordFloor, 24.sp),
                modifier = Modifier.heightIn(max = PillTitleHeight),
            )
            Text(
                text = range,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 1.15.em),
                color = colors.mutedText,
                maxLines = 1,
                autoSize = shrinkTo(WordFloor, 14.sp),
                modifier = Modifier.heightIn(max = PillRangeHeight),
            )
        }
    }
}

private const val SCALE_EMOJI = "🪜" // ladder
private const val ARPEGGIO_EMOJI = "🔺" // red triangle, pointed up

/** Between the pill (or the fingering) and Pick in the hero row. */
private val HeroGap = 12.dp
private val PillHeight = 64.dp
private val PillShape = CircleShape
private val PillSide = 8.dp
private val PillGap = 6.dp
private val PillEmoji = 26.dp

/** The most the title is tall and the range under it: 48 dp of the pill's 58 inside, whatever the text size, which only shrinks the words. */
private val PillTitleHeight = 30.dp
private val PillRangeHeight = 18.dp

/**
 * What the scales game's round came to, in place of the staff, as one message like the notes game's (the user's pick of
 * 2026-11-10): a hopping trophy (higher, with a sparkle either side, after a round with every note right first time), the
 * key's sticker large, its colour rising from where the round began ([ScaleUiState.startProgress]) to where it stands now,
 * and one big button to go again. The headline is the hero row's; no number is on the screen, and a screen reader hears the
 * round's score on the trophy and the key's name on the sticker. It fits as the notes game's summary does ([fitSummary]):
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

/** The summary's sticker: the key alone is the reward, so it is larger than the notes' largest key (62 x 70), in the same shape. */
internal val SummaryStickerSize = DpSize(88.dp, 100.dp)

/**
 * The summary's sticker in its row, upright and on its side: the key of the round, its colour rising from where the round
 * began. The room over it keeps its star off what stands above it (the trophy, the headline), and the row is as tall as the
 * key and its shadow, as the keys' rows are.
 */
@Composable
internal fun SummarySticker(scales: ScaleUiState) {
    Box(Modifier.padding(top = NoteKeyOverhang).height(SummaryStickerSize.height + NoteKeyDepth)) {
        ScaleSticker(
            key = scales.turn.key,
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
 * A key of the scales game as a sticker, [NoteKey]'s look ([StickerFace], the one both draw): the pale tint of the key's letter ([noteColor] of its tonic, the
 * letter it is written on, so A♭ major is A's and F♯ minor F's), which the letter's colour fills from the bottom as far as the
 * key is learned (a fifth of it for each, [ScaleProgress.fifthsOf]), a star over the corner once it is learned
 * ([ScaleProgress.isLearned]), and its label ([scaleKeyLabel]) in ink on a light ground and the theme's text on a dark one
 * (both where the fill's edge crosses the name, as a note's key draws it). The progress is a picture, so no number is
 * on it; a screen reader hears the key's title ("F♯ minor"), and "learned" after it once the star is there. With [onClick] it is
 * the picker's button, to switch the key off; without, a plain key in the same look, for the summary. With [from], the progress a
 * round began with, the colour starts as high as the key was then and rises (or sinks, after a miss) to where [progress] has it,
 * a little after the sticker appears. The star hangs outside the outline: whatever holds a sticker must not clip it.
 *
 * [modifier] is the first optional parameter, as Compose has it, so [from] and [onClick] are passed by name.
 */
@Composable
internal fun ScaleSticker(
    key: ScaleKey,
    progress: ScaleProgress,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    from: ScaleProgress? = null,
    onClick: (() -> Unit)? = null,
) {
    val letter = noteColor(key.tonic)
    val tint = tintOf(letter)
    val share = risingShare(shareOf(progress, key), from?.let { shareOf(it, key) })
    val learned = progress.isLearned(key)
    val label = scaleKeyLabel(LocalResources.current, key)
    val title = scaleTitle(key)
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
    ) { color, picture ->
        StickerLabel(label, color, labelSize, if (picture) Modifier.clearAndSetSemantics { } else Modifier.semantics { contentDescription = description })
    }
}

/** A sticker's label: the key's short name in one line, shrinking before it is cut (a three-letter Croatian "fis" in a small key). The picker's keys that are off draw it too. */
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

/** How much of a sticker the colour fills for [key]: nothing at 0, all of it at [ScaleProgress.LEARNED_AT]. */
private fun shareOf(progress: ScaleProgress, key: ScaleKey): Float =
    progress.fifthsOf(key).coerceIn(0, ScaleProgress.LEARNED_AT).toFloat() / ScaleProgress.LEARNED_AT

/** The label is this share of the sticker's height (22 dp on the picker's 50), the star the notes' 14 dp at that size. */
internal const val LABEL_SHARE = 0.44f
private val StickerCorner = 14.dp

/** The least a sticker's label shrinks to, in dp. */
private val StickerLabelFloor = 8.dp
