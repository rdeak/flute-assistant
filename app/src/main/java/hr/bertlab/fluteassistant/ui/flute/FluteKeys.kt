// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.KeyRange
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.PianoKeys
import hr.bertlab.fluteassistant.domain.edit.Sticker
import hr.bertlab.fluteassistant.domain.edit.StickerGroup
import hr.bertlab.fluteassistant.domain.flute.FluteNotes
import hr.bertlab.fluteassistant.ui.common.ChunkyKey
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.KeyDepth
import hr.bertlab.fluteassistant.ui.common.KeyGap
import hr.bertlab.fluteassistant.ui.common.KeyName
import hr.bertlab.fluteassistant.ui.common.SharpFlatKey
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.TapKey
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.chunky
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.noteLabelParts
import hr.bertlab.fluteassistant.ui.common.noteText
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.common.tourTarget
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private val KeyRowGap = SidewaysGeometry.KEY_ROW_GAPS.dp

/**
 * The octave pills over the letters (since 2026-11-18): a pill ([WritingKeysGeometry.Sizes.pill] tall, 48 upright since
 * 2026-12-11 and 40 on its side; 40 from 2026-11-19 and 32 for a day before: the user, "very hard to read"), its shadow, and
 * the room under it that is still its touch area. Its name is 22 dp at every height, round at both ends.
 */
private val PillDepth = WritingKeysGeometry.PILL_DEPTH.dp
private val UnderPills = WritingKeysGeometry.UNDER_PILLS.dp
private val PillGap = 8.dp
private val PillShape = RoundedCornerShape(50)
private val PillNameSize = 22.dp

/** The least a pill's name shrinks to, in dp, on the narrowest keys' column at the largest text. */
private val PillNameFloor = 10.dp

/**
 * The keys' height upright when the screen is too short to give them more: the pills and two rows at their least (three rows
 * until 2026-11-18), [WritingKeysGeometry.leastHeight].
 */
val FluteKeysMinHeight: Dp = WritingKeysGeometry.leastHeight.dp

/** Seven letter keys a row. */
private const val KeysPerRow = 7

/** The breath, rest and erase emoji, in dp so a large font scale cannot push the breath emoji out of a tool key. */
private val ToolEmojiSize = 24.dp

/** The ⌒ key's picture: the staff's own slur ([slurPath]), from (2, 3) to (28, 3) dp in a box this size. */
private val JoinPictureWidth = 30.dp
private val JoinPictureHeight = 16.dp
private val JoinPicture by lazy { slurPath(StaffGeometry.slurCurve(1f, 3f - StaffGeometry.SLUR_END_DROP, 29f, 3f - StaffGeometry.SLUR_END_DROP, emptyList())) }

private const val SPONGE_EMOJI = "\uD83E\uDDFD" // sponge

/** After this long held, the erase key starts repeating, then every [EraseRepeatMs]: a phone keyboard's backspace. */
private const val EraseRepeatDelayMs = 400L
private const val EraseRepeatMs = 120L

/**
 * The keys as the child writes with them, on the writing screen upright and on its side: the octave pills, the letters and
 * the tools, for the part [FluteUiState.writing] says, the sticker key's face when it is open, at [sizes] ([WritingKeysGeometry]).
 */
@Composable
internal fun WritingKeys(state: FluteUiState, actions: FluteActions, modifier: Modifier, sizes: WritingKeysGeometry.Sizes, keyGap: Dp) {
    FluteKeys(
        octave = state.keysOctave,
        signWaiting = state.signWaiting,
        litLetter = state.litLetter,
        restLit = state.restLit,
        eraseEnabled = state.eraseEnabled,
        eraseChosen = state.eraseChosen,
        eraseBeforeCaret = state.eraseBeforeCaret,
        joinWaiting = state.joinWaiting,
        joinEnabled = state.canJoin,
        actions = actions,
        sizes = sizes,
        modifier = modifier,
        keyGap = keyGap,
        piano = state.writing == Part.PIANO,
        stickersOpen = state.stickersOpen,
        stickerGroup = state.stickerGroup,
        stickerKeyOn = state.stickerKeyOn,
        stickersOff = state.stickersOff,
    )
}

/**
 * The flute's keys (since 2026-11-18; spec `2026-11-18-flute-every-octave-design.md`, Revision 3): the four octaves as
 * pills ([OctavePills]: c¹–h¹, c²–h², c³–h³, c⁴), the chosen one ([octave]) in the chosen color (`FluteColors.chosen`, since 2026-12-01; yellow before); under them the seven letter keys, C to B, each in its
 * letter's color and named for the note it writes in that octave ([FluteNotes.inOctave]: c¹, d³; its black note while
 * [signWaiting]; off, a gray key, where it writes none: D and A then, and all of octave 4 but c⁴); and under those the tools in
 * three groups, by what they do (since 2026-12-11, the redesign's stage 4; in the letters' columns 1 2 3, 4 5 and 7 before):
 * ♯♭ ([SharpFlatKey], [FluteActions.onSign]), ⌒ (down while [joinWaiting], off unless [joinEnabled]) and the sticker key
 * ([StickerKey], since 2026-12-09: down while [stickersOpen], off unless [stickerKeyOn]), which change a note; 💤 (held like
 * a note key, sunk while [restLit]) and 😮‍💨, a pause; and 🧽 alone at the right end (repeating while held, off unless
 * [eraseEnabled]; while [eraseChosen], a step chosen on the staff, it erases that one step once, since 2026-11-24). The key of [litLetter] sinks onto its shadow inside a yellow ring.
 *
 * While [stickersOpen] the keys show the sticker key's second face (spec `2026-12-09-flute-marks-and-dynamics-design.md`,
 * "The keys"): the first two pills are the groups, "On a note" and "Loud and soft" ([stickerGroup] chosen), and the letter
 * keys from C the group's stickers ([StickerFaceKey]; a gray key for one in [stickersOff], which would write nothing), the
 * other places spaces. No key moves: the tools stay as they are.
 *
 * A finger down on a letter calls [FluteActions.onKeyPressed] with the letter (0 = C to 6 = B) at once, and the finger
 * lifting, or sliding off, calls [FluteActions.onKeyReleased]; sliding onto another key does not press it, so every note
 * in the tune is a deliberate tap. A screen reader activates a key through [FluteActions.onKeyActivated]. A pill calls
 * [FluteActions.onOctave] as the finger goes down.
 *
 * With [piano] (🎹 chosen on the instrument tabs, since stage 2 of the piano, spec `2026-12-08-flute-piano-design.md`, "The keys while
 * 🎹 is chosen") the same keys write the piano: its four octaves on the pills, C2–B2 to C5–B5 ([PianoKeys.octaves]), the
 * letters named for the piano's notes ([PianoKeys.inOctave]), and in the tools' row only ♯♭, 💤 and 🧽, each where it
 * stands for the flute, the places of ⌒, the sticker key and 😮‍💨 left empty: a piano has no breath, a slur would change
 * nothing it plays, and it takes no sticker. Every key stands where it stands for the flute.
 *
 * The rows' heights are [sizes]' ([WritingKeysGeometry]: upright the pills 48, the letters what the writing screen leaves and
 * the tools a key's 58, on a tablet up to 72; the same rule on its side since stage 5, in the column beside the card), and the pills and the two
 * rows sit centered in the height they are given. A letter key's width is a seventh of the width given, less [keyGap] between
 * each two keys; the tools' row is the letters' row's width, each tool [WritingKeysGeometry.toolWidth] of it (at most
 * [WritingKeysGeometry.Sizes.toolMaxWidth]), [keyGap] apart inside a group and the groups spread to the row's ends. When each key came and where it stood before is in `DESIGN.md`, "The keys" and "Octaves".
 */
@Composable
internal fun FluteKeys(
    octave: Int,
    signWaiting: Boolean,
    litLetter: Int?,
    restLit: Boolean,
    eraseEnabled: Boolean,
    eraseChosen: Boolean,
    eraseBeforeCaret: Boolean,
    joinWaiting: Boolean,
    joinEnabled: Boolean,
    actions: FluteActions,
    sizes: WritingKeysGeometry.Sizes,
    modifier: Modifier = Modifier,
    keyGap: Dp = KeyGap,
    piano: Boolean = false,
    stickersOpen: Boolean = false,
    stickerGroup: StickerGroup = StickerGroup.NOTE,
    stickerKeyOn: Boolean = false,
    stickersOff: Set<Sticker> = emptySet(),
) {
    val groupLabel = stringResource(R.string.flute_keys)
    val range: KeyRange = if (piano) PianoKeys else FluteNotes // whose notes the letters and the pills name
    BoxWithConstraints(modifier = modifier) {
        // One key's width, in whole pixels: seven keys that each rounded up ran 4 px over the row on a 420 dpi phone, so
        // the rows are measured in pixels and centered. The tools' row is the letters' row's width, so ♯♭ starts under C and
        // 🧽 ends under B, and a tool's width is whole pixels too, floored, so the groups' gaps only grow.
        val density = LocalDensity.current
        val gapPx = with(density) { keyGap.roundToPx() }
        val keyPx = (constraints.maxWidth - gapPx * (KeysPerRow - 1)) / KeysPerRow
        val rowPx = keyPx * KeysPerRow + gapPx * (KeysPerRow - 1)
        val keyWidth = with(density) { keyPx.toDp() }
        val rowWidth = with(density) { rowPx.toDp() }
        val toolWidth = with(density) {
            WritingKeysGeometry.toolWidth(rowPx.toDp().value, gapPx.toDp().value, sizes.toolMaxWidth).dp.toPx().toInt().toDp()
        }
        val key = Modifier.width(keyWidth).fillMaxHeight() // every letter key: one column wide, as tall as its row
        val tool = Modifier.width(toolWidth).fillMaxHeight()
        fun row(height: Float) = Modifier
            .width(rowWidth)
            .height(height.dp + KeyDepth)
            .padding(bottom = KeyDepth)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = groupLabel },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val pillsWidth = Modifier.width(rowWidth)
            val pill = sizes.pill.dp
            if (stickersOpen) {
                GroupPills(stickerGroup, actions.onStickerGroup, pill, pillsWidth)
            } else {
                OctavePills(octave, actions.onOctave, range, pill, pillsWidth)
            }
            Row(
                Modifier.tourTarget(TourTarget.FLUTE_KEYS.takeUnless { stickersOpen }).then(row(sizes.letter)),
                horizontalArrangement = Arrangement.spacedBy(keyGap, Alignment.CenterHorizontally),
            ) {
                // The face's stickers stand in the letters' places, the group's in order from C; the rest are spaces.
                val stickers = Sticker.entries.filter { it.group == stickerGroup }
                for (letter in 0 until KeysPerRow) {
                    if (stickersOpen) {
                        val sticker = stickers.getOrNull(letter)
                        if (sticker == null) Spacer(key) else StickerFaceKey(sticker, sticker in stickersOff, actions.onSticker, key)
                        continue
                    }
                    FluteKey(
                        letter = letter,
                        note = range.inOctave(letter, signWaiting, octave),
                        white = range.whiteIn(letter, octave),
                        lit = letter == litLetter,
                        onPress = actions.onKeyPressed,
                        onRelease = actions.onKeyReleased,
                        onActivate = actions.onKeyActivated,
                        modifier = key.tourTarget(TourTarget.KEY_G.takeIf { letter == TOUR_KEY }),
                    )
                }
            }
            Spacer(Modifier.height(KeyRowGap))
            // The tools in three groups, spread to the row's ends (the redesign's call 7): what changes a note, a pause, and
            // the sponge. Under 🎹 the flute's own tools leave spaces, so ♯♭, 💤 and 🧽 stand where they stand for the flute.
            Row(row(sizes.tool), horizontalArrangement = Arrangement.SpaceBetween) {
                val group = Arrangement.spacedBy(keyGap)
                Row(horizontalArrangement = group) {
                    SharpFlatKey(waiting = signWaiting, onSign = actions.onSign, modifier = tool)
                    if (piano) Spacer(tool) else JoinKey(waiting = joinWaiting, enabled = joinEnabled, onJoin = actions.onJoin, modifier = tool)
                    if (piano) Spacer(tool) else StickerKey(open = stickersOpen, enabled = stickerKeyOn, onStickers = actions.onStickers, modifier = tool)
                }
                Row(horizontalArrangement = group) {
                    RestKey(
                        lit = restLit,
                        onPress = actions.onRestPressed,
                        onRelease = actions.onRestReleased,
                        onActivate = actions.onRestActivated,
                        modifier = tool,
                    )
                    if (piano) Spacer(tool) else BreathKey(onBreath = actions.onBreath, modifier = tool)
                }
                // The sponge's hold is the part's: a toggle under a held sponge ends its repeat, which would go on into
                // the other part's line (the review of stage 2 of the piano).
                key(piano) {
                    val part = if (piano) Part.PIANO else Part.FLUTE
                    EraseKey(enabled = eraseEnabled, chosen = eraseChosen, beforeCaret = eraseBeforeCaret, onErase = { actions.onEraseLast(part) }, modifier = tool)
                }
            }
        }
    }
}

/**
 * The four octaves as pills over the letter keys (since 2026-11-18): each names the notes its octave holds, c¹–h¹,
 * c²–h², c³–h³ and c⁴ alone (the user: "replace 1, 2, 3, 4 labels with c1-h1, c2-h2, c3-h3, and c4"; C4–B4 to C7 in
 * English), the chosen one ([octave]) in the chosen color and down. A pill acts as the finger goes down ([onOctave]); its touch area
 * takes the room under it. A screen reader hears "Octave" and the octave's figure, so the pill of c⁴ and the key c⁴
 * are not one name. With [piano], the piano's four (since stage 2 of the piano): C2–B2 to C5–B5, in Croatian C–H, c–h,
 * c¹–h¹ and c²–h², where the first two have no figure and are heard as "Velika oktava" and "Mala oktava".
 */
@Composable
private fun OctavePills(octave: Int, onOctave: (Int) -> Unit, range: KeyRange, pill: Dp, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    Row(modifier = modifier.height(pill + PillDepth + UnderPills), horizontalArrangement = Arrangement.spacedBy(PillGap)) {
        for (each in range.octaves) {
            val low = range.whiteIn(0, each)
            // The highest white note the keys have in that octave: h, or c itself in the flute's top one.
            val high = (KeysPerRow - 1 downTo 0).firstNotNullOf { range.inOctave(it, signed = false, octave = each) }
            val lowName = noteText(low)
            val highName = noteText(high)
            val name = if (high == low) lowName else buildAnnotatedString {
                append(lowName)
                append("–")
                append(highName)
            }
            val figure = noteLabelParts(resources, low).second
            val label = when {
                figure.isNotEmpty() -> resources.getString(R.string.flute_octave, figure)
                each == 2 -> resources.getString(R.string.flute_octave_great) // C–H in Croatian: no figure
                else -> resources.getString(R.string.flute_octave_small) // c–h
            }
            KeyPill(label, chosen = each == octave, onTap = { onOctave(each) }, pill = pill, modifier = Modifier.weight(1f).fillMaxHeight()) { ink ->
                Text(
                    name,
                    style = MaterialTheme.typography.titleLarge,
                    color = ink,
                    maxLines = 1,
                    autoSize = shrinkTo(PillNameFloor, PillNameSize.asTextSize()),
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        }
    }
}

/**
 * The sticker face's two group pills (since 2026-12-09) in the first two octave pills' places, the shown group ([group])
 * chosen and down as an octave's pill; the other two places are spaces. A pill acts as the finger goes down
 * ([onGroup]); a screen reader hears its group's name.
 */
@Composable
private fun GroupPills(group: StickerGroup, onGroup: (StickerGroup) -> Unit, pill: Dp, modifier: Modifier = Modifier) {
    Row(modifier = modifier.height(pill + PillDepth + UnderPills), horizontalArrangement = Arrangement.spacedBy(PillGap)) {
        for (each in StickerGroup.entries) {
            KeyPill(stringResource(groupWord(each)), chosen = each == group, onTap = { onGroup(each) }, pill = pill, modifier = Modifier.weight(1f).fillMaxHeight()) { ink ->
                StickerGroupPicture(each, ink)
            }
        }
        repeat(FluteNotes.octaves.count() - StickerGroup.entries.size) { Spacer(Modifier.weight(1f)) }
    }
}

/**
 * One pill over the letter keys, [pill] tall: a button a screen reader hears as [label] ("Octave 5", "On a note"), selected
 * while [chosen], showing [content] in the ink its fill takes.
 */
@Composable
private fun KeyPill(label: String, chosen: Boolean, onTap: () -> Unit, pill: Dp, modifier: Modifier = Modifier, content: @Composable (ink: Color) -> Unit) {
    val colors = FluteTheme.colors
    val currentOnTap by rememberUpdatedState(onTap)
    Box(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = label
                if (chosen) selected = true
                onClick {
                    currentOnTap()
                    true
                }
            }
            .pointerInput(Unit) { detectTapGestures(onPress = { currentOnTap() }) },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(pill)
                .chunky(PillShape, if (chosen) colors.chosen else colors.raised, colors.outline, PillDepth, pressed = chosen),
        ) {
            content(if (chosen) InkOnFill else colors.text)
        }
    }
}

/** The rest key: a plain key with 💤, held like a note key, the rest growing while it is down. */
@Composable
private fun RestKey(
    lit: Boolean,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ToolKey(
        label = stringResource(R.string.flute_rest),
        pressed = lit,
        onActivate = onActivate,
        modifier = modifier.heldGesture(Unit, onDown = onPress, onUp = onRelease),
    ) { ToolEmoji(SLEEP_EMOJI) }
}

/**
 * The join key (since 2026-11-16): a plain key with the slur it draws, the staff's own crescent. A finger going down
 * joins the next note to the step before the caret (the last one, with the caret at the end), or cancels a join waiting
 * ([FluteActions.onJoin]); while one waits the key stays down in its yellow ring and a screen reader hears it selected.
 * Off (a gray key) and inert with nothing to join from.
 */
@Composable
private fun JoinKey(waiting: Boolean, enabled: Boolean, onJoin: () -> Unit, modifier: Modifier = Modifier) {
    val ink = FluteTheme.colors.text
    TapKey(stringResource(R.string.flute_join), down = waiting, onTap = onJoin, modifier = modifier, enabled = enabled) {
        Canvas(Modifier.size(JoinPictureWidth, JoinPictureHeight)) {
            scale(density, pivot = Offset.Zero) {
                drawPath(JoinPicture, ink)
                drawPath(JoinPicture, ink, style = Stroke(1.5f, join = StrokeJoin.Round))
            }
        }
    }
}

/** The breath key: a plain key with 😮‍💨 that marks a breath as the finger goes down and sinks while it stays. */
@Composable
private fun BreathKey(onBreath: () -> Unit, modifier: Modifier = Modifier) {
    var pressed by remember { mutableStateOf(false) }
    ToolKey(
        label = stringResource(R.string.flute_breath),
        pressed = pressed,
        onActivate = onBreath,
        modifier = modifier.heldGesture(
            Unit,
            onDown = {
                pressed = true
                onBreath()
            },
            onUp = { pressed = false },
        ),
    ) { ToolEmoji(BREATH_EMOJI) }
}

/**
 * The erase key: a plain key with a sponge that erases the step before the caret (the last step, with the caret at the end;
 * since 2026-12-12) as the finger goes down and keeps erasing backwards while it stays, to the line's start; it sinks while
 * held, like the breath key. With the caret before the end ([beforeCaret]) it says "Erase the note before where the next
 * note goes", else "Erase the last note" (the stage gate's review of 2026-12-13). Off (a gray key) and inert while
 * [enabled] is false; the gesture is attached only while it is enabled, so a hold that reaches the start or empties the
 * tune stops repeating and lets the key up at once. While a step is [chosen] on the staff (since 2026-11-24) it is "Erase
 * the chosen note", and a press that starts then erases that step once and does not repeat on into the end of the tune.
 * [onErase] answers whether the hold may go on: false when the press only dropped what waited (⌒, ♯♭ or the sticker
 * face, since 2026-12-10) or erased nothing (since 2026-12-13), and the hold stops there, at its first press or at a
 * repeat, so the next press is the one that erases.
 */
@Composable
private fun EraseKey(enabled: Boolean, chosen: Boolean, beforeCaret: Boolean, onErase: () -> Boolean, modifier: Modifier = Modifier) {
    val label = stringResource(
        when {
            chosen -> R.string.flute_erase_chosen
            beforeCaret -> R.string.flute_erase_before_caret
            else -> R.string.flute_erase
        },
    )
    val scope = rememberCoroutineScope()
    val currentOnErase by rememberUpdatedState(onErase)
    val currentChosen by rememberUpdatedState(chosen)
    var pressed by remember { mutableStateOf(false) }
    ToolKey(
        label = label,
        pressed = pressed,
        onActivate = { val _ = currentOnErase() },
        enabled = enabled,
        modifier = modifier.then(
            if (enabled) {
                Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            val once = currentChosen // decided as the finger goes down
                            val goesOn = currentOnErase()
                            val repeat = if (once || !goesOn) null else scope.launch {
                                delay(EraseRepeatDelayMs.milliseconds)
                                while (isActive && currentOnErase()) delay(EraseRepeatMs.milliseconds)
                            }
                            try {
                                tryAwaitRelease()
                            } finally {
                                pressed = false
                                repeat?.cancel()
                            }
                        },
                    )
                }
            } else {
                Modifier
            },
        ),
    ) { ToolEmoji(SPONGE_EMOJI) }
}

/**
 * A key held down: [onDown] as the finger goes down, and [onUp] when it lifts, when it slides off, and when the key
 * leaves the screen under it. That last one is why the release is in a `finally`: turning the phone takes the key off
 * the screen and cancels the gesture, with no up to come; the Activity lives on, so nothing else would end the note
 * (the view model ignores a key that is no longer the one held). The gesture is keyed on [key] alone and reads the
 * latest callbacks through state, so nothing that changes under a finger restarts it, which would let the key go.
 */
@Composable
private fun Modifier.heldGesture(key: Any?, onDown: () -> Unit, onUp: () -> Unit): Modifier {
    val currentOnDown by rememberUpdatedState(onDown)
    val currentOnUp by rememberUpdatedState(onUp)
    return pointerInput(key) {
        detectTapGestures(
            onPress = {
                currentOnDown()
                try {
                    tryAwaitRelease()
                } finally {
                    currentOnUp()
                }
            },
        )
    }
}

/**
 * A plain (not a note's color) key showing [content] (an emoji, [ToolEmoji]), named [label] for a screen reader; sunk
 * in a yellow ring while [pressed]; off (a gray key), and refusing [onActivate], while [enabled] is false ([ChunkyKey]).
 */
@Composable
private fun ToolKey(
    label: String,
    pressed: Boolean,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    ChunkyKey(label, FluteTheme.colors.raised, down = pressed, onActivate = onActivate, modifier = modifier, enabled = enabled, content = content)
}

/** A tool key's emoji, at the size every tool key shows its own. */
@Composable
private fun ToolEmoji(emoji: String) = Emoji(emoji, size = ToolEmojiSize)

/**
 * A letter key (since 2026-11-18), 0 = C to 6 = B, in its letter's color, named for the note it writes ([note]: c¹,
 * d³, or its black note while the ♯♭ key waits). Where it writes none (D and A while the sign waits, and all of octave
 * 4 but c⁴) it is off (a gray key, its name in the muted text), heard as disabled, and shows the name of its white note there ([white]: d⁴). It always reports
 * [letter], and its gesture is keyed on that alone: the name changes under a finger when a press spends the sign and
 * when a pill is tapped while the key is held, and neither may restart the gesture (whose `finally` would let the key
 * go). The view model ignores a press of a key that writes nothing.
 */
@Composable
private fun FluteKey(
    letter: Int,
    note: Int?,
    white: Int,
    lit: Boolean,
    onPress: (Int) -> Unit,
    onRelease: (Int) -> Unit,
    onActivate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    ChunkyKey(
        label = noteLabel(note ?: white),
        color = noteColor(white),
        down = lit,
        onActivate = { onActivate(letter) },
        enabled = note != null,
        offFadesContent = false, // only its name, which an off key shows in the muted text, whole
        modifier = modifier.heldGesture(letter, onDown = { onPress(letter) }, onUp = { onRelease(letter) }),
    ) {
        // A long name shrinks to fit on one line inside the outline: a signed one ("gis¹", "C♯⁴"), and since 2026-12-17 a letter's
        // in fixed do ("Sol³") and any at twice the text.
        KeyName(noteText(note ?: white), maxSize = 22.sp)
    }
}
