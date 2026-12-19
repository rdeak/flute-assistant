// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.bar
import java.io.File

/**
 * The scales and arpeggios the website's tune library publishes (specs `2026-12-02-library-scales-design.md` and
 * `2026-12-02-library-scales-grades-3-5-design.md`): the Grade 1 to 5 flute lists of the 2026 woodwind syllabus, every
 * minor in its three forms (the school's year III asks the natural one too), with the chromatic scales and the dominant
 * and diminished sevenths; each written tongued and slurred by the app's own engraver and writer, and the list the site
 * reads (`site/src/data/scales.json`). Test code: `LibraryTunesTest` checks the published files against it, and writes
 * them again when asked (`WRITE_SCALES=1`).
 */
internal object LibraryScales {
    /** One scale, arpeggio, chromatic scale or seventh of a grade's list. */
    data class Item(val grade: Int, val scale: Scale)

    private fun p(letter: Letter, octave: Int, alter: Int = 0) = Pitch(letter, alter, octave)

    private fun major(grade: Int, tonic: Pitch, span: Span) =
        listOf(Shape.SCALE, Shape.ARPEGGIO).map { Item(grade, Scale(tonic, Mode.MAJOR, span, it)) }

    /** A minor's three forms and its one arpeggio. */
    private fun minor(grade: Int, tonic: Pitch, span: Span) =
        listOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR).map { Item(grade, Scale(tonic, it, span, Shape.SCALE)) } +
            Item(grade, Scale(tonic, Mode.NATURAL_MINOR, span, Shape.ARPEGGIO))

    private fun extra(grade: Int, tonic: Pitch, span: Span, shape: Shape) = Item(grade, Scale(tonic, Mode.MAJOR, span, shape))

    /** The lists in the syllabus's order, tonics at their lowest on the flute but Grade 2's C, which starts on c². */
    val ITEMS: List<Item> =
        major(1, p(Letter.F, 4), Span.OCTAVE) + major(1, p(Letter.G, 4), Span.OCTAVE) + minor(1, p(Letter.E, 4), Span.OCTAVE) +
            major(2, p(Letter.C, 5), Span.OCTAVE) + minor(2, p(Letter.A, 4), Span.OCTAVE) +
            major(2, p(Letter.F, 4), Span.TWELFTH) + major(2, p(Letter.G, 4), Span.TWELFTH) + minor(2, p(Letter.E, 4), Span.TWELFTH) +
            major(3, p(Letter.G, 4), Span.TWELFTH) + major(3, p(Letter.B, 4, -1), Span.TWELFTH) +
            minor(3, p(Letter.E, 4), Span.TWELFTH) + minor(3, p(Letter.G, 4), Span.TWELFTH) +
            major(3, p(Letter.D, 4), Span.TWO_OCTAVES) + major(3, p(Letter.F, 4), Span.TWO_OCTAVES) + minor(3, p(Letter.D, 4), Span.TWO_OCTAVES) +
            extra(3, p(Letter.G, 4), Span.OCTAVE, Shape.CHROMATIC) +
            major(4, p(Letter.A, 4), Span.TWELFTH) + major(4, p(Letter.B, 4, -1), Span.TWELFTH) +
            minor(4, p(Letter.A, 4), Span.TWELFTH) + minor(4, p(Letter.B, 4), Span.TWELFTH) +
            major(4, p(Letter.C, 4), Span.TWO_OCTAVES) + major(4, p(Letter.E, 4, -1), Span.TWO_OCTAVES) + major(4, p(Letter.G, 4), Span.TWO_OCTAVES) +
            minor(4, p(Letter.C, 4), Span.TWO_OCTAVES) + minor(4, p(Letter.G, 4), Span.TWO_OCTAVES) +
            extra(4, p(Letter.D, 4), Span.TWO_OCTAVES, Shape.CHROMATIC) + extra(4, p(Letter.G, 4), Span.TWO_OCTAVES, Shape.DOMINANT_SEVENTH) +
            listOf(p(Letter.C, 4), p(Letter.D, 4), p(Letter.E, 4), p(Letter.A, 4, -1), p(Letter.A, 4)).flatMap { major(5, it, Span.TWO_OCTAVES) } +
            listOf(p(Letter.C, 4), p(Letter.E, 4), p(Letter.F, 4), p(Letter.F, 4, 1), p(Letter.A, 4)).flatMap { minor(5, it, Span.TWO_OCTAVES) } +
            extra(5, p(Letter.C, 4, 1), Span.TWO_OCTAVES, Shape.CHROMATIC) + extra(5, p(Letter.F, 4), Span.TWO_OCTAVES, Shape.CHROMATIC) +
            extra(5, p(Letter.A, 4), Span.TWO_OCTAVES, Shape.DOMINANT_SEVENTH) + extra(5, p(Letter.B, 4, -1), Span.TWO_OCTAVES, Shape.DOMINANT_SEVENTH) +
            extra(5, p(Letter.E, 4, -1), Span.TWO_OCTAVES, Shape.DIMINISHED_SEVENTH)

    /**
     * The syllabus's guide speed (p.15): a scale's and a chromatic scale's crotchets in 4/4, an arpeggio's quavers in 6/8
     * (one click a quaver), the sevenths' crotchets in 4/4.
     */
    private fun tempo(item: Item): Int = when (item.scale.shape) {
        Shape.SCALE, Shape.CHROMATIC -> SCALE_SPEEDS[item.grade - 1]
        Shape.ARPEGGIO -> ARPEGGIO_SPEEDS[item.grade - 1]
        Shape.DOMINANT_SEVENTH, Shape.DIMINISHED_SEVENTH -> SEVENTH_SPEEDS.getValue(item.grade)
    }

    private val SCALE_SPEEDS = listOf(50, 56, 63, 72, 84)
    private val ARPEGGIO_SPEEDS = listOf(72, 84, 96, 108, 126)
    private val SEVENTH_SPEEDS = mapOf(4 to 54, 5 to 63)

    private fun time(item: Item): TimeSignature =
        if (item.scale.shape == Shape.ARPEGGIO) TimeSignature.SIX_EIGHT else TimeSignature.FOUR_FOUR

    /**
     * Quavers, the last note, the tonic, one beat long and on a beat (a crotchet in 4/4, a dotted crotchet in 6/8): when
     * the quavers would bring it in off the beat, the note before it is held to the beat (a seventh's bottom root, a
     * twelfth's arpeggio; the review of 2026-12-03). Then a rest to the bar line. Every note slurred to the one before when
     * [slurred].
     */
    fun score(item: Item, slurred: Boolean): Score {
        val notes = ScaleNotes.of(item.scale)
        val time = time(item)
        val beat = if (time == TimeSignature.SIX_EIGHT) Duration.EIGHTH * 3 else Duration.QUARTER
        val lengths = MutableList(notes.size) { if (it == notes.lastIndex) beat else Duration.EIGHTH }
        val lastStart = Duration.EIGHTH * notes.lastIndex
        val late = lastStart % beat
        if (late > Duration.ZERO) lengths[notes.lastIndex - 1] = Duration.EIGHTH + (beat - late)
        val items = mutableListOf<LineItem>()
        notes.forEachIndexed { i, pitch -> items += Sounding(pitch, lengths[i], slurred = slurred && i > 0) }
        val over = items.map { it.duration }.fold(Duration.ZERO, Duration::plus) % time.bar
        if (over > Duration.ZERO) items += Silence(time.bar - over)
        return Engraver.write(items, time, tempo(item), ScaleNotes.keyFor(item.scale))
    }

    /**
     * "Grade 2 - A minor harmonic scale - slurred.musicxml", "Grade 2 - F major arpeggio, twelfth - tongued.musicxml",
     * "Grade 5 - chromatic scale on C sharp, two octaves - tongued.musicxml", "Grade 4 - dominant seventh in G, two
     * octaves - slurred.musicxml", "Grade 5 - diminished seventh on E flat, two octaves - tongued.musicxml".
     */
    fun fileName(item: Item, slurred: Boolean): String {
        val scale = item.scale
        val span = when (scale.span) {
            Span.OCTAVE -> ""
            Span.TWELFTH -> ", twelfth"
            Span.TWO_OCTAVES -> ", two octaves"
        }
        val what = when (scale.shape) {
            Shape.SCALE -> "${keyName(scale)}${formWord(scale.mode)?.let { " $it" }.orEmpty()} scale"
            Shape.ARPEGGIO -> "${keyName(scale)} arpeggio"
            Shape.CHROMATIC -> "chromatic scale on ${noteName(scale.tonic)}"
            Shape.DOMINANT_SEVENTH -> "dominant seventh in ${noteName(scale.tonic)}"
            Shape.DIMINISHED_SEVENTH -> "diminished seventh on ${noteName(scale.tonic)}"
        }
        return "Grade ${item.grade} - $what$span - ${if (slurred) "slurred" else "tongued"}.musicxml"
    }

    private fun noteName(tonic: Pitch): String {
        val sign = when (tonic.alter) {
            1 -> " sharp"
            -1 -> " flat"
            else -> ""
        }
        return "${tonic.letter.name}$sign"
    }

    private fun keyName(scale: Scale) = "${noteName(scale.tonic)} ${if (scale.mode == Mode.MAJOR) "major" else "minor"}"

    private fun formWord(mode: Mode): String? = when (mode) {
        Mode.MAJOR -> null
        Mode.NATURAL_MINOR -> "natural"
        Mode.HARMONIC_MINOR -> "harmonic"
        Mode.MELODIC_MINOR -> "melodic"
    }

    private fun kindWord(shape: Shape): String = when (shape) {
        Shape.SCALE, Shape.ARPEGGIO -> "scale"
        Shape.CHROMATIC -> "chromatic"
        Shape.DOMINANT_SEVENTH -> "dominantSeventh"
        Shape.DIMINISHED_SEVENTH -> "diminishedSeventh"
    }

    /** The mode the site names a row by: none for a chromatic scale or a diminished seventh, which have no key. */
    private fun modeWord(scale: Scale): String = when (scale.shape) {
        Shape.CHROMATIC, Shape.DIMINISHED_SEVENTH -> "null"
        else -> "\"${formWord(scale.mode) ?: "major"}\""
    }

    private fun spanWord(span: Span): String = when (span) {
        Span.OCTAVE -> "octave"
        Span.TWELFTH -> "twelfth"
        Span.TWO_OCTAVES -> "twoOctaves"
    }

    /**
     * The list the site reads: a grade's rows in the syllabus's order, a row a scale (with its arpeggio's files on the
     * first row of its tonic and span: a minor's three forms share one arpeggio), a chromatic scale or a seventh (no
     * arpeggio). Its `kind` says which.
     */
    fun manifest(): String = buildString {
        appendLine("{")
        appendLine("  \"grades\": [")
        val grades = ITEMS.map { it.grade }.distinct()
        grades.forEachIndexed { g, grade ->
            val items = ITEMS.filter { it.grade == grade }
            val rows = items.filter { it.scale.shape != Shape.ARPEGGIO }
            val carried = mutableSetOf<Triple<Pitch, Span, Boolean>>() // tonic, span, minor: D major's and D minor's apart
            appendLine("    {")
            appendLine("      \"grade\": $grade,")
            appendLine("      \"rows\": [")
            rows.forEachIndexed { r, row ->
                val scale = row.scale
                val minor = scale.mode != Mode.MAJOR
                val arpeggio = items.firstOrNull {
                    scale.shape == Shape.SCALE && it.scale.shape == Shape.ARPEGGIO && it.scale.tonic == scale.tonic &&
                        it.scale.span == scale.span && (it.scale.mode != Mode.MAJOR) == minor
                }?.takeIf { carried.add(Triple(scale.tonic, scale.span, minor)) }
                appendLine("        {")
                appendLine("          \"kind\": \"${kindWord(scale.shape)}\",")
                appendLine("          \"tonic\": { \"letter\": \"${scale.tonic.letter.name}\", \"alter\": ${scale.tonic.alter} },")
                appendLine("          \"mode\": ${modeWord(scale)},")
                appendLine("          \"span\": \"${spanWord(scale.span)}\",")
                appendLine("          \"scale\": ${files(row)},")
                appendLine("          \"arpeggio\": ${arpeggio?.let(::files) ?: "null"}")
                appendLine(if (r == rows.lastIndex) "        }" else "        },")
            }
            appendLine("      ]")
            appendLine(if (g == grades.lastIndex) "    }" else "    },")
        }
        appendLine("  ]")
        appendLine("}")
    }

    private fun files(item: Item) =
        "{ \"tongued\": \"${fileName(item, slurred = false)}\", \"slurred\": \"${fileName(item, slurred = true)}\" }"

    /** Writes every file into [folder], after taking away the `.musicxml` files there, and the list into [json]. */
    fun writeAll(folder: File, json: File) {
        folder.mkdirs()
        folder.listFiles()!!.filter { it.name.endsWith(".musicxml") }.forEach { it.delete() }
        for (item in ITEMS) for (slurred in listOf(false, true)) {
            File(folder, fileName(item, slurred)).writeText(MusicXmlWriter.write(score(item, slurred)))
        }
        json.writeText(manifest())
    }
}
