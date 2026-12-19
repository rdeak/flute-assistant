// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

/**
 * What Play asks of the sound at one moment (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`, "Hearing it"):
 * the flute's note struck, joined on or let go, a piano key struck or let go. A moment's asks are sent together, so
 * they start in one block of sound.
 */
sealed interface PlayAsk {
    /**
     * The flute's note [midi] struck: the one sounding, if any, gives way. [level] is its loudness, a share of the part's
     * volume ([Levels], since 2026-12-09): 1 in a tune with no loudness mark, hairpin or accent, as before. With a [swell]
     * it grows or fades from there within itself.
     */
    data class FluteOn(val midi: Int, val level: Float = 1f, val swell: Swell? = null) : PlayAsk

    /**
     * The flute's sounding note moved to [midi] with no new attack (a slurred note), its loudness moving to [level], and
     * with a [swell] on from there.
     */
    data class FluteGlide(val midi: Int, val level: Float = 1f, val swell: Swell? = null) : PlayAsk

    /**
     * A hairpin over one note ([Levels.swells], since 2026-12-10): its level moves evenly to [to], a share of the part's
     * volume as a level is, over [ms], the time the note sounds (through a fermata's hold; to its end, or to the next step
     * when slurred on).
     */
    data class Swell(val to: Float, val ms: Long)

    /** The flute's note let go. */
    data object FluteOff : PlayAsk

    /** The piano's key [midi] struck. */
    data class PianoOn(val midi: Int) : PlayAsk

    /** The piano's key [midi] let go. */
    data class PianoOff(val midi: Int) : PlayAsk
}
