// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A piano that goes on long after the flute (or with the flute wiped) is one rest in Play's line, one item of the staff's
 * row: Compose cannot lay out an item wider than 262,143 px (the final review of 2026-12-09, its finding 1). The longest
 * piano the reader keeps and the keys write, one that ends at [PianoPart.MAX_END_QUARTERS], must make a step under that in
 * every time signature, at the running staff's largest scale (4/3, upright and on its side) on the densest phones (4 px a dp).
 */
class PianoTailWidthTest {
    @Test
    fun `the longest piano the reader keeps makes a step Compose can lay out, in every time signature`() {
        for (time in TimeSignature.entries) {
            // A part that ends where a note begun just before the limit and sixteen whole notes long would end.
            val quarters = PianoPart.MAX_END_QUARTERS
            val piano = PianoPart.of(
                listOf(PianoNote(Pitch.of(60), PianoTime.ZERO, PianoTime(PianoTime.PER_QUARTER), Hand.UPPER)),
                end = PianoTime(quarters * PianoTime.PER_QUARTER),
            )
            val played = Performance.scoreToPlay(Score(time = time, piano = piano))
            val widest = StaffLine.of(played).marks.maxOf { StaffGeometry.markWidth(it) }
            val px = widest * RunningStaffScale * DENSEST
            assertTrue("$time: $quarters quarters make a step of $widest dp, $px px", px <= COMPOSE_MOST * 0.95f)
        }
    }

    private companion object {
        /** The most pixels a laid-out item may be wide (Compose's `Constraints`: 18 bits). */
        const val COMPOSE_MOST = 262_143f

        /** The densest phones' pixels a dp (640 dpi). */
        const val DENSEST = 4f
    }
}
