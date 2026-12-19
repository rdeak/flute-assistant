// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.tuner.FluteRange

/**
 * What a reader could not hold of an opened file's line (stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`,
 * "Reading and the check"): a value none of the eight ([VALUE]: a triplet, a thirty-second, a double dot, a number out of
 * any staff's reach), a beat the metronome has not or a change of beat ([BEAT]), a change of key ([KEY]), a jump the
 * repeats cannot be walked through ([JUMP]: D.S., a segno, a coda), more than the reader keeps ([LONG]).
 */
enum class Gap { VALUE, BEAT, KEY, JUMP, LONG }

/** What a reader made of an opened file, before the check. */
sealed interface FileReading {
    /** Not XML, not a MusicXML score, no part, over the size limits, or anything the parser trips on. */
    data object Unreadable : FileReading

    /** [score] as the file wrote its bars, which need not be regular, and what the reader could not hold of it ([gaps]). */
    data class Read(val score: Score, val gaps: Set<Gap> = emptySet()) : FileReading
}

/** Why an opened file is not taken, in the order they are checked: the first that holds is the one said. */
enum class Refusal { NOT_A_TUNE, NOT_WRITTEN_YET, OFF_THE_FLUTE, TOO_LONG }

/**
 * Why a file was refused, for the log alone (since 2026-12-02: before, the log said only the [Refusal], so nobody could
 * tell a triplet from a key): the reader's [gaps], the key's [key] fifths when out of range, how many notes carry a
 * [doubles] sign, how many are written [belowStaff] (under c¹, B♯3), whether a bar is [uneven], the [steps] once the
 * repeats are written out (null when the reader stopped first). Never a word or a note of the file.
 */
data class RefusalCause(
    val gaps: Set<Gap> = emptySet(),
    val key: Int? = null,
    val doubles: Int = 0,
    val belowStaff: Int = 0,
    val uneven: Boolean = false,
    val steps: Int? = null,
)

/** What became of an opened file: a [Tune] for a book, or [Refused] with its reason. */
sealed interface Opened {
    /** The tune to put in a book: a regular score, the app's writing over the file's bars. */
    data class Tune(val score: Score) : Opened

    /** The child's line says [reason]; the log says [cause] as well. */
    data class Refused(val reason: Refusal, val cause: RefusalCause = RefusalCause()) : Opened
}

/**
 * The check an opened file goes through (since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`, "Reading and the
 * check"): a file that does not suit the flute is refused whole, with the first reason in [Refusal]'s order; one that
 * does is taken as the app writes it ([Engraver.adopt]), its speed brought onto the knob's ring. The check builds the
 * whole tune before it can say too long (a bar that is not full is said first), so the reader's own limit of notes
 * must hold for what it hands over, its repeats written out (the review of 2026-11-28).
 */
object OpenedFile {
    fun check(reading: FileReading): Opened {
        val read = reading as? FileReading.Read ?: return Opened.Refused(Refusal.NOT_A_TUNE)
        val score = read.score
        // What the reader could not take other than the file's length, which is told as too long.
        val otherGaps = read.gaps - Gap.LONG
        val pitches = score.measures.flatMap { it.notes }.filterIsInstance<Pitched>().map { it.pitch }
        val keyKept = score.key.fifths in KeySignature.WRITTEN
        val doubles = pitches.count { it.alter !in SINGLE }
        // A sound the flute has, written under c¹ (B♯3, C4's sound): the staff has no room there. A sound under the flute's
        // range is off the flute, whatever its place.
        val below = pitches.count { it.place < 0 && it.midi in FluteRange.midiRange }
        // The app's writing over the file's bars: asked for only once the file's key and signs are ones it writes.
        val adopted by lazy { Engraver.adopt(score) }
        val written = keyKept && doubles == 0
        // The engraver is asked only for a file the app could write but for its bars or its length, as before the cause
        // was logged: a file with a gap is not built at all (the final review of 2026-12-02).
        val built = written && otherGaps.isEmpty()
        val cause = RefusalCause(
            gaps = read.gaps,
            key = score.key.fifths.takeUnless { keyKept },
            doubles = doubles,
            belowStaff = below,
            uneven = built && !Engraver.isRegular(adopted),
            steps = if (Gap.LONG in read.gaps || !built) null else adopted.line.items.size,
        )
        return when {
            // No note at all: not a tune, unless every note was one the app cannot write yet (a jig all in triplets).
            score.line.items.none { it is Sounding } ->
                Opened.Refused(if (otherGaps.isEmpty()) Refusal.NOT_A_TUNE else Refusal.NOT_WRITTEN_YET, cause)
            // The bars are the engraver's to judge: full but the first, which may be the pickup, and the last, which may be
            // short. A note keeps its own spelling (since 2026-12-02), with one sign at most, on a place the staff has.
            otherGaps.isNotEmpty() || !written || below > 0 || cause.uneven -> Opened.Refused(Refusal.NOT_WRITTEN_YET, cause)
            pitches.any { it.midi !in FluteRange.midiRange } -> Opened.Refused(Refusal.OFF_THE_FLUTE, cause)
            Gap.LONG in read.gaps || adopted.line.items.size > ScoreWriter.MAX_ITEMS -> Opened.Refused(Refusal.TOO_LONG, cause)
            else -> Opened.Tune(adopted.copy(tempo = TempoBand.clamp(adopted.tempo)))
        }
    }

    /** A sharp, a flat or none: the signs the staff writes (a double sharp or flat is past Grade 5). */
    private val SINGLE = -1..1
}
