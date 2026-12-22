// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.listen.Fade
import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.HearingTracker
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import kotlin.random.Random

/**
 * The rules of Hold, the notes tab's third game (spec `docs/superpowers/specs/2026-11-27-notes-hold-balloon-design.md`):
 * one microphone frame in, the state after it out. A balloon in the note's color waits for its note; it grows while
 * the note sounds, at one steady speed whatever the loudness, and pops once it has sounded a full bar.
 *
 * Its time is the frames' own (`PitchFrame.hopMs` added up), so a recorded round replays as the phone ran it. Which note
 * sounds, when one begins and when it ends is the [tracker]'s, with its default rules, as in Listen to me.
 *
 * - **One unbroken stretch.** A stretch starts on the frame the tracker reports the balloon's note beginning (a fresh
 *   start or a step to it): the note itself in its own octave, or the semitone above locked within
 *   [HoldRules.highCents] of it, the right fingering blown high. Its clock adds every later frame's hop while the note
 *   goes on sounding. The same note begun again with no gap (a tongue, a breath's dip) goes on; a drift to the semitone
 *   above or below and back is the same note (tuning is not judged). When the note stops sounding before the balloon is full, a balloon that grew loses
 *   its air ([HoldPhase.DROPPED]); a wrong note or octave before anything grew is no drop.
 * - **What is heard instead.** Another note or octave sounding shows beside the balloon ([HoldState.heard]) and the line
 *   says what to change: the octave above gentler air, below faster air, another note the fingers. The line stays
 *   [HoldRules.breathMs] after that note ends, as the line that says why a balloon dropped does.
 * - **The length**: every balloon asks a full bar, [HoldRules.beats] beats of [HoldRules.beatMs] (four at 60), a retry
 *   too (the user after the child's first test, 2026-11-28; a climb from two beats until then). Every balloon filled
 *   gives its note a balloon for good ([HoldState.flown]).
 * - **After a flight** the balloon pops, and its confetti falls for [HoldRules.letGoMs] (the child's idea at her first
 *   test); then the next is up, another note unless one is
 *   chosen, and the line says "Breathe in" for [HoldRules.breathMs]. After [HoldRules.roundLength] flights the round is
 *   over instead and frames change nothing more.
 * - **After a drop** the balloon is the retry at once: the same note, as long, the rings she filled kept until it
 *   grows again; it shrinks for [HoldRules.dropMs] and then waits. The line that says why stands [HoldRules.breathMs].
 * - **A note begun after the balloon appeared.** A note still sounding from before never grows it. A note of the next
 *   balloon begun while the last floats away grows it from the frame it appears, its clock at zero, if it still sounds;
 *   the last balloon's note held on into the next is no wrong note for it (no bubble, no hint) until it stops or changes.
 * - **Pushed** (the user's idea, the numbers from the recordings): [HoldRules.pushFrames] counted frames in a row each
 *   at least [HoldRules.pushLevel] louder and [HoldRules.pushCents] sharper than the note began (the medians of its
 *   counted frames after the attack). A remark only: the balloon trembles and keeps growing, the line says gentler
 *   air, nothing is kept against her. It ends after as many counted frames in a row that fail either.
 * - **Out of air**: a balloon whose note faded away into silence ([Fade], Listen to me's rule, judged before the note's
 *   last [HoldRules.fadeTail] frames, the window's and the room's) says so in place of "too short".
 * - **Sound with no note** while the balloon waits: the tuner's own two lines ([HearingTracker]) in place of "Play and
 *   hold" or "Breathe in".
 * - **The microphone closed** under a growing balloon ([stopped]): it waits again, empty, and is no retry for it.
 *
 * [notes]: Pick's chosen notes, never empty. [flown]: what was kept. [tracker]: the view model's own, so the
 * room's floor it learned goes from one round to the next. [previous]: the note on screen before, which the first
 * balloon is not (unless one note is chosen). Plain Kotlin, no clock.
 */
class HoldGame(
    private val notes: Set<Int>,
    flown: Set<Int>,
    private val random: Random,
    val rules: HoldRules = HoldRules(),
    private val tracker: NoteOnsetTracker = NoteOnsetTracker(),
    previous: Int? = null,
) {
    var state: HoldState = HoldState(
        midi = Phrases.anyBut(notes, avoid = previous, random),
        beats = rules.beats,
        fullMs = rules.beats * rules.beatMs,
        flown = flown,
    )
        private set

    /** The tracker's answer to the last frame: what a recording of the round keeps beside the state. */
    var result: NoteOnsetTracker.Result? = null
        private set

    /** The round's time: every frame's hop added up. */
    private var nowMs = 0.0

    /** The stretch that grows the balloon; null while none does. */
    private var stretch: Stretch? = null

    /** The pitch the sounding note locked at, from its onset: whether a semitone above is the balloon's note blown high. */
    private var lockHz: Double? = null

    /** The last line that said why (a drop's cause, or a hint for another note) and when it was last true. */
    private var why: HoldLine? = null
    private var whyMs = 0.0

    /** When the balloon was let go, and the note of the one that comes next (drawn as it is let go). */
    private var flownMs = 0.0
    private var next = state.midi

    /** Whether the next balloon's note began while the last floated away, and sounds on. */
    private var begunInLetGo = false

    /**
     * The note sounding when the balloon appeared, the last balloon's held on (not grown into this one): no wrong note,
     * since how long she holds past full is never judged. It ends with the silence or with another note begun; the same
     * note begun again (a breath's dip, a re-tongue, which the tracker reports as an onset) is still the one held on.
     */
    private var heldOver: Int? = null

    /** When the balloon on screen appeared after a flight, so "Breathe in" stands; null once it grew or dropped. */
    private var breathFromMs: Double? = null

    /** When the balloon dropped: it shrinks for [HoldRules.dropMs]. */
    private var droppedMs = 0.0

    private val hearing = HearingTracker()

    /** What the hearing tracker made of the last frame: sound with no note, or [Hearing.CLEAR]. */
    private var hears = Hearing.CLEAR

    /**
     * One stretch of the balloon's note: its clock, the level of every frame from its start (for the fade), and whether
     * it is pushed: its counted frames so far, the first ones after the attack ([start]), the level and pitch it began
     * at, and the counted frames in a row that would change [pushed].
     */
    private class Stretch {
        var heldMs = 0.0
        val levels = mutableListOf<Float>()
        var counted = 0
        val start = mutableListOf<PitchFrame>()
        var beganLevel: Float? = null
        var beganHz: Double? = null
        var inRow = 0
        var pushed = false
        var pushedMs = 0.0
    }

    fun onFrame(frame: PitchFrame): HoldState {
        if (state.roundOver) return state
        nowMs += frame.hopMs
        val result = tracker.onFrame(frame)
        this.result = result
        hears = hearing.onFrame(frame.level, result.decision)
        result.onset?.let { lockHz = result.lockHz }
        if (tracker.sounding == null || result.onset?.let { it.midi != heldOver } == true) heldOver = null
        if (state.phase == HoldPhase.DROPPED && nowMs + EPSILON >= droppedMs + rules.dropMs) {
            state = state.copy(phase = HoldPhase.WAITING)
        }
        when (state.phase) {
            HoldPhase.WAITING, HoldPhase.DROPPED -> result.onset?.let { if (isOwn(it.midi, result.lockHz)) begin(frame, result.decision) }
            HoldPhase.GROWING -> grow(frame, result)
            HoldPhase.FLOWN -> floatAway(frame, result)
        }
        if (state.roundOver) return state
        val heard = heard()
        state = state.copy(heard = heard, line = line(heard))
        return state
    }

    /**
     * The microphone closed under the balloon (the picker opened, the app put away; since 2026-12-22): a growing balloon
     * waits again, empty and as it was before its note began, a retry only if it had dropped before, and the tracker
     * forgets the note, so the one held on as the microphone opens again is a note begun. Nothing she played ended it:
     * left growing, it dropped as "too short" on the first frame heard after the microphone opened again. A balloon that
     * waits, shrinks or has popped is as it was, and so is a round that is over.
     */
    fun stopped(): HoldState {
        if (state.roundOver || state.phase != HoldPhase.GROWING) return state
        stretch = null
        tracker.reset()
        lockHz = null
        heldOver = null
        state = state.copy(phase = HoldPhase.WAITING, heldMs = 0.0, pushed = false, pushedMs = 0.0, heard = null, line = HoldLine.PLAY)
        return state
    }

    /** The balloon's note began on this frame: a stretch starts, its clock at zero. */
    private fun begin(frame: PitchFrame, decision: FrameDecision) {
        val stretch = Stretch().also { it.levels += frame.level }
        this.stretch = stretch
        judgePush(stretch, frame, decision)
        why = null
        breathFromMs = null
        state = state.copy(phase = HoldPhase.GROWING, heldMs = 0.0, pushed = false, pushedMs = 0.0)
    }

    /**
     * Whether the stretch is pushed after [frame]: a counted frame (one the tracker took, [decision]) of the attack is
     * passed over, the next [HoldRules.startFrames] say how it began, and after them each says louder and sharper or not.
     */
    private fun judgePush(stretch: Stretch, frame: PitchFrame, decision: FrameDecision) {
        val hz = frame.frequency
        if (hz == null || (decision != FrameDecision.SHOWN && decision != FrameDecision.UNSTEADY)) return
        val index = stretch.counted++
        val level = stretch.beganLevel
        val began = stretch.beganHz
        if (level == null || began == null) {
            if (index >= rules.startSkip) stretch.start += frame
            if (stretch.start.size == rules.startFrames) {
                stretch.beganLevel = stretch.start.map { it.level }.sorted()[rules.startFrames / 2]
                stretch.beganHz = stretch.start.mapNotNull { it.frequency }.sorted()[rules.startFrames / 2]
            }
            return
        }
        val up = frame.level >= level + rules.pushLevel && NoteMath.centsApart(hz, began) >= rules.pushCents
        stretch.inRow = if (up != stretch.pushed) stretch.inRow + 1 else 0
        if (stretch.inRow >= rules.pushFrames) {
            stretch.pushed = up
            stretch.inRow = 0
        }
    }

    /**
     * A frame while the balloon floats away: the next balloon's note begun now is kept (and forgotten when it stops), and
     * after [HoldRules.letGoMs] the next balloon is up, or the round is over.
     */
    private fun floatAway(frame: PitchFrame, result: NoteOnsetTracker.Result) {
        result.onset?.let { begunInLetGo = isOwn(it.midi, result.lockHz, balloon = next) }
        if (tracker.sounding == null) begunInLetGo = false
        if (nowMs + EPSILON < flownMs + rules.letGoMs) return
        if (state.flights.size >= rules.roundLength) {
            state = state.copy(roundOver = true, heard = null, line = HoldLine.DONE)
            return
        }
        state = state.copy(
            midi = next,
            phase = HoldPhase.WAITING,
            heldMs = 0.0,
            retry = false,
            pushedMs = 0.0,
        )
        why = null
        breathFromMs = nowMs
        if (begunInLetGo && isOwn(tracker.sounding, lockHz)) begin(frame, result.decision)
        begunInLetGo = false
        heldOver = tracker.sounding.takeIf { stretch == null }
    }

    /** A frame of a growing balloon: on while its note sounds, let go when full, its air out when the note stopped. */
    private fun grow(frame: PitchFrame, result: NoteOnsetTracker.Result) {
        val stretch = stretch ?: return
        val sounding = tracker.sounding
        val goesOn = when (val onset = result.onset) {
            // No onset: the same note going on, or drifted past the halfway point to a neighbor (no new note: nobody played one).
            null -> sounding != null && sounding in state.midi - 1..state.midi + 1
            else -> isOwn(onset.midi, result.lockHz)
        }
        if (sounding == null || goesOn) stretch.levels += frame.level
        if (!goesOn) return drop(sounding, stretch)
        stretch.heldMs += frame.hopMs
        judgePush(stretch, frame, result.decision)
        if (stretch.pushed) stretch.pushedMs += frame.hopMs
        if (stretch.heldMs + EPSILON >= state.fullMs) return fly(stretch)
        state = state.copy(heldMs = stretch.heldMs, pushed = stretch.pushed, pushedMs = stretch.pushedMs)
    }

    /** Full: it pops, and gives its note its balloon; the next note is drawn. */
    private fun fly(stretch: Stretch) {
        this.stretch = null
        flownMs = nowMs
        begunInLetGo = false
        val s = state
        next = Phrases.anyBut(notes, avoid = s.midi, random)
        state = s.copy(
            phase = HoldPhase.FLOWN,
            heldMs = s.fullMs,
            pushed = false,
            pushedMs = stretch.pushedMs,
            flights = s.flights + Flight(s.midi, s.beats, firstTry = !s.retry),
            flown = s.flown + s.midi,
            flewThisRound = s.flewThisRound + s.midi,
        )
    }

    /**
     * The balloon's note stopped before it was full, to [sounding] (null: silence): the air goes out and the line says
     * why, out of air for a note that faded into silence. From this frame the balloon is the retry: the same note, as
     * long, the rings she filled kept.
     */
    private fun drop(sounding: Int?, stretch: Stretch) {
        this.stretch = null
        why = when {
            sounding != null -> other(sounding)
            Fade.faded(stretch.levels, gap = tracker.rules.onsetGapFrames + rules.fadeTail, ratio = rules.fadeRatio) -> HoldLine.OUT_OF_AIR
            else -> HoldLine.TOO_SHORT
        }
        whyMs = nowMs
        droppedMs = nowMs
        state = state.copy(
            phase = HoldPhase.DROPPED,
            retry = true,
            pushed = false,
            pushedMs = stretch.pushedMs,
        )
    }

    /**
     * Whether a note begun as [midi], locked at [hz], is the note of [balloon]: itself, or the semitone above locked
     * within [HoldRules.highCents] of it ([isOwnNote], shared with the scales game).
     */
    private fun isOwn(midi: Int?, hz: Double?, balloon: Int = state.midi): Boolean = isOwnNote(midi, hz, balloon, rules.highCents)

    /** Another note or octave sounding while the balloon does not grow; null when none does. */
    private fun heard(): Int? = tracker.sounding?.takeIf { state.phase != HoldPhase.GROWING && heldOver == null && !isOwn(it, lockHz) }

    /** What to change when [midi] sounds instead of the balloon's note. */
    private fun other(midi: Int): HoldLine = when (midi) {
        state.midi + 12 -> HoldLine.GENTLER_AIR
        state.midi - 12 -> HoldLine.FASTER_AIR
        else -> HoldLine.CHECK_FINGERS
    }

    /** The line after this frame, with [heard] sounding instead of the balloon's note. */
    private fun line(heard: Int?): HoldLine = when (state.phase) {
        HoldPhase.GROWING -> if (state.pushed) HoldLine.GENTLER_AIR else HoldLine.STEADY
        HoldPhase.FLOWN -> HoldLine.DONE
        HoldPhase.WAITING, HoldPhase.DROPPED -> {
            heard?.let { why = other(it); whyMs = nowMs }
            why?.takeIf { nowMs - whyMs < rules.breathMs }
                ?: unclear()
                ?: HoldLine.BREATHE.takeIf { breathFromMs?.let { nowMs - it < rules.breathMs } == true }
                ?: HoldLine.PLAY
        }
    }

    /** The tuner's line for sound with no note, while the balloon waits and nothing sounds; null for none. */
    private fun unclear(): HoldLine? = when {
        state.phase != HoldPhase.WAITING || tracker.sounding != null -> null
        else -> when (hears) {
            Hearing.QUIET_UNCLEAR -> HoldLine.COME_CLOSER
            Hearing.LOUD_UNCLEAR -> HoldLine.CLEAR_NOTE
            Hearing.CLEAR -> null
        }
    }

    private companion object {
        /** Room for a sum of frame hops to miss the length asked by a rounding error. */
        const val EPSILON = 1e-6
    }
}
