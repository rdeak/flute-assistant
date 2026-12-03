// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.tuner.FluteRange

/**
 * The rules of the scales game, the notes tab's fourth (spec `docs/superpowers/specs/2026-12-03-notes-scales-game-design.md`,
 * "How a round plays"): one microphone frame in, the state after it out. She plays a scale or an arpeggio from memory, up
 * and back ([notes], `ScaleNotes.of`), and the game waits for each note. Nothing is judged but which note: not how long,
 * the pauses, breaths, tongued or slurred, loudness, or tuning within the semitone.
 *
 * Its time is the frames' own (`PitchFrame.hopMs` added up), so a recorded round replays as the phone ran it. Which note
 * sounds and when one begins is the [tracker]'s, under the game's own [TRACKER_RULES] (a three-frame median, where Hold
 * and Listen to me keep the tracker's five).
 *
 * - **A right note** begins as the wanted note in its own octave, or the semitone above it locked within
 *   [ScaleRules.highCents] of it (the right fingering blown high, [isOwnNote] in `OwnNote.kt`). This is asked first, so
 *   coming down a semitone the wanted note blown high is the wanted note, not the note before. A note that began as
 *   another and settled onto the wanted note with no new start counts too, but only once the window outlasts the
 *   tracker's switch frames (12, about half a second): a drift moves the sounding note only after them, and at 120 ms the
 *   window has run out long before.
 * - **A wrong note** is the start of another note that holds [ScaleRules.strayMs] from its onset frame, the window
 *   running out only on a frame that shows it holding (a steady counted frame): not while the next note locks (a slurred
 *   change gives two unsteady frames, and the wanted note locks on its third, 128 ms after the stray's last frame), nor
 *   on a frame that heard nothing as the stray ends. A stray that moves on to the wanted note or stops within that window
 *   is none: the flute's attack begins a semitone sharp, and the detector can speak the lower octave at an onset. The
 *   note before begun again (held on, a breath's dip, a tongued repeat) is no wrong note, nor is the wrong note just
 *   missed going on through a dip or a re-tongue: one miss, until a silence or another note. The first miss on a note
 *   says try again; the second shows it, and the line names it.
 * - **A note the phone did not hear**: when the note that holds the window is the one after the wanted note, the wanted
 *   note is taken as played (no heard note: [ScaleMark.SECOND], or [ScaleMark.SHOWN] if it was shown) and the note she
 *   plays is credited after it (the child's first test of 2026-11-04 read a game that waited for a note she had played as
 *   "it does not hear me"). This comes before warming up, so a tonic the phone missed is taken as played too.
 * - **Warming up**: until she first plays the tonic, any other note is no miss (the ruling of 2026-12-03, after "the
 *   child is learning: be lenient"), but for the tonic's letter in another octave held past the window: a miss, shown
 *   on a second, as a scale an octave off is another scale (the final review's ruling: C major over a twelfth starts on
 *   C4, and one begun on C5 heard nothing). The tonic's octave below is under the round, no note at all, and its octave
 *   above popping out at the attack moves to the tonic within the window.
 * - **A sound that is no note of hers** (below) beginning ends a stray waiting on its window: its frames never run that
 *   window out. It does not end the wrong note just missed (the residual ruling of 2026-12-03): the detector's octave
 *   flickering for a few frames inside a held wrong note costs no second miss and shows nothing, and the wrong note played
 *   again after a hum with no silence between is one miss too. Silence ends it.
 * - **A voice** or anything else outside [FluteRange.midiRange] begins no note: neither credited nor missed. Nor does an
 *   onset more than [ScaleRules.lowestSlip] semitones (a whole tone) under the round's lowest note, which cannot be a
 *   slip of this scale: breath, humming or a voice named C4 to D4 in recorded runs whose music never went below E4 (the
 *   sweep of 2026-12-03 over the recorded runs). A scale whose lowest note is C4 to E4 stays open to a voice at C4 or D4: an onset up to a
 *   whole tone under the lowest note is kept (E major and e minor, lowest E4, still count a voice at D4).
 * - **The end**: the last note played, the round is over and frames change nothing more.
 *
 * [notes]: the round's written notes, never empty. [tracker]: the view model's own, made by [newTracker], so the room's
 * floor it learned goes from one round to the next. Plain Kotlin, no clock.
 */
class ScaleGame(
    notes: List<Pitch>,
    val rules: ScaleRules = ScaleRules(),
    private val tracker: NoteOnsetTracker = newTracker(),
) {
    init {
        require(notes.isNotEmpty()) { "a scale has notes" }
    }

    var state: ScaleState = ScaleState(notes)
        private set

    /** The lowest note an onset may be and still be hers: a whole tone ([ScaleRules.lowestSlip]) under the round's lowest. */
    private val lowestHers = notes.minOf { it.midi } - rules.lowestSlip

    /** The tracker's answer to the last frame: what a recording of the round keeps beside the state. */
    var result: NoteOnsetTracker.Result? = null
        private set

    /** The round's time: every frame's hop added up. */
    private var nowMs = 0.0

    /** Another note begun and not yet judged: its MIDI, the pitch it locked at, and when it began. */
    private class Pending(val midi: Int, val lockHz: Double?, val atMs: Double)

    private var pending: Pending? = null

    /** The wrong note just missed, while it goes on: begun again with no silence it is no second miss. */
    private var heldWrong: Int? = null

    fun onFrame(frame: PitchFrame): ScaleState {
        if (state.roundOver) return state
        nowMs += frame.hopMs
        val result = tracker.onFrame(frame)
        this.result = result
        val sounding = tracker.sounding
        state = state.copy(sounding = sounding)
        // A voice, the octave under C4, anything over C7, anything well under the round: not her note.
        val onset = result.onset?.takeIf { it.midi in FluteRange.midiRange && it.midi >= lowestHers }
        if (sounding == null) heldWrong = null
        // Something that is no note of hers began: a stray waiting on its window is gone (its window must not run out on this
        // sound's frames). The wrong note held on is not: an octave flicker inside it must not cost a second miss; silence ends it.
        if (result.onset != null && onset == null) pending = null
        val s = state
        when {
            onset != null && isOwn(s.wanted, onset.midi, result.lockHz) -> credit(onset.midi)
            pending != null && sounding != null && sounding == s.wanted?.midi -> credit(sounding)
            onset != null && isOwn(previous(), onset.midi, result.lockHz) -> pending = null
            onset != null && onset.midi == heldWrong -> pending = null
            onset != null -> {
                pending = Pending(onset.midi, result.lockHz, nowMs)
                heldWrong = null
            }
        }
        val waiting = pending ?: return state
        when {
            sounding == null -> pending = null // a blip that ended inside the window
            // Run out only on a frame that shows it holding: not while the next note locks (unsteady), nor on a frame
            // that heard nothing as it ends (the tracker's gap needs two).
            nowMs - waiting.atMs + EPSILON >= rules.strayMs && result.decision == FrameDecision.SHOWN -> judge(waiting)
        }
        return state
    }

    /**
     * [waiting] held the window: the note after the wanted one is the wanted one unheard; before the tonic, warming up,
     * but for the tonic's letter in another octave (the scale an octave off, which is another scale).
     */
    private fun judge(waiting: Pending) {
        pending = null
        when {
            isOwn(next(), waiting.midi, waiting.lockHz) -> unheard(waiting.midi)
            state.index == 0 && !isTonicElsewhere(waiting.midi) -> Unit
            else -> miss(waiting.midi)
        }
    }

    /** Whether [midi] is the tonic's letter in another octave. */
    private fun isTonicElsewhere(midi: Int): Boolean = (midi - state.notes.first().midi).mod(SEMITONES) == 0

    /** The wanted note played, heard as [heard], with its [mark] (by the misses on it), and the next is wanted. */
    private fun credit(heard: Int?, mark: ScaleMark = markAfter(state.misses)) {
        pending = null
        heldWrong = null
        val s = state
        val wanted = s.wanted ?: return
        val played = s.played + PlayedNote(wanted, heard, mark)
        val over = played.size == s.notes.size
        state = s.copy(
            played = played,
            misses = 0,
            line = if (over) ScaleLine.DONE else ScaleLine.NEXT,
            roundOver = over,
        )
    }

    /**
     * The wanted note taken as played though the phone did not hear it (a second try, or a shown note if it was shown),
     * then [heard], the note after it, credited: a first try.
     */
    private fun unheard(heard: Int) {
        credit(heard = null, mark = if (state.revealed) ScaleMark.SHOWN else ScaleMark.SECOND)
        credit(heard)
    }

    /** A wrong note, [midi], held the window. */
    private fun miss(midi: Int) {
        heldWrong = midi
        val s = state
        val misses = s.misses + 1
        state = s.copy(
            misses = misses,
            missCount = s.missCount + 1,
            line = if (misses >= 2) ScaleLine.THIS_ONE else ScaleLine.TRY_AGAIN,
        )
    }

    /** A note played after [misses] on it: a star, a second try, or a shown note. */
    private fun markAfter(misses: Int): ScaleMark = when (misses) {
        0 -> ScaleMark.FIRST
        1 -> ScaleMark.SECOND
        else -> ScaleMark.SHOWN
    }

    private fun previous(): Pitch? = state.notes.getOrNull(state.index - 1)

    private fun next(): Pitch? = state.notes.getOrNull(state.index + 1)

    /** Whether a note begun as [midi], locked at [hz], is [target] ([isOwnNote], Hold's rule, under [ScaleRules.highCents]). */
    private fun isOwn(target: Pitch?, midi: Int, hz: Double?): Boolean =
        target != null && isOwnNote(midi, hz, target.midi, rules.highCents)

    companion object {
        /**
         * The tracker's rules for the scales game (the ruling of 2026-12-03): its median names a note from three
         * frames, the steady run alone, in place of the shared default's five. On a slurred step the first steady median
         * of five still holds the old note's last two frames, so it is the new note's transitional frame: on a flute 40
         * cents sharp it moved the sounding note's pitch partway and the next note was only a drift from it (never named
         * within a 350 ms note, so taken as unheard), and 40 cents flat it named the semitone below, so a slurred D or F
         * major stalled at the seventh note with seven or eight misses (`ScalePathTest`). With three every scale of the
         * sweep, slurred or tongued, from 40 flat to 45 sharp, is all first tries. The shared default stays for Hold and
         * Listen to me. The recorded beat runs (the sweep of 2026-12-03 over them, `ScaleRules`) neither confirm nor
         * refute it: at three and at five the game credited the same 332 notes, 6 of them unheard; the three-frame median
         * had one more false miss, a G4 about 50 cents flat named F♯4 (the child's notes sit at the semitone's edge, where
         * one frame decides the name).
         */
        val TRACKER_RULES: NoteOnsetTracker.Rules = NoteOnsetTracker.Rules(smoothing = 3)

        /** A new tracker under [TRACKER_RULES]: the view model makes one and hands it to every round, as Hold's. */
        fun newTracker(): NoteOnsetTracker = NoteOnsetTracker(TRACKER_RULES)

        /** Room for a sum of frame hops to miss the window by a rounding error. */
        private const val EPSILON = 1e-6

        /** An octave. */
        private const val SEMITONES = 12
    }
}
