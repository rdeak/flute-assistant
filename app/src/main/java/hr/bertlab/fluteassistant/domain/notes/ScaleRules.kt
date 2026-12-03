// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.flute.TuneCheck
import hr.bertlab.fluteassistant.domain.listen.RuleTable
import hr.bertlab.fluteassistant.domain.listen.countRule
import hr.bertlab.fluteassistant.domain.listen.numberRule

/**
 * Every number the scales game applies (spec `docs/superpowers/specs/2026-12-03-notes-scales-game-design.md`, "How a round
 * plays"), one value, as Hold's [HoldRules] are: a debug build writes it into a round's log and a replay moves one rule
 * ([with]).
 *
 * [highCents]: the semitone above the wanted note locked this far over it is that note blown high (Listen to me's and
 * Hold's band). [strayMs]: how long another note must sound, from the frame the tracker reports it beginning, before it is
 * a wrong note (judged on the first steady frame that old: the frames are 42.7 ms apart, so 90 and 120 are three frames):
 * the flute's attack begins a semitone sharp and the detector can speak the lower octave at an onset, and such strays move
 * on to the wanted note or stop within it.
 *
 * 120 ms is the spec's starting value and the sweep of 2026-12-03 over the recorded runs left it (`StrayWindowSweepTest`,
 * the `sessions` skill, which says how to run it again): 34 recorded beat runs with marks and 37 Hold rounds,
 * under the scales game's tracker (smoothing 3), values 0 to 300. The tracker's own lock of three steady frames leaves
 * almost no attack stray to outlast: in the 37 Hold rounds 2 onsets of another note were followed by the balloon's note
 * within 300 ms, and neither had a steady frame after its onset (0 ms, at smoothing 5 too). Misses the phone's clock
 * placed (the step waited for within one of the step it put her in) on a step it marked as the right note, 2 of 233 judged
 * and 1 of 42 at the first try, are the same at every value from 0 to 300: a held B♭4 where A4 was wanted, a real wrong
 * note the phone put in the step before, and a G4 about 50 cents flat read as F♯4; neither is a stray. Misses it did not
 * place (one wandering run, the game two steps or more from where the clock had her) do fall with the window: 3 right-note
 * steps up to 60, 2 from 90 to 150, 1 from 180, the first-try one (an F4 held four or five rows where G4 was wanted) the
 * last to go: one point. Caught `OTHER` steps move too: of 21 the game waited for, 6 are caught up to 120 and 5 from 150;
 * of 134 Hold onsets of other notes that no balloon's note followed within 300 ms, 93 are judged at 60, 84 at 90 or 120,
 * 74 at 150, 61 at 240. The rule of the sweep (the smallest of 60, 90, 120, 150, 180 and 240 at or above the strays' 99th
 * percentile, 0 ms, at which the false misses stop falling and no `OTHER` step is lost) gives 60, but 60 judges a stray of
 * four or five hops, the window's reason, a wrong note: six of `ScaleGameTest`'s tests, written relative to this value,
 * fail at it. Five pin the window's purpose (a stray then silence is dropped; a stray of the next note, of the lower
 * octave, or that moves to the wanted note, for four or five hops, is no miss; a wrong note that really holds is a miss on
 * its own steady frame) and the sixth is the rules' literal pin of 120. The five weigh more than the one desynced step, so
 * 120 stays.
 *
 * [lowestSlip]: how far under the round's lowest note, in semitones, an onset may lie and still be her note (a slip of
 * this scale, judged as any other); one further under is neither credited nor a miss, as one outside the flute's range is.
 * Two, a whole tone (the ruling of 2026-12-03, from the sweep over the recorded runs): they named C4 to D4 in 13 places
 * across 7 of 79 recordings whose music never went below E4 (breath, humming or a voice, unsteady or steady, held 0.17 to
 * 1.8 s, long enough to pass the window). A scale whose lowest note is C4 to E4 stays open to such a voice at C4 or D4, since an onset up
 * to two semitones under the lowest note is kept (the recorded table has two rows with lowest 64 and a voice at 62).
 */
data class ScaleRules(
    val highCents: Double = TuneCheck.HIGH_CENTS,
    val strayMs: Double = 120.0,
    val lowestSlip: Int = 2,
) {
    /** Name and value of every rule, in the order a round's `session.rules` line has them after the tracker's. */
    fun fields(): List<Pair<String, String>> = TABLE.fields(this)

    /** These rules with the one named [name] set to [value]; an unknown name is refused. */
    fun with(name: String, value: Double): ScaleRules = TABLE.with(this, name, value)

    companion object {
        private val TABLE = RuleTable<ScaleRules>(
            numberRule("highCents", { it.highCents }) { r, v -> r.copy(highCents = v) },
            numberRule("strayMs", { it.strayMs }) { r, v -> r.copy(strayMs = v) },
            countRule("lowestSlip", { it.lowestSlip }) { r, v -> r.copy(lowestSlip = v) },
        )

        /** The names [with] knows. */
        val NAMES: Set<String> = TABLE.names
    }
}
