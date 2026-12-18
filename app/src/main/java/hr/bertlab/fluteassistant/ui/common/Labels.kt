// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.notes.HoldLine
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling
import hr.bertlab.fluteassistant.domain.tuner.TunerMode
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.NoteLetterColors

/*
 * Display names live in string resources so the app can be localised (English by default; Croatian,
 * German, Spanish, Italian and French in values-hr, -de, -es, -it, -fr); the domain enums stay language-free.
 */

@StringRes
fun TunerMode.labelRes(): Int = when (this) {
    TunerMode.IDENTIFY -> R.string.mode_identify
    TunerMode.TARGET -> R.string.mode_target
}

/** The words of Hold's one line ([HoldLine]): its own three, the round's cheer, and the advice the tuner and Listen to me use. */
@StringRes
fun holdLineRes(line: HoldLine): Int = when (line) {
    HoldLine.PLAY -> R.string.hold_play
    HoldLine.BREATHE -> R.string.hold_breathe
    HoldLine.STEADY -> R.string.hold_steady
    HoldLine.DONE -> R.string.notes_correct
    HoldLine.TOO_SHORT -> R.string.advice_hold_longer
    HoldLine.OUT_OF_AIR -> R.string.advice_out_of_air
    HoldLine.GENTLER_AIR -> R.string.advice_gentler_air
    HoldLine.FASTER_AIR -> R.string.advice_faster_air
    HoldLine.CHECK_FINGERS -> R.string.advice_check_fingers
    HoldLine.COME_CLOSER -> R.string.advice_come_closer
    HoldLine.CLEAR_NOTE -> R.string.advice_clear_note
}

/** The game's word, on its tile of the notes tab's grid; the emoji is in the string itself, so the tile draws none of its own. */
@StringRes
fun NotesGame.labelRes(): Int = when (this) {
    NotesGame.FIND -> R.string.find_note
    NotesGame.HEAR -> R.string.hear_game
    NotesGame.HOLD -> R.string.hold_game
    NotesGame.SCALES -> R.string.scales_game
}

/** The animal's name, for a screen reader: the speed is never read as a number. */
@StringRes
fun TempoBand.labelRes(): Int = when (this) {
    TempoBand.SNAIL -> R.string.band_snail
    TempoBand.TURTLE -> R.string.band_turtle
    TempoBand.DUCK -> R.string.band_duck
    TempoBand.RABBIT -> R.string.band_rabbit
    TempoBand.CHEETAH -> R.string.band_cheetah
}

/** The refused file's words (the first screen's words row; the shelf's line from stage 2 until 2026-12-10) for an opened file that is not taken. */
@StringRes
fun Refusal.labelRes(): Int = when (this) {
    Refusal.NOT_A_TUNE -> R.string.flute_file_not_a_tune
    Refusal.NOT_WRITTEN_YET -> R.string.flute_file_not_written
    Refusal.OFF_THE_FLUTE -> R.string.flute_file_off_the_flute
    Refusal.TOO_LONG -> R.string.flute_file_too_long
}

/** The advice line's words, or null when there is nothing to say. */
@StringRes
fun TunerAdvice.labelRes(): Int? = when (this) {
    TunerAdvice.NONE -> null
    TunerAdvice.COME_CLOSER -> R.string.advice_come_closer
    TunerAdvice.CLEAR_NOTE -> R.string.advice_clear_note
    TunerAdvice.ROLL_OUT -> R.string.advice_roll_out
    TunerAdvice.ROLL_IN -> R.string.advice_roll_in
    TunerAdvice.FASTER_AIR -> R.string.advice_faster_air
    TunerAdvice.GENTLER_AIR -> R.string.advice_gentler_air
    TunerAdvice.CHECK_FINGERS -> R.string.advice_check_fingers
    TunerAdvice.HOLD_LONGER -> R.string.advice_hold_longer
    TunerAdvice.OUT_OF_AIR -> R.string.advice_out_of_air
    TunerAdvice.TOO_HIGH -> R.string.too_high
    TunerAdvice.TOO_LOW -> R.string.too_low
    TunerAdvice.TOO_LONG -> R.string.advice_too_long
    TunerAdvice.JOIN -> R.string.advice_join
    TunerAdvice.WAIT_FOR_TICK -> R.string.advice_wait_for_tick
    TunerAdvice.SOONER -> R.string.advice_sooner
    TunerAdvice.HEAD_JOINT_IN -> R.string.advice_head_joint_in
    TunerAdvice.HEAD_JOINT_OUT -> R.string.advice_head_joint_out
}

/**
 * Note name with octave for a MIDI number in the user's language. English uses scientific
 * pitch notation ("B♭4", middle C is C4; the black notes spelled as [NoteSpelling] writes them). Croatian and German use
 * the German names (H for B, B for B flat) and the octave names their music schools teach: middle C starts the one-lined
 * octave "c1", then "c2", "c3"; below it the small octave is lowercase with no number ("h"),
 * the great octave uppercase ("C") and the contra octave "C1". Spanish, Italian and French use fixed do (Do Re Mi Fa Sol
 * La Si, French Ré) and Franco-Belgian octaves: middle C is "Do3", the figure one less than English's (since 2026-12-17).
 */
fun noteLabel(resources: Resources, midi: Int): String =
    noteLabelParts(resources, midi).let { (name, octave) -> name + octave }

@Composable
@ReadOnlyComposable
fun noteLabel(midi: Int): String = noteLabel(LocalResources.current, midi)

/**
 * A note's name with no octave, in the user's language: "C♯" and "B", or "Cis" and "H" (the Fingers tab's keys,
 * since 2026-11-17). [pitchClass] is a sound, taken modulo 12: it is named as the app's one spelling writes it
 * ([Pitch.of]: C♯ E♭ F♯ G♯ B♭), from the same names a written note takes (the [Pitch] overload below), so there is one
 * table of names and not a second one of twelve to keep in step with it.
 */
fun noteName(resources: Resources, pitchClass: Int): String = noteName(resources, Pitch.of(NoteSpelling.pitchClassOf(pitchClass)))

@Composable
@ReadOnlyComposable
fun noteName(pitchClass: Int): String = noteName(LocalResources.current, pitchClass)

/**
 * [noteLabel] split into the name and the octave figure ("B♭" and "4", "c" and "1", "h" and
 * ""), so the screens can raise the figure: the label reads "B♭⁴" or "c¹" on screen while
 * assistive technology still hears [noteLabel].
 */
fun noteLabelParts(resources: Resources, midi: Int): Pair<String, String> =
    octaveParts(resources, noteName(resources, midi), midi.floorDiv(12) - 1) // scientific: C4 = 60

/** How a language numbers octaves (`R.integer.note_octave_system`, since 2026-12-17; a bool for Helmholtz before). */
private enum class OctaveSystem { SCIENTIFIC, HELMHOLTZ, FRANCO_BELGIAN }

/**
 * [name] in its [octave] (scientific: middle C's is 4), the figure apart: "B♭" and "4", Croatian or German "b" and "1",
 * Spanish, Italian or French "Si♭" and "3". Franco-Belgian has no octave 0: below Do1 comes Do−1, so A0 is La−2.
 */
private fun octaveParts(resources: Resources, name: String, octave: Int): Pair<String, String> =
    when (OctaveSystem.entries[resources.getInteger(R.integer.note_octave_system)]) {
        OctaveSystem.SCIENTIFIC -> name to octave.toString()
        OctaveSystem.HELMHOLTZ -> when {
            octave >= 4 -> name.lowercase() to (octave - 3).toString()
            octave == 3 -> name.lowercase() to ""
            octave == 2 -> name to ""
            else -> name to (2 - octave).toString()
        }
        OctaveSystem.FRANCO_BELGIAN -> {
            val figure = if (octave >= 2) octave - 1 else octave - 2
            name to (if (figure < 0) "\u2212${-figure}" else figure.toString())
        }
    }

/**
 * A written note's name with no octave, as written (since 2026-12-02, spec `2026-12-02-file-spelling-reading-design.md`):
 * a note from a file keeps its own spelling, so D♯ is "D♯" ("Dis"), not E♭. For the app's own notes it is [noteName]'s.
 * The tuner, the games, the Fingers tab and the keys name a sound and keep the MIDI number's [noteName].
 */
fun noteName(resources: Resources, pitch: Pitch): String {
    val names = when (pitch.alter) {
        1 -> R.array.note_names_sharp
        -1 -> R.array.note_names_flat
        else -> R.array.note_names_natural // a double sign is never in a tune (OpenedFile refuses it)
    }
    return resources.getStringArray(names)[pitch.letter.ordinal]
}

/** [noteLabelParts] for a written note: its own name and its written octave, so B♯4 is "B♯4" ("his1"), not C5. */
fun noteLabelParts(resources: Resources, pitch: Pitch): Pair<String, String> =
    octaveParts(resources, noteName(resources, pitch), pitch.octave)

/** [noteLabel] for a written note: "D♯5", "dis2". */
fun noteLabel(resources: Resources, pitch: Pitch): String =
    noteLabelParts(resources, pitch).let { (name, octave) -> name + octave }

@Composable
@ReadOnlyComposable
fun noteLabel(pitch: Pitch): String = noteLabel(LocalResources.current, pitch)

/** [noteText] for a written note: its own name, its written octave raised. */
@Composable
@ReadOnlyComposable
fun noteText(pitch: Pitch): AnnotatedString = noteText(LocalResources.current, pitch)

/** [noteText] for a written note named from [resources]: what a canvas measures to draw it (the piano's writing stage). */
fun noteText(resources: Resources, pitch: Pitch): AnnotatedString = labelText(noteLabelParts(resources, pitch), resources)

/** A written note's colour: its letter's, the letter it is written on (D♯ is D's, A♭ is A's). */
fun noteColor(pitch: Pitch): Color = NoteLetterColors[pitch.letter.ordinal]

/**
 * The words of [format], a string with one `%1$s` where a note goes ("Get ready: %1$s", "Start on %1$s"), with the written note
 * [pitch] there as [noteText] makes it, its octave figure raised: the flute's "Get ready" and the scales game's lines say a note
 * so. A screen reader and a test read it as the plain words ([AnnotatedString.text]).
 */
@Composable
fun noteInWords(@StringRes format: Int, pitch: Pitch): AnnotatedString {
    val around = LocalResources.current.getString(format).split(NOTE_PLACE, limit = 2)
    val note = noteText(pitch)
    return buildAnnotatedString {
        append(around[0])
        append(note)
        append(around.getOrElse(1) { "" })
    }
}

/** Where the note goes in a string for [noteInWords], read unformatted. */
private const val NOTE_PLACE = "%1\$s"

/**
 * [noteLabelParts] as display text: the octave figure small and raised, as every canvas board
 * draws it (`<sup style="font-size: 0.48em; margin-left: 1px">`): 0.48 of the letter's size,
 * its baseline raised about a third of the letter's size as a browser raises a `sup` (so its top
 * meets the top of the letter), and a hair of space before it. Matched to the canvas on
 * 2026-11-02 at the user's request; before, it sat higher (0.55) and touched the letter.
 */
@Composable
@ReadOnlyComposable
fun noteText(midi: Int): AnnotatedString = LocalResources.current.let { labelText(noteLabelParts(it, midi), it) }

/** A name and its octave figure as display text, the figure small and raised ([noteText]), the gap before it [octaveGap] of [resources]. */
private fun labelText(parts: Pair<String, String>, resources: Resources): AnnotatedString {
    val (name, octave) = parts
    return buildAnnotatedString {
        if (octave.isEmpty()) {
            append(name)
            return@buildAnnotatedString
        }
        append(name.dropLast(1))
        // Letter spacing is shared either side of a glyph, so this leaves 1 dp after the letter at any size: the sup's 1 px.
        withStyle(SpanStyle(letterSpacing = octaveGap(resources))) { append(name.last()) }
        withStyle(SpanStyle(fontSize = OCTAVE_SIZE, baselineShift = BaselineShift(OCTAVE_RISE))) { append(octave) }
    }
}

private val OCTAVE_SIZE = 0.48.em

/**
 * The letter spacing before the octave figure: 2 dp whatever the phone's text size, which is 2 sp at the normal size (since 2026-12-17,
 * four more languages: at 2 sp it doubled at twice the text, also in a name sized in dp, and "Sol³" read "So l³").
 */
private fun octaveGap(resources: Resources) = (OCTAVE_GAP_DP / resources.configuration.fontScale).sp

private const val OCTAVE_GAP_DP = 2f

/** How far the octave figure's baseline rises, as a share of the letter's size: a browser's `sup`. */
private const val OCTAVE_RISE = 0.36f

/**
 * The colour of a note's letter ([NoteLetterColors]), the letter it is written on ([NoteSpelling]):
 * C♯ red like C, E♭ gold like E, B♭ pink like B (since 2026-11-16; before, D♯ and A♯ took D's and A's).
 */
fun noteColor(midi: Int): Color = NoteLetterColors[NoteSpelling.letterOf(midi)]

/**
 * The pale tint of a note's letter (`FluteColors.noteTints`, candy since 2026-12-01): a quiet ground in the light theme
 * and in the dark one. A key of the sticker book is this until the note is learned, and the Pick button's bead of a
 * letter that is not yet.
 */
@Composable
fun noteTint(midi: Int): Color = FluteTheme.colors.noteTints[NoteSpelling.letterOf(midi)]

/**
 * [noteTint] for a letter's colour already in hand ([NoteLetterColors]); a colour that is no letter's gets the mix
 * the tints were until 2026-12-01, [TINT_SHARE] of it over the card.
 */
@Composable
fun tintOf(color: Color): Color {
    val letter = NoteLetterColors.indexOf(color)
    return if (letter >= 0) FluteTheme.colors.noteTints[letter] else lerp(FluteTheme.colors.card, color, TINT_SHARE)
}

private const val TINT_SHARE = 0.3f


