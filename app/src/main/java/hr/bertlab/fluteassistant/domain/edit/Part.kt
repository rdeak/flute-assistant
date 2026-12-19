// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.perform.PlayAsk

/**
 * Whose notes the keys write (spec `2026-12-08-flute-piano-design.md`, "Writing it (stage 2)"): the flute's, as the app starts,
 * or the piano's, chosen with the instrument tabs on the writing card (the 🪈 | 🎹 toggle over the writing staff until
 * 2026-12-11). Not stored.
 */
enum class Part { FLUTE, PIANO }

/** The part a sound asked of the player is: the flute's notes and glides, the piano's keys. */
val PlayAsk.part: Part
    get() = when (this) {
        is PlayAsk.FluteOn, is PlayAsk.FluteGlide, PlayAsk.FluteOff -> Part.FLUTE
        is PlayAsk.PianoOn, is PlayAsk.PianoOff -> Part.PIANO
    }
