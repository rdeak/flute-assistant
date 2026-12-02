// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The order a file's bars are played in, repeats written out in full (stage 2, spec "Reading and the check"). */
class RepeatsTest {
    private val plain = BarSigns()
    private val start = BarSigns(repeatStart = true)

    private fun end(times: Int = 2, endings: Set<Int> = emptySet(), start: Boolean = false) =
        BarSigns(repeatStart = start, repeatEnd = times, endings = endings)

    @Test
    fun `no signs - straight through`() = assertEquals(listOf(0, 1, 2), Repeats.order(listOf(plain, plain, plain)))

    @Test
    fun `a repeated passage is played twice`() = assertEquals(listOf(0, 1, 0, 1, 2), Repeats.order(listOf(start, end(), plain)))

    @Test
    fun `a repeat with no start goes back to the first bar`() = assertEquals(listOf(0, 1, 0, 1, 2), Repeats.order(listOf(plain, end(), plain)))

    @Test
    fun `first and second endings`() =
        assertEquals(listOf(0, 1, 0, 2, 3), Repeats.order(listOf(start, end(endings = setOf(1)), BarSigns(endings = setOf(2)), plain)))

    /** The Fife Book's Birdie Song: the repeat sign in the ending's second bar sent the walk back as if the passage were done. */
    @Test
    fun `a first ending of two bars is played once`() =
        assertEquals(
            listOf(0, 1, 2, 0, 3, 4),
            Repeats.order(listOf(start, BarSigns(endings = setOf(1)), end(endings = setOf(1)), BarSigns(endings = setOf(2)), BarSigns(endings = setOf(2)))),
        )

    /** The final review, I2: each ending under its own repeat sign at the default two; the endings' numbers count the passes. */
    @Test
    fun `three endings each under a repeat sign are all played`() =
        assertEquals(listOf(0, 1, 0, 2, 0, 3), Repeats.order(listOf(start, end(endings = setOf(1)), end(endings = setOf(2)), BarSigns(endings = setOf(3)))))

    @Test
    fun `an ending for the first two passes and a third`() =
        assertEquals(listOf(0, 1, 0, 1, 0, 2), Repeats.order(listOf(start, end(endings = setOf(1, 2)), BarSigns(endings = setOf(3)))))

    @Test
    fun `three times`() = assertEquals(listOf(0, 1, 0, 1, 0, 1), Repeats.order(listOf(start, end(times = 3))))

    @Test
    fun `D C al Fine`() =
        assertEquals(listOf(0, 1, 2, 3, 0, 1), Repeats.order(listOf(plain, BarSigns(fine = true), plain, BarSigns(daCapo = true))))

    @Test
    fun `after a D C no repeat is taken again`() =
        assertEquals(listOf(0, 1, 0, 1, 2, 3, 0, 1, 2), Repeats.order(listOf(start, end(), BarSigns(fine = true), BarSigns(daCapo = true))))

    @Test
    fun `after a D C only the last ending is played`() =
        assertEquals(
            listOf(0, 1, 0, 2, 3, 0, 2),
            Repeats.order(listOf(plain, end(endings = setOf(1)), BarSigns(endings = setOf(2), fine = true), BarSigns(daCapo = true))),
        )

    @Test
    fun `a jump cannot be walked`() = assertNull(Repeats.order(listOf(plain, BarSigns(jump = true))))

    @Test
    fun `a million times is cut`() = assertEquals(Repeats.MAX_BARS + 1, Repeats.order(listOf(start, end(times = 1_000_000)))?.size)

    /** A second repeat with no start sign goes back to the bar after the first one, as players read it. */
    @Test
    fun `a second repeat with no start goes back to the bar after the first`() =
        assertEquals(listOf(0, 1, 0, 1, 2, 3, 2, 3), Repeats.order(listOf(plain, end(), plain, end())))
}
