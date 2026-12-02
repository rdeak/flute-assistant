// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.books

import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.settings.StoredTunes
import hr.bertlab.fluteassistant.domain.tuner.FluteRange

/**
 * The strings the builds before MusicXML stored, read once into scores (the one-time conversion, spec 2026-11-26): each
 * book `"<bpm>;<time signature name>;<tune>"` under `book_0` to `book_5`, and before them the single `tune` of the oldest
 * builds. A copy of the decoders of `Songbook` and `Tune` as they stood at 8dcec48 (their own step types included), kept
 * for this alone: the rest of the app no longer reads a press list. Each decoded tune is a line, one item a press, put
 * in order and written at its book's beat and speed: the same sound, lengths, pitches, slurs and the place of every
 * breath; presses tied by ⌒ become the one note they were drawn as, rests side by side one silence, and a breath that
 * opens a tune is dropped.
 */
object LegacyBooks {
    /**
     * The shelf's six books from [stored]. A null [open] means no shelf was ever stored (a fresh install, or an update from
     * before the shelf): the single old tune, if any, becomes book 0 at [config]'s speed and beat and the others are
     * empty. Once a shelf was stored the old tune is ignored, even if every book is empty (the child may have erased it
     * on purpose). A book that is missing or cannot be read is empty at [config]'s speed and beat.
     */
    fun scores(open: Int?, stored: StoredTunes, config: MetronomeConfig): List<Score> {
        if (open == null) {
            val first = score(decodeTune(stored.tune ?: "", config.bpm), config.timeSignature, config.bpm)
            return List(Songbook.SIZE) { if (it == 0) first else Score(config.timeSignature, config.bpm) }
        }
        return List(Songbook.SIZE) { decodeBook(stored.books.getOrNull(it), config) }
    }

    /** One step of an old tune: a press. */
    private sealed interface Step
    private data class Note(val midi: Int, val length: HoldLength, val joined: Boolean) : Step
    private data class Rest(val length: HoldLength) : Step
    private data object Breathe : Step

    private const val MAX_STEPS = 200
    private const val NOTE_SEPARATOR = ","
    private const val FIELD_SEPARATOR = ":"
    private const val BOOK_SEPARATOR = ";"
    private const val BOOK_FIELDS = 3
    private const val REST = "r"
    private const val BREATH = "b"
    private const val JOINED = "s"
    private const val SIXTEENTH_MARK = "16"

    private fun score(steps: List<Step>, time: TimeSignature, bpm: Int): Score {
        val items: List<LineItem> = steps.map {
            when (it) {
                is Note -> Sounding(Pitch.of(it.midi), it.length.duration, slurred = it.joined)
                is Rest -> Silence(it.length.duration)
                Breathe -> Breath
            }
        }
        // Onto the speed knob's ring, as opening a book brings its speed: a damaged `-5` never reaches a file.
        return Engraver.write(items, time, TempoBand.clamp(bpm))
    }

    /** `Songbook.decode`: a missing bpm or an unknown beat is [config]'s; anything not three fields an empty book. */
    private fun decodeBook(text: String?, config: MetronomeConfig): Score {
        val fields = text?.split(BOOK_SEPARATOR, limit = BOOK_FIELDS)
        if (fields == null || fields.size != BOOK_FIELDS) return Score(config.timeSignature, config.bpm)
        val bpm = fields[0].toIntOrNull() ?: config.bpm
        val time = TimeSignature.entries.firstOrNull { it.name == fields[1] } ?: config.timeSignature
        return score(decodeTune(fields[2], legacyBpm = bpm), time, bpm)
    }

    /**
     * `Tune.decode`: each press's key and its length in half beats, a rest `r`, a breath `b`, a third field `s` on a note
     * joined to the one before, a sixteenth an eighth's value with a last field `16`. Lenient: what it cannot read is
     * dropped, any other field ignored, and a value above a whole note's is a held time in ms from before lengths were
     * snapped, read at [legacyBpm] and never a sixteenth.
     */
    private fun decodeTune(text: String, legacyBpm: Int): List<Step> = sanitize(
        text.split(NOTE_SEPARATOR).mapNotNull { entry ->
            val fields = entry.split(FIELD_SEPARATOR).map(String::trim)
            if (fields[0] == BREATH) return@mapNotNull Breathe
            if (fields.size < 2) return@mapNotNull null
            val value = fields[1].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            val after = fields.drop(2)
            val sixteenth = value == 1 && SIXTEENTH_MARK in after
            if (fields[0] == REST) return@mapNotNull Rest(if (sixteenth) HoldLength.SIXTEENTH else ofHalfBeats(value))
            val midi = fields[0].toIntOrNull() ?: return@mapNotNull null
            val length = when {
                sixteenth -> HoldLength.SIXTEENTH
                value <= HoldLength.WHOLE.duration / Duration.EIGHTH -> ofHalfBeats(value)
                // Held when a beat was always a quarter note, snapped on the lengths of then: never a sixteenth.
                else -> ofBeats(value / (MS_PER_MINUTE / legacyBpm)).coerceAtLeast(HoldLength.EIGHTH)
            }
            Note(midi, length, joined = JOINED in after)
        },
    )

    /** `HoldLength.ofHalfBeats`: the length of [halfBeats], or the nearest length to it. */
    private fun ofHalfBeats(halfBeats: Int): HoldLength = ofBeats(halfBeats / 2.0)

    /**
     * `HoldLength.ofBeats` as it stood at 8dcec48, frozen here (the final review of 2026-11-26): the app's own lengths may
     * be tuned from phone tests, and a phone not yet converted must still read its old strings as they were written.
     */
    private fun ofBeats(beats: Double): HoldLength = LENGTHS[GROW_AT_BEATS.count { beats >= it }]

    /** The lengths of then, shortest first, and the beats at which a hold grew into the next. */
    private val LENGTHS = listOf(
        HoldLength.SIXTEENTH, HoldLength.EIGHTH, HoldLength.QUARTER, HoldLength.HALF, HoldLength.DOTTED_HALF, HoldLength.WHOLE,
    )
    private val GROW_AT_BEATS = listOf(0.375, 0.75, 1.5, 2.5, 3.5)

    /** A quarter note's length in ms at a speed of one a minute: an old held time at its book's speed, in 4/4 as then. */
    private const val MS_PER_MINUTE = 60_000.0

    /**
     * `Tune.sanitize`: the flute's notes only, every rest, a breath unless the step before is one, the cap; then a join
     * is dropped where the step before is not a note.
     */
    private fun sanitize(steps: List<Step>): List<Step> = steps
        .filter { it !is Note || it.midi in FluteRange.midiRange }
        .fold(mutableListOf<Step>()) { kept, step ->
            if (step != Breathe || kept.lastOrNull() != Breathe) kept += step
            kept
        }
        .take(MAX_STEPS)
        .let { kept ->
            kept.mapIndexed { index, step ->
                if (step is Note && step.joined && kept.getOrNull(index - 1) !is Note) step.copy(joined = false) else step
            }
        }
}
