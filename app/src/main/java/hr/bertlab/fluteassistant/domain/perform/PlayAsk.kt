// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

/**
 * What Play asks of the sound at one moment (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`, "Hearing it"):
 * the flute's note struck, joined on or let go, a piano key struck or let go. A moment's asks are sent together, so
 * they start in one block of sound.
 */
sealed interface PlayAsk {
    /** The flute's note [midi] struck: the one sounding, if any, gives way. */
    data class FluteOn(val midi: Int) : PlayAsk

    /** The flute's sounding note moved to [midi] with no new attack (a slurred note). */
    data class FluteGlide(val midi: Int) : PlayAsk

    /** The flute's note let go. */
    data object FluteOff : PlayAsk

    /** The piano's key [midi] struck. */
    data class PianoOn(val midi: Int) : PlayAsk

    /** The piano's key [midi] let go. */
    data class PianoOff(val midi: Int) : PlayAsk
}
