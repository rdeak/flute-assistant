// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.flute.TuneCheck
import hr.bertlab.fluteassistant.domain.listen.Fade
import hr.bertlab.fluteassistant.domain.listen.RuleTable
import hr.bertlab.fluteassistant.domain.listen.countRule
import hr.bertlab.fluteassistant.domain.listen.levelRule
import hr.bertlab.fluteassistant.domain.listen.numberRule

/**
 * Every number Hold applies (spec `docs/superpowers/specs/2026-11-27-notes-hold-balloon-design.md`), one value, as the
 * tracker's `Rules` are: a debug build writes it into a round's log and a replay moves one rule ([with]). The spec's
 * numbers; each changes only from recorded rounds.
 *
 * [beatMs]: one beat, fixed (nothing sets it, the metronome tab is not read). [minBeats]..[maxBeats]: the lengths a
 * balloon asks, the staircase. [roundLength]: balloons in a round. [highCents]: the semitone above the balloon's note
 * locked this far over it is that note blown high (Listen to me's band). [pushLevel], [pushCents], [pushFrames]: a note
 * this much louder (0.075 of `PitchFrame.level`, 4.5 dB) and sharper than it began, for this many counted frames in a
 * row, is pushed; "as it began" is the median of its counted frames after the first [startSkip] (the tongue's attack),
 * [startFrames] of them. [fadeRatio]: the fade that says out of air ([Fade]), judged before the note's last [fadeTail]
 * frames, which are the analysis window's last half of the note and the room's echo (a note cut off in a lively room
 * sinks there too; `HoldPathTest` found it). [letGoMs]: a full balloon floats away this
 * long before the next is up; [dropMs]: a dropped one shrinks this long; [breathMs]: "Breathe in", or the line that
 * says why a balloon dropped, stands this long.
 */
data class HoldRules(
    val beatMs: Double = 1000.0,
    val minBeats: Int = 2,
    val maxBeats: Int = 4,
    val roundLength: Int = 5,
    val highCents: Double = TuneCheck.HIGH_CENTS,
    val pushLevel: Float = 0.075f,
    val pushCents: Double = 5.0,
    val pushFrames: Int = 3,
    val startSkip: Int = 3,
    val startFrames: Int = 6,
    val fadeRatio: Float = Fade.RATIO,
    val fadeTail: Int = 2,
    val letGoMs: Double = 1100.0,
    val dropMs: Double = 800.0,
    val breathMs: Double = 2000.0,
) {
    /** Name and value of every rule, in the order a round's `session.rules` line has them after the tracker's. */
    fun fields(): List<Pair<String, String>> = TABLE.fields(this)

    /** These rules with the one named [name] set to [value] (rounded for a count); an unknown name is refused. */
    fun with(name: String, value: Double): HoldRules = TABLE.with(this, name, value)

    companion object {
        private val TABLE = RuleTable<HoldRules>(
            numberRule("beatMs", { it.beatMs }) { r, v -> r.copy(beatMs = v) },
            countRule("minBeats", { it.minBeats }) { r, v -> r.copy(minBeats = v) },
            countRule("maxBeats", { it.maxBeats }) { r, v -> r.copy(maxBeats = v) },
            countRule("roundLength", { it.roundLength }) { r, v -> r.copy(roundLength = v) },
            numberRule("highCents", { it.highCents }) { r, v -> r.copy(highCents = v) },
            levelRule("pushLevel", { it.pushLevel }) { r, v -> r.copy(pushLevel = v) },
            numberRule("pushCents", { it.pushCents }) { r, v -> r.copy(pushCents = v) },
            countRule("pushFrames", { it.pushFrames }) { r, v -> r.copy(pushFrames = v) },
            countRule("startSkip", { it.startSkip }) { r, v -> r.copy(startSkip = v) },
            countRule("startFrames", { it.startFrames }) { r, v -> r.copy(startFrames = v) },
            levelRule("fadeRatio", { it.fadeRatio }) { r, v -> r.copy(fadeRatio = v) },
            countRule("fadeTail", { it.fadeTail }) { r, v -> r.copy(fadeTail = v) },
            numberRule("letGoMs", { it.letGoMs }) { r, v -> r.copy(letGoMs = v) },
            numberRule("dropMs", { it.dropMs }) { r, v -> r.copy(dropMs = v) },
            numberRule("breathMs", { it.breathMs }) { r, v -> r.copy(breathMs = v) },
        )

        /** The names [with] knows. */
        val NAMES: Set<String> = TABLE.names
    }
}
