// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.quiet
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.tone
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch

/**
 * Hand-made frames for the scales game's tests (the rules', the view model's), built on Hold's ([HoldFrames.tone],
 * [HoldFrames.quiet]). Real sound is `ScalePathTest`'s.
 */
object ScaleFrames {

    /** G4, a fresh install's tonic. */
    val G4 = Pitch(Letter.G, 0, 4)

    /** G major from G4 over one octave: a fresh install's scale, fifteen notes up and back. */
    val G_MAJOR = Scale(G4, Mode.MAJOR, Span.OCTAVE, Shape.SCALE)

    /** A round over [scale] (G major unless named otherwise) under [rules], its tracker the game's own ([ScaleGame.newTracker]). */
    fun game(scale: Scale = G_MAJOR, rules: ScaleRules = ScaleRules()) = ScaleGame(ScaleNotes.of(scale), rules)

    /** [frames] hops of the engine's: how long a stray sounds, counted as the tracker counts it. */
    fun hops(frames: Int): Double = frames * PitchFrame.DEFAULT_HOP_MS

    /** [notes] each held [ms] and tongued: [gapMs] of the room after each, long enough for the tracker to end the note. */
    fun tongued(notes: List<Pitch>, ms: Double = 300.0, gapMs: Double = 100.0): List<PitchFrame> =
        notes.flatMap { tone(it.midi, ms) + quiet(gapMs) }

    /** [notes] each held [ms], slurred: each straight on from the one before. */
    fun slurred(notes: List<Pitch>, ms: Double = 300.0): List<PitchFrame> = notes.flatMap { tone(it.midi, ms) }
}

/** Every frame of [frames] heard in turn; the state after the last. */
fun ScaleGame.hear(frames: List<PitchFrame>): ScaleState {
    frames.forEach { onFrame(it) }
    return state
}
