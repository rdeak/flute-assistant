// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

/**
 * The values a piece of a step is drawn in, each its [duration] (a [Duration] since 2026-11-26), shortest first: the six
 * lengths a hold makes (`HoldLength`) and the dotted eighth and dotted quarter, which only a split draws (the dotted quarter
 * since 2026-11-25, spec `2026-11-25-held-note-over-bar-design.md`; the dotted eighth with the sixteenths the same day,
 * spec `2026-11-25-flute-sixteenths-design.md`): a hold never writes one, and the stored string never holds one. Each is a
 * MusicXML note type, with a dot when [dotted]. Was `DrawnLength` until 2026-11-26.
 */
enum class NoteValue(val duration: Duration, val dotted: Boolean = false) {
    SIXTEENTH(Duration.SIXTEENTH),
    EIGHTH(Duration.EIGHTH),
    DOTTED_EIGHTH(Duration.EIGHTH + Duration.SIXTEENTH, dotted = true),
    QUARTER(Duration.QUARTER),
    DOTTED_QUARTER(Duration.QUARTER + Duration.EIGHTH, dotted = true),
    HALF(Duration.HALF),
    DOTTED_HALF(Duration.HALF + Duration.QUARTER, dotted = true),
    WHOLE(Duration.WHOLE),
}

/** A beam's value on one piece at one level, as MusicXML writes it (`<beam number="2">`; since 2026-11-25). */
enum class BeamValue { BEGIN, CONTINUE, END, FORWARD_HOOK, BACKWARD_HOOK }
