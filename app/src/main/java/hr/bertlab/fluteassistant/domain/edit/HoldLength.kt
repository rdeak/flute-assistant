// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.score.Duration
import kotlin.math.ceil

/**
 * How long a note of the child's tune lasts, in beats of the metronome's tempo: the six
 * lengths a hold makes (sixteenth since 2026-11-25, the teacher's ask; eighth, quarter, half, dotted half and whole), kept as
 * its [duration], MusicXML's duration at four divisions to the quarter (sixteenths since 2026-11-25, half beats before;
 * a [Duration] since 2026-11-26, the user: "so everything is unified and has same logic for duration").
 * Was `NoteLength` until 2026-11-26.
 */
enum class HoldLength(val duration: Duration) {
    SIXTEENTH(Duration.SIXTEENTH),
    EIGHTH(Duration.EIGHTH),
    QUARTER(Duration.QUARTER),
    HALF(Duration.HALF),
    DOTTED_HALF(Duration.HALF + Duration.QUARTER),
    WHOLE(Duration.WHOLE),
    ;

    /** Whole quarter-note beats: none for a sixteenth or an eighth. */
    val wholeBeats: Int get() = duration / Duration.QUARTER

    companion object {
        /**
         * The beats after the press at which a held key's note grows into the next length:
         * halfway between two lengths, so a hold always makes the nearest one. The first, ⅜ of a beat (173 ms at the
         * writing pace), is the user's pick A of 2026-11-25: a quick tap writes a sixteenth; move it only at the user's
         * word or from a phone test (`flute.note`'s `heldMs`).
         */
        val GROW_AT_BEATS: List<Double> = listOf(0.375, 0.75, 1.5, 2.5, 3.5)

        /**
         * The length a key held for [beats] makes: the nearest of the six, so under ⅜ of a beat is a sixteenth, then
         * an eighth up to ¾ of a beat, a quarter up to 1½ beats, a half up to 2½, a dotted half up to 3½, and anything
         * longer a whole note.
         */
        fun ofBeats(beats: Double): HoldLength {
            val grown = GROW_AT_BEATS.count { beats >= it }
            return entries[grown]
        }

        /** The length a key held for [heldMs] at [pulse] makes (the writer's is [ScoreWriter.WRITING_PULSE]). */
        fun of(heldMs: Long, pulse: Pulse): HoldLength = ofBeats(heldMs / pulse.quarterMs)

        /**
         * The ms after the press at which a held key's note grows to its next length at [pulse], rounded up, so the length
         * shown while the key is held never runs ahead of [of].
         */
        fun growAtMs(pulse: Pulse): List<Long> = GROW_AT_BEATS.map { ceil(it * pulse.quarterMs).toLong() }
    }
}
