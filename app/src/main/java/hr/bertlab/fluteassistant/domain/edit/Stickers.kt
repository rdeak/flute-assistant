// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks

/** The sticker key's two groups (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Its second face"); logged as `note`, `loud`. */
enum class StickerGroup { NOTE, LOUD }

/** A sticker on the second face, in its group's order left to right: each writes exactly what it shows. */
enum class Sticker(val group: StickerGroup) {
    STACCATO(StickerGroup.NOTE),
    ACCENT(StickerGroup.NOTE),
    TENUTO(StickerGroup.NOTE),
    FERMATA(StickerGroup.NOTE),
    PP(StickerGroup.LOUD),
    P(StickerGroup.LOUD),
    MP(StickerGroup.LOUD),
    MF(StickerGroup.LOUD),
    F(StickerGroup.LOUD),
    FF(StickerGroup.LOUD),
    HAIRPIN(StickerGroup.LOUD),
}

/** A mark a sticker put on or took off, as `flute.mark` names it (`kind=` its name in lower case). */
enum class MarkKind { STACCATO, ACCENT, TENUTO, FERMATA, PP, P, MP, MF, F, FF, CRESCENDO, DIMINUENDO }

/**
 * What a sticker does to the marks on a step (spec, "The keys"): the same sticker again takes it off, a second loudness
 * replaces the first, the hairpin goes crescendo, then diminuendo, then off; on a rest staccato, accent and tenuto write
 * nothing.
 */
object Stickers {
    /** [marks] with [sticker] tapped on it; null when it writes nothing (staccato, accent or tenuto on a [rest]). */
    fun applied(marks: Marks, sticker: Sticker, rest: Boolean): Marks? {
        articulationOf(sticker)?.let { articulation ->
            if (rest) return null
            val on = articulation in marks.articulations
            return marks.copy(articulations = if (on) marks.articulations - articulation else marks.articulations + articulation)
        }
        loudnessOf(sticker)?.let { loudness -> return marks.copy(loudness = if (marks.loudness == loudness) null else loudness) }
        return when (sticker) {
            Sticker.FERMATA -> marks.copy(fermata = !marks.fermata)
            else -> marks.copy(
                hairpin = when (marks.hairpin) {
                    null -> Hairpin.CRESCENDO
                    Hairpin.CRESCENDO -> Hairpin.DIMINUENDO
                    Hairpin.DIMINUENDO -> null
                },
            )
        }
    }

    /** What [sticker] changed between [before] and [after]: the mark and whether it is on now. */
    fun change(before: Marks, after: Marks, sticker: Sticker): Pair<MarkKind, Boolean> {
        articulationOf(sticker)?.let { return MarkKind.valueOf(it.name) to (it in after.articulations) }
        return when (sticker) {
            Sticker.FERMATA -> MarkKind.FERMATA to after.fermata
            Sticker.HAIRPIN -> {
                val hairpin = after.hairpin ?: before.hairpin ?: Hairpin.DIMINUENDO
                MarkKind.valueOf(hairpin.name) to (after.hairpin != null)
            }
            else -> MarkKind.valueOf(sticker.name) to (after.loudness != null)
        }
    }

    private fun articulationOf(sticker: Sticker): Articulation? = when (sticker) {
        Sticker.STACCATO -> Articulation.STACCATO
        Sticker.ACCENT -> Articulation.ACCENT
        Sticker.TENUTO -> Articulation.TENUTO
        else -> null
    }

    private fun loudnessOf(sticker: Sticker): Loudness? = Loudness.entries.firstOrNull { it.name == sticker.name }
}
