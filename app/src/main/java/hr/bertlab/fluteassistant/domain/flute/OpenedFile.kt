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

/** What became of an opened file: a [Tune] for a book, or [Refused] with its reason. */
sealed interface Opened {
    /** The tune to put in a book: a regular score, the app's writing over the file's bars. */
    data class Tune(val score: Score) : Opened

    data class Refused(val reason: Refusal) : Opened
}

/**
 * The check an opened file goes through (since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`, "Reading and the
 * check"): a file that does not suit the flute is refused whole, with the first reason in [Refusal]'s order; one that
 * does is taken as the app writes it ([Engraver.adopt]), its speed brought onto the knob's ring.
 */
object OpenedFile {
    fun check(reading: FileReading): Opened {
        val read = reading as? FileReading.Read ?: return Opened.Refused(Refusal.NOT_A_TUNE)
        val score = read.score
        val pitches = score.measures.flatMap { it.notes }.filterIsInstance<Pitched>().map { it.pitch }
        return when {
            // No note at all: not a tune, unless every note was one the app cannot write yet (a jig all in triplets).
            score.line.items.none { it is Sounding } ->
                Opened.Refused(if ((read.gaps - Gap.LONG).isEmpty()) Refusal.NOT_A_TUNE else Refusal.NOT_WRITTEN_YET)
            (read.gaps - Gap.LONG).isNotEmpty() || score.key.fifths !in KeySignature.WRITTEN || !pitches.all(::spelled) || !barred(score) ->
                Opened.Refused(Refusal.NOT_WRITTEN_YET)
            pitches.any { it.midi !in FluteRange.midiRange } -> Opened.Refused(Refusal.OFF_THE_FLUTE)
            else -> {
                val adopted = Engraver.adopt(score)
                if (Gap.LONG in read.gaps || adopted.line.items.size > ScoreWriter.MAX_ITEMS) {
                    Opened.Refused(Refusal.TOO_LONG)
                } else {
                    Opened.Tune(adopted.copy(tempo = TempoBand.clamp(adopted.tempo)))
                }
            }
        }
    }

    /** Spelled the app's one way: a white note, or one of its five black notes (C♯ E♭ F♯ G♯ B♭), as [Pitch.of] spells them. */
    private fun spelled(pitch: Pitch): Boolean = Pitch.of(pitch.midi) == pitch

    /** Every bar exactly full, but the first, which may be the pickup, and the last, which may be short. */
    private fun barred(score: Score): Boolean {
        val bar = Engraver.bar(score.time)
        val last = score.measures.lastIndex
        return score.measures.withIndex().all { (m, measure) ->
            when {
                m == last -> measure.duration <= bar
                m == 0 && measure.duration < bar -> measure.duration == score.pickup
                else -> measure.duration == bar
            }
        }
    }
}
