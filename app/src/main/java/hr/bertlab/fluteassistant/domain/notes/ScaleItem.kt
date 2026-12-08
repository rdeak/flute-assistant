// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch

/**
 * The four kinds of thing the scales game asks, each a page of Pick's stickers (2026-12-04, spec
 * `2026-12-04-scales-lighter-pick-design.md`, "What can be chosen"), in Pick's order. A kind's name is stored (`scale_ranges`
 * writes it before a thing's name), so never rename one, never reorder, append at the end only.
 */
enum class ScaleKind { SCALE, ARPEGGIO, CHROMATIC, SEVENTH }

/**
 * One thing the scales game can ask (2026-12-04, the same spec): a key's scale or its arpeggio, a chromatic scale or a seventh.
 * Each is a sticker of its own on its [kind]'s page, chosen or not, with its own range and its own progress. It is stored by
 * [storedName] within its kind (the chosen ones' sets, `scale_ranges`, the progress) and logged by it (`notes.scale key=`), so
 * a stored name is never renamed or reused.
 */
sealed interface ScaleItem {
    val kind: ScaleKind

    /** What the settings keep and the log writes: a key's scale and arpeggio their key's name, the others their own. Never renamed. */
    val storedName: String

    /** The note on its sticker and bead, whose letter's colour they take: a key's tonic, a chromatic scale's first note, a seventh's key or root. */
    val note: Pitch

    /** A minor key's scale or arpeggio: its label is small, and its scale (not its arpeggio) has forms. */
    val minor: Boolean

    /** The ranges it can take, nearest first: the first is where it goes until she changes it. */
    val spans: List<Span>

    /** The round over [span]; [form] is read by a minor key's scale only (an arpeggio is the natural minor's whatever the forms). */
    fun scale(span: Span, form: Mode = Mode.NATURAL_MINOR): Scale
}

/**
 * A key's scale: from [ScaleKey.tonicFor] the span, a major's in the major, a minor's in the form asked; a mode that is no form of
 * the minor ([ScaleChoice.FORMS]: the major's) gives a minor's the natural minor (2026-12-04, spec
 * `2026-12-04-scales-lighter-pick-design.md`: a caller that hands no form gets the major's mode by default), never a major scale
 * under a minor's name.
 */
data class KeyScale(val key: ScaleKey) : ScaleItem {
    override val kind: ScaleKind get() = ScaleKind.SCALE
    override val storedName: String get() = key.name
    override val note: Pitch get() = key.tonic
    override val minor: Boolean get() = key.minor
    override val spans: List<Span> get() = Span.entries

    override fun scale(span: Span, form: Mode): Scale = Scale(
        key.tonicFor(span),
        when {
            !key.minor -> Mode.MAJOR
            form in ScaleChoice.FORMS -> form
            else -> Mode.NATURAL_MINOR
        },
        span,
        Shape.SCALE,
    )
}

/** A key's arpeggio: from [ScaleKey.tonicFor] the span, a minor's the natural minor's (the form does not change an arpeggio). */
data class KeyArpeggio(val key: ScaleKey) : ScaleItem {
    override val kind: ScaleKind get() = ScaleKind.ARPEGGIO
    override val storedName: String get() = key.name
    override val note: Pitch get() = key.tonic
    override val minor: Boolean get() = key.minor
    override val spans: List<Span> get() = Span.entries

    override fun scale(span: Span, form: Mode): Scale =
        Scale(key.tonicFor(span), if (key.minor) Mode.NATURAL_MINOR else Mode.MAJOR, span, Shape.ARPEGGIO)
}

/**
 * A chromatic scale from [note], every semitone up and back ([Shape.CHROMATIC]). It takes a twelfth too, so its range steps as a
 * scale's does (the spec's call). Its scale is written in the major's mode, which it does not read, as the website's files are.
 * Stored by name: never rename an entry, never reorder, append at the end only.
 */
enum class ChromaticScale(override val note: Pitch) : ScaleItem {
    FROM_G(Pitch(Letter.G, 0, 4)),
    FROM_D(Pitch(Letter.D, 0, 4)),
    FROM_C_SHARP(Pitch(Letter.C, 1, 4)),
    FROM_F(Pitch(Letter.F, 0, 4));

    override val kind: ScaleKind get() = ScaleKind.CHROMATIC
    override val storedName: String get() = name
    override val minor: Boolean get() = false
    override val spans: List<Span> get() = Span.entries

    override fun scale(span: Span, form: Mode): Scale = Scale(note, Mode.MAJOR, span, Shape.CHROMATIC)
}

/**
 * A seventh: a dominant seventh in the key of [note] (from its dominant, a fourth under it, resolving to it) or the diminished
 * seventh on [note] ([shape]). It goes an octave or two, never a twelfth (`ScaleNotes` refuses one). Its scale is written in
 * the major's mode, as the website's files are. Stored by name: never rename an entry, never reorder, append at the end only.
 */
enum class SeventhChord(override val note: Pitch, val shape: Shape) : ScaleItem {
    DOMINANT_IN_G(Pitch(Letter.G, 0, 4), Shape.DOMINANT_SEVENTH),
    DOMINANT_IN_A(Pitch(Letter.A, 0, 4), Shape.DOMINANT_SEVENTH),
    DOMINANT_IN_B_FLAT(Pitch(Letter.B, -1, 4), Shape.DOMINANT_SEVENTH),
    DIMINISHED_FROM_E_FLAT(Pitch(Letter.E, -1, 4), Shape.DIMINISHED_SEVENTH);

    override val kind: ScaleKind get() = ScaleKind.SEVENTH
    override val storedName: String get() = name
    override val minor: Boolean get() = false
    override val spans: List<Span> get() = SEVENTH_SPANS

    override fun scale(span: Span, form: Mode): Scale = Scale(note, Mode.MAJOR, span, shape)
}

/** The ranges a seventh takes. */
private val SEVENTH_SPANS = listOf(Span.OCTAVE, Span.TWO_OCTAVES)

/** The forty-two things, page by page. */
object ScaleItems {
    // The two key pages stand above ALL: its initialiser reads them through [of].
    private val SCALES: List<ScaleItem> = ScaleKey.entries.map(::KeyScale)
    private val ARPEGGIOS: List<ScaleItem> = ScaleKey.entries.map(::KeyArpeggio)

    /** A page's stickers in its order: the keys as [ScaleKey] lists them, the chromatic scales and the sevenths as their entries stand. */
    fun of(kind: ScaleKind): List<ScaleItem> = when (kind) {
        ScaleKind.SCALE -> SCALES
        ScaleKind.ARPEGGIO -> ARPEGGIOS
        ScaleKind.CHROMATIC -> ChromaticScale.entries
        ScaleKind.SEVENTH -> SeventhChord.entries
    }

    /** Every thing, the four pages in [ScaleKind]'s order: what the turns and Pick's beads go by. */
    val ALL: List<ScaleItem> = ScaleKind.entries.flatMap(::of)

    /** The thing of [kind] stored as [name], looked up in its page (never `valueOf`), or null when this build knows none. */
    fun named(kind: ScaleKind, name: String): ScaleItem? = of(kind).firstOrNull { it.storedName == name }
}
