// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.score.Duration
import kotlin.math.ceil
import kotlin.math.floor

/**
 * How long a note of the child's tune lasts, in beats of the metronome's tempo: the six
 * lengths a hold makes (sixteenth since 2026-11-25, the teacher's ask; eighth, quarter, half, dotted half and whole), kept as
 * its [duration], MusicXML's duration at four divisions to the quarter (sixteenths since 2026-11-25, half beats before;
 * a [Duration] since 2026-11-26, the user: "so everything is unified and has same logic for duration").
 * Was `NoteLength` until 2026-11-26.
 *
 * **A held key's length goes round** (since 2026-12-12, the user: "duration should cycle, when full bar reached it
 * should start from shortest duration"; spec `2026-12-12-flute-writing-caret-and-length-round-design.md`, picks b and
 * i): it grows as before up to the [top], the longest of the six that fits one bar of the tune's time, which stays
 * [TOP_BEATS], then comes round to a sixteenth and grows again for as long as the key is held. The first round keeps
 * [GROW_AT_BEATS], so a quick tap is still a sixteenth; later rounds give each length below the top [ROUND_STEP_BEATS]
 * (the first round's sixteenth and eighth last 173 ms each, too quick to catch a second time) and the top two again.
 * The top's two beats are the cushion: a long note let go a little late stays long. What it costs: a note longer than a
 * bar takes ⌒ and the same note again.
 */
enum class HoldLength(val duration: Duration) {
    SIXTEENTH(Duration.SIXTEENTH),
    EIGHTH(Duration.EIGHTH),
    QUARTER(Duration.QUARTER),
    HALF(Duration.HALF),
    DOTTED_HALF(Duration.HALF + Duration.QUARTER),
    WHOLE(Duration.WHOLE),
    ;

    companion object {
        /**
         * The beats after the press at which a held key's note grows into the next length in the first round: halfway
         * between two lengths, so a hold always makes the nearest one. The first, ⅜ of a beat (174 ms at the writing
         * pace, rounded up), is the user's pick A of 2026-11-25: a quick tap writes a sixteenth; move it only at the
         * user's word or from a phone test (`flute.note`'s `heldMs`).
         */
        val GROW_AT_BEATS: List<Double> = listOf(0.375, 0.75, 1.5, 2.5, 3.5)

        /** How long the [top] stays, in beats, before the round comes back to a sixteenth (the spec's two beats). */
        const val TOP_BEATS = 2.0

        /** How long each length below the [top] stays in the rounds after the first, in beats. */
        const val ROUND_STEP_BEATS = 1.0

        /**
         * Where a round ends: the longest of the six lengths that fits one bar of [time] (a whole in 4/4, a quarter in
         * 3/8).
         */
        fun top(time: TimeSignature): HoldLength = entries.last { it.duration <= Engraver.bar(time) }

        /**
         * The length a key held for [beats] makes, going round at [top]: in the first round the nearest of the six
         * (under ⅜ of a beat a sixteenth, an eighth up to ¾, a quarter up to 1½, a half up to 2½, a dotted half up to
         * 3½, a whole after), the top for [TOP_BEATS], then round again with each length [ROUND_STEP_BEATS] and the top
         * two.
         */
        fun ofBeats(beats: Double, top: HoldLength): HoldLength {
            val firstRoundEnd = topFromBeats(top) + TOP_BEATS
            return when {
                beats < topFromBeats(top) -> entries[GROW_AT_BEATS.count { beats >= it }]
                beats < firstRoundEnd -> top
                else -> {
                    val into = (beats - firstRoundEnd) % roundBeats(top)
                    if (into < top.ordinal * ROUND_STEP_BEATS) entries[floor(into / ROUND_STEP_BEATS).toInt()] else top
                }
            }
        }

        /** The length a key held for [heldMs] at [pulse] (the writer's: [ScoreWriter.WRITING_PULSE]) makes, round at [top]. */
        fun of(heldMs: Long, pulse: Pulse, top: HoldLength): HoldLength = ofBeats(heldMs / pulse.quarterMs, top)

        /**
         * The first whole ms after [heldMs] at which a key still held makes another length than at [heldMs], so the
         * length shown while the key is held never runs ahead of [of] nor behind it. Never ends: the round goes on.
         */
        fun nextChangeMs(heldMs: Long, pulse: Pulse, top: HoldLength): Long {
            require(top != SIXTEENTH) { "a round needs a top longer than a sixteenth" }
            val now = of(heldMs, pulse, top)
            val boundary = nextBoundaryBeats(heldMs / pulse.quarterMs, top)
            var at = maxOf(heldMs + 1, ceil(boundary * pulse.quarterMs).toLong())
            // A boundary a hair off in floating point: [of] decides, one ms at a time.
            while (of(at, pulse, top) == now) at++
            while (at - 1 > heldMs && of(at - 1, pulse, top) != now) at--
            return at
        }

        /** The beats after the press at which the first round reaches [top]. */
        private fun topFromBeats(top: HoldLength): Double =
            if (top.ordinal == 0) 0.0 else GROW_AT_BEATS[top.ordinal - 1]

        /** How long one round after the first lasts, in beats. */
        private fun roundBeats(top: HoldLength): Double = top.ordinal * ROUND_STEP_BEATS + TOP_BEATS

        /** The beats after the press of the next change after [beats], from the round's closed form (exact, in halves). */
        private fun nextBoundaryBeats(beats: Double, top: HoldLength): Double {
            val firstRoundEnd = topFromBeats(top) + TOP_BEATS
            if (beats < topFromBeats(top)) return GROW_AT_BEATS.first { it > beats }
            if (beats < firstRoundEnd) return firstRoundEnd
            val roundStart = firstRoundEnd + floor((beats - firstRoundEnd) / roundBeats(top)) * roundBeats(top)
            val into = beats - roundStart
            return if (into < top.ordinal * ROUND_STEP_BEATS) {
                roundStart + (floor(into / ROUND_STEP_BEATS) + 1) * ROUND_STEP_BEATS
            } else {
                roundStart + roundBeats(top)
            }
        }
    }
}
