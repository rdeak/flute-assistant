// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.hairpins

/**
 * How loud Play sounds each note of a marked tune (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`,
 * "Play"): a level a note, a share of the part's volume. There is little room above today's level (the flute's peaks
 * reach the limiter's knee at the app's volume), so in a tune with any mark that changes loudness, ff takes today's level
 * and the rest stand under it; a tune with none plays as before ([of] gives null).
 */
object Levels {
    /** Each loudness as a share of the part's volume: first values, to be judged by ear on the A55's own speaker. */
    val OF: Map<Loudness, Float> = mapOf(
        Loudness.PP to 0.28f,
        Loudness.P to 0.4f,
        Loudness.MP to 0.55f,
        Loudness.MF to 0.7f,
        Loudness.F to 0.85f,
        Loudness.FF to 1f,
    )

    private val LOWEST = OF.getValue(Loudness.PP)
    private val HIGHEST = OF.getValue(Loudness.FF)

    /**
     * A level for each of [items] (a line in order; a rest's and a breath's are the level there, unused), or null when no
     * item has a loudness, a hairpin or an accent. From mf; a loudness mark sets the level from its item on. A hairpin
     * moves it note by note ([hairpins]: to the next item with a loudness mark or a hairpin, else to the end): note k of
     * its n notes plays k / n of the way to its end's loudness, or with no loudness at its end k / (n - 1) of the way to
     * two steps up (a crescendo) or down from where it started, which is the level after it. An accent plays at the next
     * named level above its own; ff stays ff.
     */
    fun of(items: List<LineItem>): List<Float>? = walk(items)?.levels

    /**
     * The notes of [items] that swell within themselves (since 2026-12-10, the user's yes to the test build's question): a
     * hairpin over one note, from the level [of] gives it to its hairpin's end, the next mark's level or two steps on (on
     * the last note too), by index. Empty when no hairpin is over one note, or the level would not move from where the
     * note starts, its accent counted (ff with a crescendo); a hairpin over more notes moves note by note, as before.
     */
    fun swells(items: List<LineItem>): Map<Int, Float> = walk(items)?.swells ?: emptyMap()

    /** What [walk] finds: a level a note, and the swells. */
    private class Walk(val levels: List<Float>, val swells: Map<Int, Float>)

    /** The one walk [of] and [swells] read, null for a tune with no loudness, hairpin or accent. */
    private fun walk(items: List<LineItem>): Walk? {
        val marked = items.any { it.marks.loudness != null || it.marks.hairpin != null || Articulation.ACCENT in it.marks.articulations }
        if (!marked) return null
        val spans = hairpins(items).associateBy { it.from }
        val swells = mutableMapOf<Int, Float>()
        val levels = FloatArray(items.size)
        var current = Loudness.MF
        var at = 0
        while (at < items.size) {
            items[at].marks.loudness?.let { current = it }
            val span = spans[at]
            if (span == null) {
                levels[at] = OF.getValue(current)
                at++
                continue
            }
            val end = span.to ?: items.size
            val endLoudness = span.to?.let { items[it].marks.loudness }
            val target = endLoudness ?: stepped(current, if (span.kind == Hairpin.CRESCENDO) 2 else -2)
            val notes = (at until end).filter { items[it] is Sounding }
            val from = OF.getValue(current)
            val to = OF.getValue(target)
            val parts = if (endLoudness != null) notes.size else maxOf(notes.size - 1, 1)
            for (i in at until end) levels[i] = from
            notes.forEachIndexed { k, i -> levels[i] = (from + (to - from) * k / parts).coerceIn(LOWEST, HIGHEST) }
            if (notes.size == 1) {
                val note = notes.single()
                val start = if (Articulation.ACCENT in items[note].marks.articulations) accented(from) else from
                if (to != start) swells[note] = to
            }
            if (endLoudness == null) current = target
            at = end
        }
        val withAccents = items.indices.map { i ->
            val level = levels[i]
            if (Articulation.ACCENT in items[i].marks.articulations) accented(level) else level
        }
        return Walk(withAccents, swells)
    }

    /** [loudness] moved [by] steps, within pp to ff. */
    private fun stepped(loudness: Loudness, by: Int): Loudness =
        Loudness.entries[(loudness.ordinal + by).coerceIn(0, Loudness.entries.size - 1)]

    /** The next named level above [level]; ff's stays ff. */
    private fun accented(level: Float): Float = OF.values.sorted().firstOrNull { it > level + 1e-4f } ?: HIGHEST
}
