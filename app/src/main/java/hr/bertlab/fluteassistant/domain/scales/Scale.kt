// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.scales

import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch

/** Major, or one of the minor's three forms (the melodic one rising raised and falling as the natural). */
enum class Mode { MAJOR, NATURAL_MINOR, HARMONIC_MINOR, MELODIC_MINOR }

/** How far a scale climbs from its tonic: an octave, a twelfth (an octave and a fifth) or two octaves. */
enum class Span { OCTAVE, TWELFTH, TWO_OCTAVES }

/**
 * Every step of the scale, or only its tonic, third and fifth (an arpeggio); since 2026-12-03 also every semitone (a
 * chromatic scale, from [Scale.tonic]), a dominant seventh (in the key of [Scale.tonic], from its dominant a fourth below,
 * resolving to the tonic) and a diminished seventh (on [Scale.tonic]: E♭, the syllabus's, and roots spelled without a
 * double sign). The last three do not read [Scale.mode]; the sevenths go an octave or two, never a twelfth.
 */
enum class Shape { SCALE, ARPEGGIO, CHROMATIC, DOMINANT_SEVENTH, DIMINISHED_SEVENTH }

/** A scale or arpeggio as a flute pupil plays it: from [tonic] up its [span] and back down to the tonic. */
data class Scale(val tonic: Pitch, val mode: Mode, val span: Span, val shape: Shape)

/**
 * The written notes of a [Scale] (since 2026-12-02, spec `2026-12-02-library-scales-design.md`): up from the tonic and
 * back, the top note once. Every step is the next letter, so each note is spelled as a book spells it (D♯ in E minor's
 * harmonic form, A♭ in E♭ major), never by the app's one spelling for a sound (`Pitch.of`). Plain Kotlin.
 */
object ScaleNotes {
    fun of(scale: Scale): List<Pitch> = when (scale.shape) {
        Shape.SCALE, Shape.ARPEGGIO -> scaleOrArpeggio(scale)
        Shape.CHROMATIC -> chromatic(scale)
        Shape.DOMINANT_SEVENTH -> dominantSeventh(scale)
        Shape.DIMINISHED_SEVENTH -> diminishedSeventh(scale)
    }

    /** The key signature the file is written under: the scale's, the dominant seventh's key, or none (chromatic, diminished). */
    fun keyFor(scale: Scale): KeySignature = when (scale.shape) {
        Shape.SCALE, Shape.ARPEGGIO -> keyOf(scale.tonic, scale.mode)
        Shape.DOMINANT_SEVENTH -> keyOf(scale.tonic, Mode.MAJOR)
        Shape.CHROMATIC, Shape.DIMINISHED_SEVENTH -> KeySignature.NONE
    }

    private fun scaleOrArpeggio(scale: Scale): List<Pitch> {
        val top = when (scale.span) {
            Span.OCTAVE -> 7
            Span.TWELFTH -> 11
            Span.TWO_OCTAVES -> 14
        }
        val steps = (0..top).filter { scale.shape == Shape.SCALE || it % LETTERS in CHORD }
        val up = steps.map { step(scale, it, rising = true) }
        val down = steps.dropLast(1).reversed().map { step(scale, it, rising = false) }
        return up + down
    }

    /** The key signature a book writes the scale under: the major key's, or for a minor its relative major's. */
    fun keyOf(tonic: Pitch, mode: Mode): KeySignature =
        KeySignature(LETTER_FIFTHS[tonic.letter.ordinal] + LETTERS * tonic.alter - if (mode == Mode.MAJOR) 0 else MINOR_SHIFT)

    /** The [index]th step from the tonic in [scale]'s mode (negative below it), on its own letter. */
    private fun step(scale: Scale, index: Int, rising: Boolean): Pitch =
        spelled(scale.tonic, index, scale.tonic.midi + SEMITONES * index.floorDiv(LETTERS) + semitones(scale.mode, rising)[index.mod(LETTERS)])

    /** The note [letters] letters from [tonic]'s that [sounds]: its letter, and the sign that makes the sound. */
    private fun spelled(tonic: Pitch, letters: Int, sounds: Int): Pitch {
        val letterIndex = tonic.letter.ordinal + letters
        val letter = Letter.entries[letterIndex.mod(LETTERS)]
        val octave = tonic.octave + letterIndex.floorDiv(LETTERS)
        return Pitch(letter, sounds - Pitch(letter, 0, octave).midi, octave)
    }

    /** Every semitone up and back, sharps going up and flats coming down (as teachers write it), the ends as the tonic. */
    private fun chromatic(scale: Scale): List<Pitch> {
        val start = scale.tonic.midi
        val top = start + when (scale.span) {
            Span.OCTAVE -> SEMITONES
            Span.TWELFTH -> SEMITONES + 7
            Span.TWO_OCTAVES -> 2 * SEMITONES
        }
        val up = (start..top).map { if ((it - start) % SEMITONES == 0) asTonic(scale.tonic, it) else sharp(it) }
        val down = (top - 1 downTo start).map { if ((it - start) % SEMITONES == 0) asTonic(scale.tonic, it) else flat(it) }
        return up + down
    }

    private fun asTonic(tonic: Pitch, sounds: Int) = tonic.copy(octave = tonic.octave + (sounds - tonic.midi) / SEMITONES)

    /** A white note as it is, a black one as the sharp of the letter below. */
    private fun sharp(sounds: Int): Pitch = Pitch.of(sounds).let { if (it.alter == 0) it else Pitch.of(sounds - 1).copy(alter = 1) }

    /** A white note as it is, a black one as the flat of the letter above. */
    private fun flat(sounds: Int): Pitch = Pitch.of(sounds).let { if (it.alter == 0) it else Pitch.of(sounds + 1).copy(alter = -1) }

    /**
     * The dominant's root, third, fifth and seventh from a fourth below the tonic, up [Scale.span] and back, then the
     * tonic it resolves to (root position, as the syllabus asks), all in the major key's spelling.
     */
    private fun dominantSeventh(scale: Scale): List<Pitch> {
        require(scale.span != Span.TWELFTH) { "a seventh goes an octave or two" }
        val major = scale.copy(mode = Mode.MAJOR)
        val octaves = if (scale.span == Span.OCTAVE) 1 else 2
        val up = (0 until octaves).flatMap { o -> SEVENTH_CHORD.map { it + LETTERS * o } } + (DOMINANT + LETTERS * octaves)
        val notes = up.map { step(major, it, rising = true) }
        return notes + notes.dropLast(1).reversed() + step(major, 0, rising = true)
    }

    /**
     * Minor thirds from the tonic, up [Scale.span] and back: E♭ G♭ A C (strictly E♭ G♭ B𝄫 D𝄫, which the app does not
     * write). Its letters suit the syllabus's one root, E♭ (and C, G, D, A); a root they would spell with a double sign
     * (C♯ gives F𝄪) is refused rather than written wrong.
     */
    private fun diminishedSeventh(scale: Scale): List<Pitch> {
        require(scale.span != Span.TWELFTH) { "a seventh goes an octave or two" }
        val octaves = if (scale.span == Span.OCTAVE) 1 else 2
        val up = (0 until octaves).flatMap { o -> DIMINISHED_LETTERS.indices.map { i -> spelled(scale.tonic, DIMINISHED_LETTERS[i] + LETTERS * o, scale.tonic.midi + 3 * i + SEMITONES * o) } } +
            scale.tonic.copy(octave = scale.tonic.octave + octaves)
        require(up.all { it.alter in -1..1 }) { "a diminished seventh on ${scale.tonic} needs a double sign" }
        return up + up.dropLast(1).reversed()
    }

    private fun semitones(mode: Mode, rising: Boolean): IntArray = when (mode) {
        Mode.MAJOR -> MAJOR
        Mode.NATURAL_MINOR -> NATURAL
        Mode.HARMONIC_MINOR -> HARMONIC
        Mode.MELODIC_MINOR -> if (rising) MELODIC_UP else NATURAL
    }

    private const val LETTERS = 7
    private const val SEMITONES = 12

    /** A minor key has the signature of the major a minor third above it: three fifths fewer than its tonic's major. */
    private const val MINOR_SHIFT = 3

    /** The steps of an arpeggio: the tonic, the third and the fifth. */
    private val CHORD = setOf(0, 2, 4)

    /** The dominant a fourth below the tonic, as a step of the major scale. */
    private const val DOMINANT = -3

    /** The dominant seventh's root, third, fifth and seventh, as steps of the major scale from the tonic. */
    private val SEVENTH_CHORD = listOf(DOMINANT, DOMINANT + 2, DOMINANT + 4, DOMINANT + 6)

    /** A diminished seventh's letters above its root, a minor third each: the third is written on the fourth letter (A on E♭). */
    private val DIMINISHED_LETTERS = listOf(0, 2, 3, 5)

    /** Each letter's major key on the circle of fifths: C 0, D 2, E 4, F −1, G 1, A 3, B 5. */
    private val LETTER_FIFTHS = intArrayOf(0, 2, 4, -1, 1, 3, 5)

    private val MAJOR = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val NATURAL = intArrayOf(0, 2, 3, 5, 7, 8, 10)
    private val HARMONIC = intArrayOf(0, 2, 3, 5, 7, 8, 11)
    private val MELODIC_UP = intArrayOf(0, 2, 3, 5, 7, 9, 11)
}
