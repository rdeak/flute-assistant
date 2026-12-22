// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.BigActionButton
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SPARKLES_EMOJI
import hr.bertlab.fluteassistant.ui.common.SPEAKER_EMOJI
import hr.bertlab.fluteassistant.ui.common.STAR_EMOJI
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.chunky
import hr.bertlab.fluteassistant.ui.common.dashedBorder
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.noteText
import hr.bertlab.fluteassistant.ui.common.noteTint
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.Go
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * The game's notes in rows by octave, highest on top as on the staff and the flute: c3
 * alone, then c2 to h2, then c1 to h1, left-aligned so the letters line up.
 */
private val OCTAVE_ROWS: List<List<Int>> = StaffNotes.ALL.chunked(7).reversed()

/**
 * The notes the game may ask, one pill each in [OCTAVE_ROWS]: the chosen ones a sticker in
 * their letter's color that fills as the note is learned ([progress]), the rest dashed. A tap calls [onToggle]; the ViewModel keeps the
 * last note from being switched off. Under them one switch row for the sound of a found
 * note ([soundOn], [onToggleSound]): a setting, so it lives here rather than on the game
 * screen. Last, one big OK button ([onDone]) closes the picker: choices apply as they are
 * tapped, so OK only brings the game back.
 */
@Composable
fun PracticeNotePicker(
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    progress: NoteProgress,
    soundOn: Boolean,
    onToggleSound: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    flown: Set<Int> = emptySet(),
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        NoteRows(selected = selected, onToggle = onToggle, progress = progress, flown = flown)
        SoundSettingRow(soundOn = soundOn, onToggleSound = onToggleSound)
        BigActionButton(
            icon = AppIcons.Done,
            text = stringResource(R.string.choose_notes_done),
            color = ActionGo,
            onClick = onDone,
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}

/**
 * The notes in [OCTAVE_ROWS]: one pill each, the chosen ones a [NoteKey] of the sticker book (how far
 * each is learned, from [progress]), the rest dashed. The upright picker draws them 44 x 50 dp, 4 dp
 * apart, narrower where a row of them is wider than the room (since 2026-12-17: on a 360 dp phone the card
 * is 286 dp inside, and each row's B had none left, 0 dp wide); sideways the keys are bigger and fit the card.
 * A row is its keys' height and the shadow under them; the rows are one group for a screen reader. The rows
 * do not clip, so a known key's star can hang over the corner.
 */
@Composable
internal fun NoteRows(
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    progress: NoteProgress,
    modifier: Modifier = Modifier,
    keyWidth: Dp = NoteKeyWidth,
    keyHeight: Dp = NoteKeyHeight,
    gap: Dp = 4.dp,
    flown: Set<Int> = emptySet(),
) {
    val groupLabel = stringResource(R.string.practice_notes)
    val shape = keyShape(keyHeight)
    BoxWithConstraints(modifier) {
        val perRow = OCTAVE_ROWS.maxOf { it.size }
        val keyWidth = minOf(keyWidth, (maxWidth - gap * (perRow - 1)) / perRow)
        NoteRowKeys(selected, onToggle, progress, keyWidth, keyHeight, gap, flown, shape, Modifier.semantics { contentDescription = groupLabel })
    }
}

/** [NoteRows]' keys, each [keyWidth] by [keyHeight]. */
@Composable
private fun NoteRowKeys(
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    progress: NoteProgress,
    keyWidth: Dp,
    keyHeight: Dp,
    gap: Dp,
    flown: Set<Int>,
    shape: Shape,
    modifier: Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        OCTAVE_ROWS.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.height(keyHeight + NoteKeyDepth)) {
                row.forEach { midi ->
                    if (midi in selected) {
                        NoteKey(
                            midi = midi,
                            progress = progress,
                            flown = midi in flown,
                            width = keyWidth,
                            height = keyHeight,
                            onClick = { onToggle(midi) },
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(width = keyWidth, height = keyHeight)
                                .offKey(shape) { onToggle(midi) },
                        ) {
                            val name = noteLabel(midi)
                            StickerLabel(noteText(midi), FluteTheme.colors.mutedText, PickerLabelSize.asTextSize(), Modifier.semantics { contentDescription = name })
                        }
                    }
                }
            }
        }
    }
}

/** The shape of every key of the rows, chosen or not: round at 0.4 of its height. The scales game's stickers take it too. */
internal fun keyShape(height: Dp) = RoundedCornerShape(height * 0.4f)

/**
 * A key that is off, a note of the picker: dashed and plain in its [shape],
 * with no fill and no shadow, and a tap chooses it ([onClick]). It is a box to tick.
 */
@Composable
internal fun Modifier.offKey(shape: Shape, onClick: () -> Unit): Modifier =
    offLook(shape).toggleable(value = false, role = Role.Checkbox) { onClick() }

/** [offKey]'s look alone, for a thing that is off and no box to tick: the scales game's chips, one choice of three (since 2026-12-22). */
@Composable
internal fun Modifier.offLook(shape: Shape): Modifier = dashedBorder(OutlineWidth / 2, FluteTheme.colors.border, shape).clip(shape)

/**
 * A chosen note as a sticker of the sticker book: the pale tint of its letter's color, which the
 * color itself fills from the bottom as far as the note is learned (nothing at 0, all of it at
 * [NoteProgress.KNOWN_AT]), and a star over the corner once it is known. The progress is a picture,
 * so no number is on the key; a screen reader hears the name, and "learned" after it once the star is
 * there. With [onClick] it is the picker's button, to switch the note off; without, a plain key in the
 * same look, for the summary. [grew] is a note that moved up this round: a sparkle over the other corner
 * and the trophy's hop. The summary's keys are larger than the picker's: [scale] is how much, and the
 * name, the star and the sparkle grow by it (the picker's keys on a phone on its side are larger too, and keep the
 * upright key's name and star: their [scale] is 1). With [from], the progress a round began with, the color
 * starts as high as the note was then and rises (or sinks, after a miss) to where [progress] has it,
 * a little after the key appears: the round's reward, seen as it is earned.
 *
 * The look is [StickerFace]'s, which the scales game's stickers share. The star and the sparkle hang outside the outline:
 * whatever holds a [NoteKey] must not clip it.
 */
@Composable
internal fun NoteKey(
    midi: Int,
    progress: NoteProgress,
    modifier: Modifier = Modifier,
    width: Dp = NoteKeyWidth,
    height: Dp = NoteKeyHeight,
    grew: Boolean = false,
    scale: Float = 1f,
    from: NoteProgress? = null,
    onClick: (() -> Unit)? = null,
    flown: Boolean = false,
    flew: Boolean = false,
) {
    val known = progress.isKnown(midi)
    // A key that is known is described as learned, and one flown in Hold as flown: the one description a key has, so a
    // screen reader hears it once.
    val label = noteLabel(midi)
    val named = if (known) stringResource(R.string.note_known, label) else label
    StickerFace(
        letter = noteColor(midi),
        tint = noteTint(midi),
        share = risingShare(shareOf(progress, midi), from?.let { shareOf(it, midi) }),
        learned = known,
        width = width,
        height = height,
        name = noteText(midi),
        description = if (flown) stringResource(R.string.note_flown, named) else named,
        modifier = modifier,
        sized = NoteKeyHeight * scale,
        // A key that grew, or got its balloon this round, hops.
        inner = if (grew || flew) Modifier.trophyHop() else Modifier,
        onClick = onClick,
        switches = true,
    ) { corner ->
        // The balloon of a note flown for a full bar in Hold (since 2026-11-28) keeps the top-left corner: the key's ✨
        // is not drawn under it (the spec's default, shown to the user at Gate 1), and the key still hops.
        if (flown) {
            Emoji(BALLOON_EMOJI, size = corner, modifier = Modifier.align(Alignment.TopStart).offset(x = (-9).dp, y = -NoteKeyOverhang).testTag("key_balloon"))
        } else if (grew || flew) {
            Emoji(SPARKLES_EMOJI, size = corner, modifier = Modifier.align(Alignment.TopStart).offset(x = (-9).dp, y = -NoteKeyOverhang).testTag("key_sparkle"))
        }
    }
}

/**
 * A sticker's face, the look the sticker book's keys ([NoteKey]) and the scales game's ([ScaleSticker]) share: the pale
 * [tint] of a letter's color, which the [letter]'s color itself fills from the bottom as far as [share] says (0 to 1), its
 * [name] ([StickerLabel]) and a star over the corner once it is [learned]. With [onClick] it is a button: a scales
 * sticker, which plays, or with [switches] the notes picker's, to switch it off; without, a plain key in the same look, for the summary.
 *
 * The name and the star are the face's own (since 2026-12-19; each caller built its own until then, and the two had come
 * apart): pictures, in dp, so large text does not grow them out of the key, [LABEL_SHARE] of the height the face is [sized]
 * for and the 14 dp star at 50 dp. That height is the key's own, but for a key that only stands larger on a wider page.
 *
 * The name is drawn in ink on a light ground and in the theme's text on the dark tint of night. It sits across the fill's
 * edge while the key is under way, so where the two grounds want different colors (night) it is drawn twice, each copy
 * clipped to its ground; the copy a screen reader and a test find is the tint's and says [description], and the fill's is
 * a picture only, which says nothing.
 *
 * The star, and whatever [extra] draws at a corner (it is handed the star's size), hang outside the outline, so they are drawn beside the key and not in
 * it ([chunky] clips what it holds to the key's shape): whatever holds a sticker must not clip it. [modifier] is the
 * caller's, before the size; [inner] comes after it (a hop, or what a test reads); [button] is on the key itself, the node a tap
 * presses and a screen reader hears (a scales sticker's tag).
 */
@Composable
internal fun StickerFace(
    letter: Color,
    tint: Color,
    share: Float,
    learned: Boolean,
    width: Dp,
    height: Dp,
    name: AnnotatedString,
    description: String,
    modifier: Modifier = Modifier,
    sized: Dp = height,
    inner: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    switches: Boolean = false,
    button: Modifier = Modifier,
    extra: @Composable BoxScope.(corner: Dp) -> Unit = {},
) {
    val colors = FluteTheme.colors
    val shape = keyShape(height)
    val labelSize = (sized * LABEL_SHARE).asTextSize()
    val corner = StickerCorner * (sized / NoteKeyHeight)
    val label: @Composable (Color, Boolean) -> Unit = { color, picture ->
        StickerLabel(name, color, labelSize, if (picture) Modifier.clearAndSetSemantics { } else Modifier.semantics { contentDescription = description })
    }
    val onTint = labelOn(tint, colors.text)
    val onFill = labelOn(letter, colors.text)
    val oneColor = when {
        share <= 0f -> onTint
        share >= 1f || onFill == onTint -> onFill
        else -> null
    }
    // Under the name. The key itself clips to its shape, so the fill needs no clip of its own, and its outline is drawn over it.
    val inside: @Composable BoxScope.() -> Unit = {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    if (share > 0f) {
                        val filled = size.height * share
                        drawRect(letter, topLeft = Offset(0f, size.height - filled), size = Size(size.width, filled))
                    }
                },
        )
        if (oneColor != null) {
            label(oneColor, false)
        } else {
            ClippedToGround(share, onFill = false) { label(onTint, false) }
            ClippedToGround(share, onFill = true) { label(onFill, true) }
        }
    }
    Box(modifier.size(width = width, height = height).then(inner)) {
        if (onClick != null) {
            ChunkyButton(
                onClick = onClick,
                checked = if (switches) true else null,
                shape = shape,
                color = tint,
                depth = NoteKeyDepth,
                modifier = Modifier.fillMaxSize().then(button),
                content = inside,
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize().then(button).chunky(shape, tint, colors.outline, NoteKeyDepth),
                content = inside,
            )
        }
        if (learned) {
            Emoji(STAR_EMOJI, size = corner, modifier = Modifier.align(Alignment.TopEnd).offset(x = 9.dp, y = -NoteKeyOverhang).testTag("key_star"))
        }
        extra(corner)
    }
}

/**
 * A sticker's name: a note's ("G⁴", "Sol³") or a scales thing's short one, in one line, shrinking before it is cut (a
 * three-letter Croatian "fis" in a small key, a fixed-do name with its octave), down to [StickerLabelFloor], inside
 * [StickerLabelAir] at each side. The keys and stickers that are off draw it too, muted. [modifier] says what a screen
 * reader hears; it is the text's own, inside the air, so the name's bounds are the text's.
 */
@Composable
internal fun StickerLabel(text: AnnotatedString, color: Color, size: TextUnit, modifier: Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(fontSize = size),
        color = color,
        maxLines = 1,
        autoSize = shrinkTo(StickerLabelFloor, size),
        modifier = Modifier.padding(horizontal = StickerLabelAir).then(modifier),
    )
}

/** A sticker's name is this share of the height it is sized for (22 dp on the picker's 50), its star 14 dp at that size. */
internal const val LABEL_SHARE = 0.44f
private val StickerCorner = 14.dp

/** The least a sticker's name shrinks to, in dp, and the air kept at each of its sides. */
private val StickerLabelFloor = 8.dp
private val StickerLabelAir = 4.dp

/** How much of a key the color fills for [midi] at [progress]: nothing at 0, all of it at [NoteProgress.KNOWN_AT]. */
private fun shareOf(progress: NoteProgress, midi: Int): Float =
    progress.countOf(midi).coerceIn(0, NoteProgress.KNOWN_AT).toFloat() / NoteProgress.KNOWN_AT

/**
 * The share of a key its color fills right now. With no [start] (the picker) it is [target] at once. With one
 * (the summary) it begins at [start] and, [RISE_DELAY_MS] after the key appears, moves to [target] over
 * [RISE_MS], so the child sees the note grow; the phone's own "remove animations" setting makes it a jump.
 */
@Composable
internal fun risingShare(target: Float, start: Float?): Float {
    if (start == null) return target
    val share = remember { Animatable(start) }
    LaunchedEffect(target) {
        if (share.value != target) {
            delay(RISE_DELAY_MS.milliseconds)
            share.animateTo(target, tween(RISE_MS))
        }
    }
    return share.value
}

private const val RISE_DELAY_MS = 400L
private const val RISE_MS = 900

/**
 * A key-sized box that draws [content], centered, only on one ground of the key: the filled part, the
 * lower [share] of the height, when [onFill], else the tint above it. Each box is the key's own size,
 * so the clip's edge is the fill's, whatever the size of the name inside.
 */
@Composable
private fun ClippedToGround(share: Float, onFill: Boolean, content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .drawWithContent {
                val edge = size.height * (1f - share)
                if (onFill) {
                    clipRect(top = edge) { this@drawWithContent.drawContent() }
                } else {
                    clipRect(bottom = edge) { this@drawWithContent.drawContent() }
                }
            },
    ) { content() }
}

/** The color of a key's name on [ground]: ink on a bright one, [text] (the theme's) on a dark one. */
internal fun labelOn(ground: Color, text: Color): Color = if (ground.luminance() > LIGHT_GROUND) InkOnFill else text

/** The smallest a word gets in the sideways page's 100 dp column (Pick, Sound): under the app's `WordFloor`, as the column is narrow. */
internal val ColumnWordFloor = 9.dp

/**
 * A note's key as the picker draws it: 44 x 50, the shadow under it, and how far a learned key's star and a grown
 * key's sparkle hang over its top. The summary draws the same key larger and counts with these.
 */
internal val NoteKeyWidth = 44.dp
internal val NoteKeyHeight = 50.dp
internal val NoteKeyDepth = 4.dp
internal val NoteKeyOverhang = 10.dp

/** A note's name on the picker's own key: what a key that is off shows, whatever its size on the page (after [NoteKeyHeight], which it reads). */
private val PickerLabelSize = NoteKeyHeight * LABEL_SHARE

/** A ground lighter than this takes ink; a darker one the theme's own text color. */
private const val LIGHT_GROUND = 0.2f

/**
 * One rounded settings row, the shape every phone uses for an on/off choice: a speaker
 * (muted while off) and the word at the start, a chunky switch at the end. The whole row
 * toggles and is the one accessible node.
 */
@Composable
private fun SoundSettingRow(soundOn: Boolean, onToggleSound: () -> Unit) {
    val colors = FluteTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(CircleShape)
            .background(colors.track)
            .border(OutlineWidth, colors.border, CircleShape)
            .toggleable(value = soundOn, role = Role.Switch, onValueChange = { onToggleSound() })
            .padding(start = 20.dp, end = 10.dp),
    ) {
        Emoji(if (soundOn) SPEAKER_EMOJI else MUTED_EMOJI, size = 22.dp)
        Text(
            text = stringResource(R.string.note_sound),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            modifier = Modifier
                .padding(start = 10.dp)
                .weight(1f),
        )
        SoundSwitch(soundOn = soundOn, size = DpSize(76.dp, 44.dp), knob = 32.dp, inset = 4.dp)
    }
}

/**
 * The sound setting for the column of a phone on its side: the speaker and the word over a chunky
 * switch, in a tile as wide as the column. Like [SoundSettingRow] the whole tile toggles and is the
 * one accessible node.
 */
@Composable
internal fun SoundTile(soundOn: Boolean, onToggleSound: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val shape = RoundedCornerShape(28.dp)
    // In dp: a floor in sp doubles with the text, and at the largest size "Sound" then has no room beside the speaker in the 100 dp column.
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(shape)
            .background(colors.track)
            .border(OutlineWidth, colors.border, shape)
            .toggleable(value = soundOn, role = Role.Switch, onValueChange = { onToggleSound() })
            .padding(horizontal = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Emoji(if (soundOn) SPEAKER_EMOJI else MUTED_EMOJI, size = 20.dp)
            Text(
                text = stringResource(R.string.note_sound),
                style = MaterialTheme.typography.titleMedium.copy(lineHeight = 1.25.em),
                maxLines = 1,
                autoSize = shrinkTo(ColumnWordFloor, 19.sp),
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        SoundSwitch(soundOn = soundOn, size = DpSize(58.dp, 32.dp), knob = 22.dp, inset = 2.dp)
    }
}

/** The chunky on/off switch of both sound settings: green with the knob at the end while on. */
@Composable
private fun SoundSwitch(soundOn: Boolean, size: DpSize, knob: Dp, inset: Dp) {
    val colors = FluteTheme.colors
    Box(
        contentAlignment = if (soundOn) Alignment.CenterEnd else Alignment.CenterStart,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (soundOn) Go else colors.raised)
            .border(OutlineWidth, colors.outline, CircleShape)
            .padding(horizontal = inset),
    ) {
        Box(
            Modifier
                .size(knob)
                .clip(CircleShape)
                .background(colors.card)
                .border(OutlineWidth, colors.outline, CircleShape),
        )
    }
}

private const val MUTED_EMOJI = "🔇" // speaker, muted

/** The balloon a key wears once its note flew a balloon for a full bar in Hold. */
internal const val BALLOON_EMOJI = "\uD83C\uDF88" // balloon
