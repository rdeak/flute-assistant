// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Play's loudness a note (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Play"; plan Task 8, "Levels' walk"). */
class LevelsTest {

    private val of = Levels.OF
    private fun LineItem.with(marks: Marks): LineItem = when (this) {
        is Sounding -> copy(marks = marks)
        is Silence -> copy(marks = marks)
        Breath -> this
    }

    private fun note(loudness: Loudness? = null, hairpin: Hairpin? = null, accent: Boolean = false) =
        n(60, 4).with(Marks(articulations = if (accent) setOf(Articulation.ACCENT) else emptySet(), loudness = loudness, hairpin = hairpin))

    private fun assertLevels(expected: List<Float>, actual: List<Float>?) {
        assertEquals(expected.size, actual!!.size)
        expected.zip(actual).forEachIndexed { i, (e, a) -> assertEquals("item $i", e, a, 1e-5f) }
    }

    @Test
    fun `no loudness hairpin or accent gives null`() {
        assertNull(Levels.of(listOf(n(60, 4), s(4), Breath, n(62, 4))))
        val staccatoAndFermata = listOf(n(60, 4).with(Marks(setOf(Articulation.STACCATO, Articulation.TENUTO), fermata = true)))
        assertNull(Levels.of(staccatoAndFermata))
    }

    @Test
    fun `an unmarked note before the first mark plays mf`() {
        assertLevels(listOf(of.getValue(Loudness.MF), of.getValue(Loudness.P)), Levels.of(listOf(note(), note(Loudness.P))))
    }

    @Test
    fun `a loudness holds until the next`() {
        val p = of.getValue(Loudness.P)
        val f = of.getValue(Loudness.F)
        assertLevels(listOf(p, p, p, p, f, f), Levels.of(listOf(note(Loudness.P), note(), s(4), note(), note(Loudness.F), note())))
    }

    @Test
    fun `a crescendo to f moves note by note`() {
        val p = of.getValue(Loudness.P)
        val f = of.getValue(Loudness.F)
        // Four notes from p, the hairpin's own included, then f: note k at p + (f - p) * k / 4.
        val line = listOf(note(Loudness.P, Hairpin.CRESCENDO), note(), note(), note(), note(Loudness.F))
        assertLevels(listOf(p, p + (f - p) / 4, p + (f - p) / 2, p + (f - p) * 3 / 4, f), Levels.of(line))
        // A rest inside it is no note of it.
        val withRest = listOf(note(Loudness.P, Hairpin.CRESCENDO), s(4), note(), note(Loudness.F))
        val levels = Levels.of(withRest)!!
        assertEquals(p, levels[0], 1e-5f)
        assertEquals(p + (f - p) / 2, levels[2], 1e-5f)
        assertEquals(f, levels[3], 1e-5f)
    }

    @Test
    fun `a hairpin with no end mark reaches two steps by its last note and stays`() {
        val p = of.getValue(Loudness.P)
        val mf = of.getValue(Loudness.MF)
        // Three notes from p to mf, two steps up, the last at mf; a hairpin after it starts from mf.
        val line = listOf(note(Loudness.P, Hairpin.CRESCENDO), note(), note(), note(hairpin = Hairpin.DIMINUENDO), note())
        val levels = Levels.of(line)!!
        assertEquals(p, levels[0], 1e-5f)
        assertEquals((p + mf) / 2, levels[1], 1e-5f)
        assertEquals(mf, levels[2], 1e-5f)
        assertEquals("the next hairpin starts where this one reached", mf, levels[3], 1e-5f)
        assertEquals("two steps down from mf, by its last note", of.getValue(Loudness.P), levels[4], 1e-5f)
        // At the tune's end, a diminuendo from mf with nothing after it ends at p and stays.
        val toEnd = Levels.of(listOf(note(hairpin = Hairpin.DIMINUENDO), note(), note()))!!
        assertEquals(of.getValue(Loudness.P), toEnd[2], 1e-5f)
        // Two steps up from f is ff, no further.
        val top = Levels.of(listOf(note(Loudness.F, Hairpin.CRESCENDO), note()))!!
        assertEquals(of.getValue(Loudness.FF), top[1], 1e-5f)
    }

    // A level is where a note starts: a hairpin over one note starts at the level before it and the next note at the next
    // mark. Between the two it swells within the note ([Levels.swells], the user's yes of 2026-12-10; until then it was
    // heard only as the step, and on the last note not at all).
    @Test
    fun `a hairpin over one note starts at its level, the next note at the next mark`() {
        val p = of.getValue(Loudness.P)
        val f = of.getValue(Loudness.F)
        assertLevels(listOf(p, f), Levels.of(listOf(note(Loudness.P, Hairpin.CRESCENDO), note(Loudness.F))))
        assertLevels(listOf(f, p), Levels.of(listOf(note(Loudness.F), note(Loudness.P, Hairpin.CRESCENDO))))
    }

    @Test
    fun `a hairpin over one note swells within it to the next mark, or two steps on`() {
        val p = of.getValue(Loudness.P)
        val mf = of.getValue(Loudness.MF)
        val f = of.getValue(Loudness.F)
        assertEquals(mapOf(0 to f), Levels.swells(listOf(note(Loudness.P, Hairpin.CRESCENDO), note(Loudness.F))))
        assertEquals(mapOf(0 to p), Levels.swells(listOf(note(Loudness.F, Hairpin.DIMINUENDO), note(Loudness.P))))
        // On the last note, two steps on: p to mf.
        assertEquals(mapOf(1 to mf), Levels.swells(listOf(note(Loudness.F), note(Loudness.P, Hairpin.CRESCENDO))))
        // A rest after it is still one note's hairpin; an accent starts it higher and it swells to the same level.
        assertEquals(mapOf(0 to f), Levels.swells(listOf(note(Loudness.P, Hairpin.CRESCENDO, accent = true), s(4), note(Loudness.F))))
    }

    @Test
    fun `no swell for a hairpin over several notes, one that goes nowhere, or a tune with none`() {
        assertEquals(emptyMap<Int, Float>(), Levels.swells(listOf(note(Loudness.P, Hairpin.CRESCENDO), note(), note(Loudness.F))))
        assertEquals(emptyMap<Int, Float>(), Levels.swells(listOf(note(Loudness.FF, Hairpin.CRESCENDO))))
        // Accented, p starts at mp: a crescendo ending at mp has nowhere to go.
        assertEquals(emptyMap<Int, Float>(), Levels.swells(listOf(note(Loudness.P, Hairpin.CRESCENDO, accent = true), note(Loudness.MP))))
        assertEquals(emptyMap<Int, Float>(), Levels.swells(listOf(note(Loudness.P), note(Loudness.F))))
        assertEquals(emptyMap<Int, Float>(), Levels.swells(listOf(note(), note())))
    }

    @Test
    fun `an accent is one level up and ff stays ff`() {
        val line = listOf(note(accent = true), note(Loudness.FF, accent = true), note(Loudness.P, Hairpin.CRESCENDO), note(accent = true), note(Loudness.F))
        val levels = Levels.of(line)!!
        assertEquals("mf accented is f", of.getValue(Loudness.F), levels[0], 1e-5f)
        assertEquals(of.getValue(Loudness.FF), levels[1], 1e-5f)
        // Halfway from p to f is between mp and mf: the next named level above is mf.
        assertEquals(of.getValue(Loudness.MF), levels[3], 1e-5f)
    }

    @Test
    fun `levels stay within pp and ff`() {
        val random = Random(20261209)
        val lowest = of.getValue(Loudness.PP)
        val highest = of.getValue(Loudness.FF)
        repeat(500) { run ->
            val items = List(1 + random.nextInt(30)) {
                val marks = Marks(
                    articulations = if (random.nextInt(4) == 0) setOf(Articulation.ACCENT) else emptySet(),
                    loudness = if (random.nextInt(4) == 0) Loudness.entries.random(random) else null,
                    hairpin = if (random.nextInt(3) == 0) Hairpin.entries.random(random) else null,
                )
                when (random.nextInt(6)) {
                    0 -> s(4).with(marks.copy(articulations = emptySet()))
                    1 -> Breath
                    else -> n(60 + random.nextInt(24), 1 + random.nextInt(16)).with(marks)
                }
            }
            // A hairpin's ends erased: the loudness marks after the first hairpin taken off, so it runs to the end.
            val erased = items.mapIndexed { i, item ->
                val first = items.indexOfFirst { it.marks.hairpin != null }
                if (first in 0 until i) item.with(item.marks.copy(loudness = null)) else item
            }
            for (line in listOf(items, erased)) {
                val levels = Levels.of(line) ?: continue
                assertEquals(line.size, levels.size)
                assertTrue("run $run: $levels", levels.all { it in lowest..highest })
            }
        }
    }
}
