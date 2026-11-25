// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import kotlin.math.ceil
import kotlin.math.roundToLong

/**
 * How long a note of the child's tune lasts, in beats of the metronome's tempo: the six
 * lengths a hold makes (sixteenth since 2026-11-25, the teacher's ask; eighth, quarter, half, dotted half and whole), kept as
 * [sixteenths] so every length is a whole number (since 2026-11-25; half beats before): MusicXML's duration at four
 * divisions to the quarter, so the next change can write and read MusicXML with no second model (the user, 2026-11-25).
 */
enum class NoteLength(val sixteenths: Int) {
    SIXTEENTH(1),
    EIGHTH(2),
    QUARTER(4),
    HALF(8),
    DOTTED_HALF(12),
    WHOLE(16),
    ;

    /** Whole quarter-note beats: none for a sixteenth or an eighth. */
    val wholeBeats: Int get() = sixteenths / 4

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
        fun ofBeats(beats: Double): NoteLength {
            val grown = GROW_AT_BEATS.count { beats >= it }
            return entries[grown]
        }

        /** The length of [halfBeats], the stored string's unit ([Tune]), or the nearest length to it. */
        fun ofHalfBeats(halfBeats: Int): NoteLength = ofBeats(halfBeats / 2.0)
    }
}

/**
 * The metronome's pulse as the flute counts it: [bpm] clicks a minute, each click one beat of
 * [timeSignature] (a quarter note in x/4, an eighth in x/8, a half in x/2), so a bar of the
 * flute's tune lasts exactly as long as the metronome's bar, [TimeSignature.beatsPerBar] clicks.
 */
data class Pulse(val bpm: Int, val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR) {
    /** How long one click lasts. */
    val clickMs: Double get() = 60_000.0 / bpm

    /** How long a quarter note lasts, the beat [NoteLength] counts in: two clicks in 6/8, one in 4/4, half of one in 2/2. */
    val quarterMs: Double get() = clickMs * timeSignature.noteValue / 4

    /** How long a half beat lasts, an eighth note: the unit Your turn's rules count their slack in (`ListenRun.Rules`). */
    val halfBeatMs: Double get() = quarterMs / 2

    /** How long a sixteenth lasts, the step [NoteLength.sixteenths] counts in. */
    val sixteenthMs: Double get() = quarterMs / 4

    /** How many sixteenths one click lasts ([TimeSignature.sixteenthsPerClick]). */
    val sixteenthsPerClick: Int get() = timeSignature.sixteenthsPerClick
}

/** How many sixteenths one click of this bar lasts: 4 in x/4, 2 in x/8, 8 in x/2. */
internal val TimeSignature.sixteenthsPerClick: Int get() = NoteLength.WHOLE.sixteenths / noteValue

/** One step of the child's tune: a [TuneNote], a [TuneRest] or a [TuneBreath]. */
sealed interface TuneItem {
    /** How long the step lasts: a note's or a rest's length, and null for a breath, which takes no time. */
    val length: NoteLength?
}

/** The step's written sixteenths: none for a breath. */
val TuneItem.sixteenths: Int get() = length?.sixteenths ?: 0

/** The note written at [index], which must be a note. */
internal fun List<TuneItem>.midiAt(index: Int): Int = (this[index] as TuneNote).midi

/**
 * One note of the child's tune: which key, and how long it lasts ([NoteLength], in beats). [joined]: it is joined to
 * the step before it, which is a note (since 2026-11-16, the ⌒ key): a slur, or a tie when it is the same note
 * ([Joins]). Play goes on into it with no gap and no new attack.
 */
data class TuneNote(val midi: Int, override val length: NoteLength, val joined: Boolean = false) : TuneItem

/** A silence the child made on purpose with the rest key, as long as the key was held, like a note. */
data class TuneRest(override val length: NoteLength) : TuneItem

/** A sign for the player that this is the place to take a breath: no sound and no time, playback goes past it. */
data object TuneBreath : TuneItem {
    override val length: NoteLength? get() = null
}

/**
 * One step of the tune as Play plays it: the step at [index] sounds [midi] (null: a rest, silent)
 * for [durationMs]. The metronome's clicks that fall in it are timed from the step's own start,
 * so a hop always lands with the note it belongs to: [clickAtStart] says one falls on its start,
 * and [inside] lists, in order, the later ones and, for a note, its end a short gap
 * ([Tune.gapMs]) before the next step; a note the next note is joined to has no end, it goes on
 * into that note. [joined]: the step's note is joined to the one before (since 2026-11-16), so it
 * starts with no gap before it and no new attack; [tied]: joined to the same note, a tie, which is
 * one sound going on.
 */
data class PlayStep(
    val index: Int,
    val midi: Int?,
    val durationMs: Long,
    val clickAtStart: Boolean,
    val inside: List<Moment>,
    val joined: Boolean = false,
    val tied: Boolean = false,
) {
    /** Something inside a step, [atMs] after its start: a click [sixteenth] sixteenths into it, or (null) the note's end. */
    data class Moment(val atMs: Long, val sixteenth: Int?)
}

/**
 * The tune the flute tab records: a line of [TuneItem]s, one per key press. A note or a rest
 * is as long as its key was held, snapped to the writing pace ([TuneWriter.WRITING_PULSE], [lengthOf]); a breath has
 * no length. It is played back at the metronome's pulse, so the rhythm stays when the tempo
 * changes, with a short gap ([gapMs]) taken out of the end of each note so a repeated note is
 * heard twice. The time between presses is not recorded: a silence is only ever a rest the
 * child put there.
 *
 * Stored as one string, `"60:2,r:2,b,67:4,69:2:s"`: each note's key and its length in half beats, a
 * rest as `r` and its length, a breath as `b`, and a third field `s` on a note joined to the one
 * before (since 2026-11-16; older builds ignore it and keep the note). A sixteenth (since 2026-11-25)
 * is an eighth's value with a last field `16`, `60:1:16`, `60:1:s:16`, `r:1:16`: every string written
 * before reads and saves unchanged, and an older build reads a sixteenth as an eighth and drops nothing
 * (a short-lived format: the next change writes MusicXML). The decoder is lenient:
 * entries it cannot read are dropped, any other field after the length is ignored, a join is kept only where
 * the step before is a note, and a note length above
 * [NoteLength.WHOLE]'s is a held time in milliseconds from before lengths were snapped (never
 * under 300), turned into a length at the tempo given, never a sixteenth. Older builds drop rests and breaths.
 */
object Tune {
    /** Far beyond what a child makes on purpose; rests and breaths count too. A press at the cap sounds but is not added. */
    const val MAX_NOTES = 200

    /** The silence after each note, never more than a quarter of it. */
    private const val GAP_MS = 80L

    private const val NOTE_SEPARATOR = ","
    private const val FIELD_SEPARATOR = ":"
    private const val REST = "r"
    private const val BREATH = "b"
    private const val JOINED = "s"
    private const val SIXTEENTH_MARK = "16"

    /** How long a note of [length] lasts at [pulse], gap included, in ms. */
    fun durationMs(length: NoteLength, pulse: Pulse): Long = durationMs(length.sixteenths, pulse)

    /** How long a note [sixteenths] long lasts at [pulse], gap included, in ms: a tie run's whole length (since 2026-11-25). */
    fun durationMs(sixteenths: Int, pulse: Pulse): Long = (sixteenths * pulse.sixteenthMs).roundToLong()

    /** The silence at the end of a note lasting [durationMs]. */
    fun gapMs(durationMs: Long): Long = minOf(GAP_MS, durationMs / 4)

    /** The length a key held for [heldMs] at [pulse] makes. */
    fun lengthOf(heldMs: Long, pulse: Pulse): NoteLength = NoteLength.ofBeats(heldMs / pulse.quarterMs)

    /**
     * The ms after the press at which a held key's note grows to its next length at [pulse],
     * rounded up, so the length shown while the key is held never runs ahead of [lengthOf].
     */
    fun growAtMs(pulse: Pulse): List<Long> = NoteLength.GROW_AT_BEATS.map { ceil(it * pulse.quarterMs).toLong() }

    /**
     * The tune as Play plays it at [pulse], a [PlayStep] per note and rest; a breath takes no
     * time and gives none. A click falls on every [Pulse.sixteenthsPerClick]th sixteenth counted
     * from the start of the tune (the first with the first step).
     */
    fun playSteps(items: List<TuneItem>, pulse: Pulse): List<PlayStep> {
        var startsAt = 0 // sixteenths from the start of the tune to this step
        return items.mapIndexedNotNull { index, item ->
            val length = item.length ?: return@mapIndexedNotNull null
            val duration = durationMs(length, pulse)
            val clicks = (0 until length.sixteenths).filter { (startsAt + it) % pulse.sixteenthsPerClick == 0 }
            // A note the next note is joined to goes on into it: no end, no gap.
            val goesOn = Joins.goesOn(items, index)
            val inside = clicks.filter { it > 0 }.map { PlayStep.Moment((it * pulse.sixteenthMs).roundToLong(), it) } +
                listOfNotNull(if (item is TuneNote && !goesOn) PlayStep.Moment(duration - gapMs(duration), null) else null)
            startsAt += length.sixteenths
            val note = item as? TuneNote
            val joined = note?.joined == true
            PlayStep(
                index, note?.midi, duration, clickAtStart = clicks.firstOrNull() == 0, inside.sortedBy { it.atMs },
                joined = joined,
                tied = joined && (items.getOrNull(index - 1) as? TuneNote)?.midi == note.midi,
            )
        }
    }

    /**
     * Keeps only the flute's notes ([FluteRange.midiRange], the black ones too since 2026-11-16), every rest, and a breath unless the
     * step before it is already one, then caps the count; last, a note's join is dropped where the
     * step before it is not a note (the first step, after a rest or a breath), so no slur hangs.
     */
    fun sanitize(items: List<TuneItem>): List<TuneItem> = items
        .filter { it !is TuneNote || it.midi in FluteRange.midiRange }
        .fold(mutableListOf<TuneItem>()) { kept, item ->
            if (item != TuneBreath || kept.lastOrNull() != TuneBreath) kept += item
            kept
        }
        .take(MAX_NOTES)
        .let { kept ->
            kept.mapIndexed { index, item ->
                if (item is TuneNote && item.joined && kept.getOrNull(index - 1) !is TuneNote) item.copy(joined = false) else item
            }
        }

    fun encode(items: List<TuneItem>): String = items.joinToString(NOTE_SEPARATOR) {
        when (it) {
            is TuneNote -> "${it.midi}$FIELD_SEPARATOR${stored(it.length)}" + (if (it.joined) "$FIELD_SEPARATOR$JOINED" else "") + marked(it.length)
            is TuneRest -> "$REST$FIELD_SEPARATOR${stored(it.length)}" + marked(it.length)
            TuneBreath -> BREATH
        }
    }

    /** A length's stored value, in half beats: a sixteenth as an eighth's, which [marked] tells apart. */
    private fun stored(length: NoteLength): Int = maxOf(1, length.sixteenths / 2)

    /** The last field a sixteenth carries ([SIXTEENTH_MARK]); none for any other length. */
    private fun marked(length: NoteLength): String = if (length == NoteLength.SIXTEENTH) "$FIELD_SEPARATOR$SIXTEENTH_MARK" else ""

    /** Reads a stored tune; old held times in ms become lengths at [legacyBpm]. */
    fun decode(text: String, legacyBpm: Int): List<TuneItem> = sanitize(
        text.split(NOTE_SEPARATOR).mapNotNull { entry ->
            val fields = entry.split(FIELD_SEPARATOR).map(String::trim)
            if (fields[0] == BREATH) return@mapNotNull TuneBreath
            if (fields.size < 2) return@mapNotNull null
            val value = fields[1].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            val after = fields.drop(2)
            val sixteenth = value == 1 && SIXTEENTH_MARK in after
            if (fields[0] == REST) return@mapNotNull TuneRest(if (sixteenth) NoteLength.SIXTEENTH else NoteLength.ofHalfBeats(value))
            val midi = fields[0].toIntOrNull() ?: return@mapNotNull null
            val length = when {
                sixteenth -> NoteLength.SIXTEENTH
                value <= NoteLength.WHOLE.sixteenths / 2 -> NoteLength.ofHalfBeats(value)
                // Held when a beat was always a quarter note, snapped on the lengths of then: never a sixteenth.
                else -> lengthOf(value.toLong(), Pulse(legacyBpm)).coerceAtLeast(NoteLength.EIGHTH)
            }
            TuneNote(midi, length, joined = JOINED in after)
        },
    )
}
