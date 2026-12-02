// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TestFrames
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Hand-made microphone frames for Hold's tests (the rules', the view model's): a flute's note held, and the quiet
 * between. Real sound is `HoldPathTest`'s.
 */
object HoldFrames {

    /** [ms] of [midi], [cents] off it, at a flute's [level] at the phone, every frame clear (probability 1). */
    fun tone(
        midi: Int,
        ms: Double,
        level: Float = 0.75f,
        cents: Double = 0.0,
        hopMs: Double = PitchFrame.DEFAULT_HOP_MS,
    ): List<PitchFrame> = List(count(ms, hopMs)) { PitchFrame(TestFrames.hz(midi, cents), 1.0, level, level, hopMs) }

    /** [ms] of the room between notes: no pitch, a quiet level. */
    fun quiet(ms: Double, hopMs: Double = PitchFrame.DEFAULT_HOP_MS): List<PitchFrame> =
        List(count(ms, hopMs)) { PitchFrame(null, 0.0, 0.05f, 0.05f, hopMs) }

    /** How many frames of [hopMs] make [ms]. */
    fun count(ms: Double, hopMs: Double = PitchFrame.DEFAULT_HOP_MS): Int = (ms / hopMs).roundToInt()

    /**
     * A Hold round over [notes] (the one [note] unless more are given), its balloons asking [beats] (the app's are a full
     * bar, four: most rules are shown on two, which is quicker to hear), with [flown] kept.
     */
    fun game(
        note: Int = 67,
        beats: Int = 2,
        flown: Set<Int> = emptySet(),
        notes: Set<Int> = setOf(note),
        rules: HoldRules = HoldRules(),
    ) = HoldGame(notes, flown, Random(1), rules.copy(beats = beats))
}

/** Every frame of [frames] heard in turn; the state after the last. */
fun HoldGame.hear(frames: List<PitchFrame>): HoldState {
    frames.forEach { onFrame(it) }
    return state
}

/** The state after each frame of [frames]. */
fun HoldGame.each(frames: List<PitchFrame>): List<HoldState> = frames.map { onFrame(it) }
