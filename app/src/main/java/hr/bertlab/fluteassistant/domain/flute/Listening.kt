// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice

/**
 * A wrong note heard in "Your turn": [midi] came out for the step at [index] of the tune. Since 2026-11-14 the right
 * fingering blown high is not a wrong note ([TuneCheck.isNote]), so a wrong note is the fingers'.
 */
data class WrongNote(val index: Int, val midi: Int)

/**
 * Which way the right note sounds off its written pitch, further than [BeatRun.Rules.tuneCents]; null is in tune.
 * [mark] is the arrow a note earns for sounding that way.
 */
enum class Pitch(val mark: StepMark) { HIGH(StepMark.HIGH), LOW(StepMark.LOW) }

/**
 * What the ended beat run's one line says (since 2026-11-27): many notes were [MISSED] (another note, or nothing), or
 * came [LATE], or [EARLY]; in that order when more than one holds.
 */
enum class Often { MISSED, LATE, EARLY }

/**
 * What the screen shows of a "Your turn" in progress, on the beat ([BeatRun], since 2026-11-27): the animal never waits,
 * and [index] is the note whose time it is. Where the animal stands is not here: that is the tick's place alone, as it
 * is heard (`FluteUiState.beatPlace`; the run's own walk by its frames, which stood in before the first click, went on
 * 2026-11-28). The run that waited for each note went in Task 12 of 2026-11-27, and with it
 * (the follow-up of the same day) its waiting step and the field that told the two runs apart.
 *
 * @property index the note whose time it is by the frames, under which the live bubble stands: through the count-in the
 * first note, in a rest the note before it (the first when none is), after the tune the last; nothing is judged against
 * it, as a heard note finds its written note by its own time.
 * @property wrong the note heard in place of the step just marked [StepMark.OTHER] ("Check your fingers"; over the wanted
 * note's fingering until 2026-12-11), kept as the line is, until the next remark or [BeatRun.Rules.lineBeats] beats.
 * @property hearing what the microphone makes of sound that yields no note.
 * @property heardNow the note the phone hears right now, whichever step it is (the right note blown off its pitch shows
 * its written letter); null in silence, and once the run has ended (since the final review of 2026-11-27: the ended
 * screen shows no note heard).
 * @property finishing from the end of the tune's time until the last note's sound ends (or [BeatRun.Rules.finishFrames]
 * pass): the run goes on so the screen does not snap back while the child is still playing.
 * @property faded the note just marked [StepMark.SHORT] faded away before it stopped ([BeatRun.Rules.fadeRatio]): the line
 * guesses the air ran out.
 * @property pitch which way the note heard sounds off its written pitch while it sounds (since 2026-11-14): the arrow
 * beside its bubble and the tuner's line; null in tune.
 * @property remark the sign the step marked last earned (an arrow, a length's sign, ✂️, early or late, another note or
 * nothing), whose line stays until the next remark or [BeatRun.Rules.lineBeats] beats, so there is time to read it; a star
 * leaves it as it is.
 * @property tongued the note marked last was written joined to a note of another letter and started with the tongue
 * (since 2026-11-16): "✂️ Join them, no tongue", as the line stays.
 * @property countIn a beat run's bar before the tune.
 * @property often the ended beat run's one line, when a third of the notes went one way ([BeatRun.Rules.oftenShare]).
 * @property ended the run is over by itself (after its last note's sound, or [BeatRun.Rules.silentBars] bars of nothing) and
 * its screen stands, with its marks and its one line if it has one, until it is stopped. Until 2026-12-11 only a run with a
 * line kept its screen (this was `often != null`); since then the marks are shown on Listen to me's screen alone, so every
 * run that ends by itself keeps it.
 */
data class Listening(
    val index: Int?,
    val wrong: WrongNote? = null,
    val hearing: Hearing = Hearing.CLEAR,
    val heardNow: Int? = null,
    val finishing: Boolean = false,
    val faded: Boolean = false,
    val pitch: Pitch? = null,
    val remark: StepMark? = null,
    val tongued: Boolean = false,
    val countIn: Boolean = false,
    val often: Often? = null,
    val ended: Boolean = false,
) {

    /**
     * The one line under the staff: come closer or play one clear note when the sound stays unclear, else let go sooner
     * for the step marked last held too long (since 2026-11-16), else wait for the tick or a little sooner for a note begun
     * before or after its time (since 2026-11-27), else a little lower or higher while the note heard sounds off its pitch
     * (since 2026-11-14, the tuner's own words), else join them, no tongue, for a note written joined and started with the
     * tongue ([tongued], since 2026-11-16), else a little lower or higher after the step marked last earned an arrow, else
     * hold it longer for a note let go too early (since 2026-11-11), else check the fingers while a wrong note stands
     * (since 2026-11-10: the heard note said what came out, and nothing said what to do about it), else nothing. One line
     * is a guess and says so ("maybe"): out of air for a note let go too early that had [faded].
     */
    val advice: TunerAdvice
        get() = when {
            hearing == Hearing.QUIET_UNCLEAR -> TunerAdvice.COME_CLOSER
            hearing == Hearing.LOUD_UNCLEAR -> TunerAdvice.CLEAR_NOTE
            remark == StepMark.LONG -> TunerAdvice.TOO_LONG
            // On the beat (since 2026-11-27): a note begun before or after its time, after the lengths' lines.
            remark == StepMark.EARLY -> TunerAdvice.WAIT_FOR_TICK
            remark == StepMark.LATE -> TunerAdvice.SOONER
            // The note heard sounding off its pitch first, so the tuning line is not silenced; then a joined note
            // tongued (since 2026-11-16), whose line outranks the arrow a step earned, as its mark does.
            pitch == Pitch.HIGH -> TunerAdvice.TOO_HIGH
            pitch == Pitch.LOW -> TunerAdvice.TOO_LOW
            tongued -> TunerAdvice.JOIN
            remark == StepMark.HIGH -> TunerAdvice.TOO_HIGH
            remark == StepMark.LOW -> TunerAdvice.TOO_LOW
            remark == StepMark.SHORT -> if (faded) TunerAdvice.OUT_OF_AIR else TunerAdvice.HOLD_LONGER
            wrong != null -> TunerAdvice.CHECK_FINGERS
            else -> TunerAdvice.NONE
        }
}
