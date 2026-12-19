// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.edit.choose
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Hairpin.CRESCENDO
import hr.bertlab.fluteassistant.domain.score.Hairpin.DIMINUENDO
import hr.bertlab.fluteassistant.domain.score.HairpinSpan
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.hairpins
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Where a hairpin ends (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "A hairpin has no end of its own"): at the
 * next item with a loudness mark or a hairpin, else at the tune's end.
 */
class HairpinTest {
    private val cresc = Marks(hairpin = CRESCENDO)
    private val dim = Marks(hairpin = DIMINUENDO)
    private val forte = Marks(loudness = Loudness.F)

    @Test
    fun `a hairpin ends at the next loudness mark`() {
        assertEquals(listOf(HairpinSpan(0, 2, CRESCENDO)), hairpins(listOf(n(60, 4).copy(marks = cresc), n(62, 4), n(64, 4).copy(marks = forte), n(65, 4))))
        // One that starts with a loudness mark of its own runs on from it, the same way; a breath or a rest between changes nothing.
        val both = Marks(loudness = Loudness.P, hairpin = CRESCENDO)
        assertEquals(listOf(HairpinSpan(0, 3, CRESCENDO)), hairpins(listOf(n(60, 4).copy(marks = both), Breath, s(4), n(64, 4).copy(marks = forte))))
    }

    @Test
    fun `a hairpin ends at the next hairpin's start`() {
        assertEquals(
            listOf(HairpinSpan(0, 2, CRESCENDO), HairpinSpan(2, null, DIMINUENDO)),
            hairpins(listOf(n(60, 4).copy(marks = cresc), n(62, 4), n(64, 4).copy(marks = dim), n(65, 4))),
        )
    }

    @Test
    fun `a hairpin with nothing after runs to the end`() {
        assertEquals(listOf(HairpinSpan(0, null, CRESCENDO)), hairpins(listOf(n(60, 4).copy(marks = cresc), n(62, 4), n(64, 4))))
        assertEquals(emptyList<HairpinSpan>(), hairpins(listOf(n(60, 4).copy(marks = forte), n(62, 4))))
    }

    @Test
    fun `erasing the end mark carries the hairpin to the next or the end`() {
        val writer = ScoreWriter(score(n(60, 4).copy(marks = cresc), n(62, 4), n(64, 4).copy(marks = forte), n(65, 4), n(67, 4).copy(marks = forte)))
        assertEquals(listOf(HairpinSpan(0, 2, CRESCENDO)), hairpins(writer.tune))
        writer.choose(2)
        writer.erase()
        assertEquals(listOf(HairpinSpan(0, 3, CRESCENDO)), hairpins(writer.tune))
        writer.choose(3)
        writer.erase()
        assertEquals(listOf(HairpinSpan(0, null, CRESCENDO)), hairpins(writer.tune))
    }

    @Test
    fun `a hairpin on the last step runs to the end`() {
        assertEquals(listOf(HairpinSpan(1, null, DIMINUENDO)), hairpins(listOf(n(60, 4), n(62, 4).copy(marks = dim))))
    }
}
