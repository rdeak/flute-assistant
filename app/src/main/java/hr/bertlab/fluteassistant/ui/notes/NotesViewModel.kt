// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.audio.metronome.BeatEvent
import hr.bertlab.fluteassistant.audio.metronome.MetronomePlayer
import hr.bertlab.fluteassistant.audio.tuner.ReferenceTonePlayer
import hr.bertlab.fluteassistant.audio.tuner.TunerEngine
import hr.bertlab.fluteassistant.core.MonotonicClock
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.core.log.Logger
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.notes.BalloonEnd
import hr.bertlab.fluteassistant.domain.notes.HoldGame
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldRecorder
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.domain.notes.endedFrom
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.settings.SettingsStore
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.random.Random

/**
 * The notes tab: it keeps the current [NotesRound], whose rules are the round's own
 * ([NotesRound.tapped], [NotesRound.next], [NotesRound.open]), and does what a round cannot:
 * it sounds what is found, plays Hear's phrase, waits out the feedback, and after the tenth
 * note waits for [resetRound]. The chosen notes and the game are remembered through
 * [SettingsStore], and so is the sticker book ([NotesRound.progress]), which Find and Hear feed.
 *
 * Since 2026-11-28 it also keeps Hold's round ([hold], the rules [HoldGame]'s own) and gives it the microphone
 * ([engine], only while Hold's balloon is on screen and the microphone is allowed), the tick (a session of [player] for
 * [MetronomePlayer.Owner.RUN] from the note's start until the click after its last beat has sounded), the storage (the
 * length, the notes that keep their balloon) and the log.
 */
@HiltViewModel
class NotesViewModel internal constructor(
    private val settings: SettingsStore,
    private val tonePlayer: ReferenceTonePlayer,
    private val clock: MonotonicClock,
    private val logger: Logger,
    private val engine: TunerEngine,
    private val player: MetronomePlayer,
    private val recorder: HoldRecorder,
    private val random: Random,
) : ViewModel() {

    @Inject
    constructor(
        settings: SettingsStore,
        tonePlayer: ReferenceTonePlayer,
        clock: MonotonicClock,
        logger: Logger,
        engine: TunerEngine,
        player: MetronomePlayer,
        recorder: HoldRecorder,
    ) : this(settings, tonePlayer, clock, logger, engine, player, recorder, Random.Default)

    /** The wait after a note found in Find: its green second, after which the next note comes. */
    private var feedbackJob: Job? = null

    /** Hear's playback of the phrase, heard or just answered; after an answer, when it ends the next phrase comes. */
    private var playbackJob: Job? = null

    /** The [NotesRound.phraseId] last played, so the screen showing a phrase again does not play it again. */
    private var heardId = -1

    /**
     * True from a note this game started until this game silenced it ([silence]): the note, or after its own end the
     * room that rings on for a second and more, may still sound. The player is a singleton the tuner shares, so what
     * this game has silenced it must not stop again: by then it may be the tuner's note.
     */
    private var tonePending = false

    private val _state = MutableStateFlow(
        open(
            StaffNotes.sanitize(settings.loadPracticeNotes()),
            settings.loadNotesGame(),
            settings.loadNoteSound(),
            settings.loadNoteProgress(),
            previous = null,
        ),
    )
    val state: StateFlow<NotesRound> = _state.asStateFlow()

    /** Hold's tracker, the view model's one: the room's floor it learned goes from one round to the next. */
    private val tracker = NoteOnsetTracker()

    /** Hold's round while Hold is the game ([newHoldRound]); null before Hold was first opened. */
    private var holdGame: HoldGame? = null

    /**
     * What drew the round's notes ([HoldRecorder.start]): the seed of its own random, drawn from the view model's, and the
     * note on screen before it; and whether the round is being recorded (from its first listening to its end).
     */
    private var holdSeed = 0L
    private var holdPrevious: Int? = null
    private var recording = false

    // A Hold remembered was stored only once the microphone was allowed: so it starts, until the phone says otherwise.
    private val _hold = MutableStateFlow(HoldUiState(round = idleHoldRound(), permissionGranted = _state.value.game == NotesGame.HOLD))
    val hold: StateFlow<HoldUiState> = _hold.asStateFlow()

    /** The microphone's frames reaching [holdGame]; null while it is closed. */
    private var listenJob: Job? = null

    /** The tick's session while one is kept, the beats its stretch asked, and its clicks counted so far. */
    private var tickSession: Long? = null
    private var tickBeats = 0
    private var clicks = 0

    /** The wait for the click after the last beat to sound before the tick stops. */
    private var tickStopJob: Job? = null

    init {
        if (_state.value.game == NotesGame.HOLD) newHoldRound(previous = null)
        // Always listening for the tick's clicks, so not one of a session just started is missed.
        viewModelScope.launch { player.beatEvents.collect(::onClick) }
    }

    /**
     * The child tapped the place of [midi] on the staff ([NotesRound.tapped]; ignored while the last
     * answer still shows or a phrase plays). A note found sounds, and the round moves on when its
     * feedback is over: Find's green second, or the playback of Hear's finished phrase.
     */
    fun onNoteTapped(midi: Int) {
        val before = _state.value
        val after = before.tapped(midi, clock.nowMillis())
        if (after === before) return
        _state.value = after
        saveProgress(before, after)
        if (midi != before.currentMidi) return // a miss: its cross is all there is
        when {
            // Find: the note sounds through the green second, and then the next note comes.
            !before.hearing -> {
                if (before.soundOn) soundNote(midi, FEEDBACK_MS)
                afterFeedback(then = ::advance)
            }
            after.solved -> playPhrase(lead = false) // the phrase's last note: its playback is the feedback
            // Hear, a note placed: it sounds, and the next column is live meanwhile.
            else -> if (before.soundOn) soundNote(midi, NOTE_MS)
        }
    }

    /**
     * Find and Hear both come through here, so they feed one book. A known note no longer changes, so `notes.known`
     * is logged the one time a note reaches NoteProgress.KNOWN_AT.
     */
    private fun saveProgress(before: NotesRound, after: NotesRound) {
        if (after.progress == before.progress) return
        settings.saveNoteProgress(after.progress)
        val asked = before.currentMidi
        if (after.progress.isKnown(asked) && !before.progress.isKnown(asked)) logger.i(LogTags.NOTES, "notes.known", "midi" to asked)
    }

    /**
     * Sounds [midi] for [durationMs]. The note lets itself go when that is over and its room rings on, under the next
     * note too (the flute's voice since 2026-12-01): nothing is stopped at a note's own end.
     */
    private fun soundNote(midi: Int, durationMs: Int) {
        tonePlayer.play(NoteMath.midiToFrequency(midi), durationMs, TONE_VOLUME)
        tonePending = true
    }

    /** When Find's green second ([FEEDBACK_MS]) is over, [then] runs. */
    private fun afterFeedback(then: () -> Unit) {
        feedbackJob?.cancel()
        feedbackJob = viewModelScope.launch {
            delay(FEEDBACK_MS.toLong())
            then()
        }
    }

    /**
     * Plays the phrase on screen, tone by tone, from the start; one already playing is cut. The
     * phrase sounds whether Sound is on or not: it is the question, and a silent reward is
     * nothing. A phrase just answered ([NotesRound.solved]) moves on when it has played, the
     * playback being its feedback. With [lead] the playback first waits [LEAD_MS], a breath for a
     * phrase that has just come on screen; the phrase counts as playing from the start of it, but
     * no note is [NotesRound.sounding] yet. Each note is `sounding` while its tone lasts.
     */
    private fun playPhrase(lead: Boolean) {
        playbackJob?.cancel()
        val shown = _state.value
        val answered = shown.solved
        heardId = shown.phraseId
        // At once, not in the job: a tap between here and the job's first run must not get in.
        // A note of the playback just cut may still be lit; none is until the new one sounds.
        _state.update { it.copy(phrasePlaying = true, sounding = null) }
        playbackJob = viewModelScope.launch {
            if (lead) delay(LEAD_MS.toLong())
            for ((index, midi) in shown.phrase.withIndex()) {
                _state.update { it.copy(sounding = index) }
                soundNote(midi, NOTE_MS)
                delay(NOTE_MS.toLong())
                _state.update { it.copy(sounding = null) }
                delay(GAP_MS.toLong())
            }
            // No suspension point from here on: a playback cut earlier never gets this far, so
            // it cannot move a fresh round on. The last note's room rings on: nothing is stopped.
            if (answered) advance() else _state.update { it.copy(phrasePlaying = false) }
        }
    }

    /**
     * The screen shows a phrase and wants it played, once per [NotesRound.phraseId]: showing
     * the same one again (the screen came back) plays nothing.
     */
    fun onPhraseShown() {
        val current = _state.value
        if (!current.hearing || current.roundOver || current.phraseId == heardId) return
        playPhrase(lead = true)
    }

    /** The speaker bubble: the phrase on screen is played again, at once and from the start if it is playing. */
    fun hearAgain() {
        val current = _state.value
        if (!current.hearing || current.roundOver) return
        playPhrase(lead = false)
    }

    /** Ends the round after the tenth note; otherwise puts the next note, or the next phrase, up ([NotesRound.next]). */
    private fun advance() {
        val before = _state.value
        val next = before.next(random)
        if (next.phraseId != before.phraseId) logPhrase(next)
        _state.value = next
        if (next.roundOver) {
            logger.d(
                LogTags.NOTES, "notes.round",
                "game" to next.game.name,
                "notes" to next.practiceNotes.size,
                "score" to next.score,
                "bestStreak" to next.bestStreak,
                "millis" to next.roundMillis,
            )
        }
    }

    /**
     * Throws the round away: score, streak and any feedback in progress go, the chosen
     * notes and the game stay, and a new note or phrase is drawn. Called when the child leaves
     * the tab, so coming back always starts from zero, and by Again on the summary; the new round
     * does not open with the note just answered.
     */
    fun resetRound() {
        val current = _state.value
        // Hold not allowed: leaving goes back to the game remembered, so the card does not greet her on the next visit.
        if (current.game == NotesGame.HOLD && !_hold.value.permissionGranted) onHoldNotNow() else startRound(current.practiceNotes, current.game)
    }

    /**
     * Adds or removes [midi] from the notes asked ([StaffNotes.toggled]: the last note stays), saved at once. Any
     * change starts a fresh round from the new set, so the score always belongs to one set
     * of notes.
     */
    fun togglePracticeNote(midi: Int) {
        val current = _state.value
        val notes = StaffNotes.toggled(current.practiceNotes, midi)
        if (notes == current.practiceNotes) return
        settings.savePracticeNotes(notes)
        startRound(notes, current.game)
    }

    /**
     * Switches to [game], remembered, and starts a fresh round of it over the same notes. The
     * game already open is left alone: a tap on its pill must not throw the round away. Hold is
     * shown at once and remembered only once the microphone is allowed ([rememberHold]), so after
     * a "no" the tab opens the game remembered before and the card does not greet her every time.
     */
    fun setGame(game: NotesGame) {
        if (game == _state.value.game) return
        if (game != NotesGame.HOLD) settings.saveNotesGame(game)
        startRound(_state.value.practiceNotes, game)
        rememberHold()
    }

    /**
     * A fresh round of [game] over [notes], not opening with what is on screen; any feedback or playback in progress is
     * cut, and Hold's microphone closed (the screen opens it again for a balloon on screen).
     */
    private fun startRound(notes: Set<Int>, game: NotesGame) {
        cutSound()
        closeHold("left")
        endRecording()
        val previous = _state.value
        val onScreen = if (previous.game == NotesGame.HOLD) _hold.value.round.midi else previous.currentMidi
        _state.value = open(notes, game, previous.soundOn, previous.progress, previous)
        if (game == NotesGame.HOLD) newHoldRound(previous = onScreen)
    }

    /** A fresh round ([NotesRound.open]), nothing sounding yet; Hear's first phrase is logged. */
    private fun open(notes: Set<Int>, game: NotesGame, soundOn: Boolean, progress: NoteProgress, previous: NotesRound?): NotesRound =
        NotesRound.open(notes, game, soundOn, progress, random, previous).also { if (it.hearing) logPhrase(it) }

    /**
     * The phrase [round] drew, with the id it goes on screen with: every reset and every note switched in the
     * picker draws one, so the id tells a phrase nobody saw from the next one, which replaced it.
     */
    private fun logPhrase(round: NotesRound) {
        logger.d(
            LogTags.NOTES, "notes.phrase",
            "length" to round.phrase.size,
            "notes" to round.phrase.joinToString(" "),
            "phraseId" to round.phraseId,
        )
    }

    /** Switches the sound of a found note on or off; remembered. */
    fun toggleSound() {
        val enabled = !_state.value.soundOn
        settings.saveNoteSound(enabled)
        // The phrase sounds with the switch off, so a phrase playing is not cut by it.
        if (!enabled && tonePending && !_state.value.phrasePlaying) silence()
        _state.update { it.copy(soundOn = enabled) }
    }

    /**
     * The screen went away: silences what sounds (a note, and the room of one that has ended) and cuts a phrase
     * playing. A phrase just answered moves on at once, as Find's feedback does after this, so the
     * round is not left waiting for a playback that is no more. A phrase only being heard is
     * forgotten as heard, so it plays again when the screen comes back to it.
     */
    fun stopSound() {
        closeHold("left")
        val cut = playbackJob?.isActive == true
        playbackJob?.cancel()
        silence()
        if (!cut) return
        if (_state.value.solved) {
            advance()
        } else {
            heardId = -1
            _state.update { it.copy(phrasePlaying = false, sounding = null) }
        }
    }

    /**
     * Quiet at once: the note and the rooms that ring fade out ([ReferenceTonePlayer.stop]), and the shared player is
     * the tuner's to sound its own note next.
     */
    private fun silence() {
        tonePlayer.stop()
        tonePending = false
    }

    /**
     * Cuts any feedback or playback in progress and silences what this game started: a note, and the room of one that
     * has ended, which Hold's microphone would otherwise hear when its balloon comes up.
     */
    private fun cutSound() {
        feedbackJob?.cancel()
        playbackJob?.cancel()
        if (tonePending) silence()
    }

    override fun onCleared() {
        cutSound()
        closeHold("left")
        endRecording()
    }

    /** The round being recorded ends as it stands. */
    private fun endRecording() {
        if (!recording) return
        recording = false
        holdGame?.let { recorder.end(it.state) }
    }

    // ---- Hold ----

    /** The phone's word on the microphone now, asked whenever Hold shows; taken away, the microphone closes. */
    fun onHoldPermission(granted: Boolean) {
        _hold.update { it.copy(permissionGranted = granted, micBlocked = it.micBlocked && !granted) }
        if (granted) rememberHold() else closeHold("left")
    }

    /** The child's answer to the phone's question; [canAskAgain] false after a no: the card offers Settings. */
    fun onHoldPermissionAnswer(granted: Boolean, canAskAgain: Boolean) {
        _hold.update { it.copy(permissionGranted = granted, micBlocked = !granted && !canAskAgain) }
        if (granted) rememberHold()
    }

    /** Hold is remembered as the tab's game once it is the game and the microphone is allowed. */
    private fun rememberHold() {
        if (_state.value.game == NotesGame.HOLD && _hold.value.permissionGranted && settings.loadNotesGame() != NotesGame.HOLD) {
            settings.saveNotesGame(NotesGame.HOLD)
        }
    }

    /**
     * Not now on the microphone card: back to the game remembered, a fresh round of it. A Hold remembered whose
     * microphone was taken away since goes to Find, remembered, so the card does not greet her on every visit.
     */
    fun onHoldNotNow() {
        val remembered = settings.loadNotesGame()
        val back = if (remembered == NotesGame.HOLD) NotesGame.FIND.also(settings::saveNotesGame) else remembered
        startRound(_state.value.practiceNotes, back)
    }

    /** Hold's balloon came on screen ([shown]) or left it, for the picker or the summary: the microphone closes. */
    fun onHoldOnScreen(shown: Boolean) {
        _hold.update { it.copy(onScreen = shown) }
        if (!shown) closeHold(if (_hold.value.round.roundOver) "summary" else "picker")
    }

    /** Opens the microphone for Hold's balloon; nothing if it is open, without the permission, or once the round is over. */
    fun startHolding() {
        val hold = _hold.value
        if (_state.value.game != NotesGame.HOLD || !hold.permissionGranted || hold.round.roundOver) return
        if (listenJob?.isActive == true) return
        holdGame?.let { game ->
            if (!recording) {
                recording = true
                recorder.start(_state.value.practiceNotes, game.rules, tracker.rules, tracker.floor, holdSeed, holdPrevious)
            }
        }
        _hold.update { it.copy(listening = true, micFailed = false) }
        logger.i(LogTags.NOTES, "notes.hold", "action" to "open")
        listenJob = viewModelScope.launch {
            try {
                engine.pitchFrames().collect(::onHoldFrame)
                closeHold("left")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.w(LogTags.NOTES, "notes.hold_error", "message" to e.message, error = e)
                // Closed here and not by closeHold: a flow that fails before its first suspension gets here before listenJob is set.
                listenJob = null
                stopTick()
                _hold.update { it.copy(listening = false, micFailed = true) }
                logger.i(LogTags.NOTES, "notes.hold", "action" to "close", "reason" to "error")
            }
        }.takeIf { it.isActive }
    }

    /** Closes the microphone, and the tick with it: the tab was left or the app went away. */
    fun stopHolding() = closeHold("left")

    /** Closes the microphone for [reason] (`left`, `picker`, `summary`, `error`), logged once; nothing if it is closed. */
    private fun closeHold(reason: String) {
        val job = listenJob ?: return
        listenJob = null
        job.cancel()
        stopTick()
        _hold.update { it.copy(listening = false) }
        logger.i(LogTags.NOTES, "notes.hold", "action" to "close", "reason" to reason)
    }

    /** A fresh Hold round over the chosen notes, not opening with [previous]; the tracker forgets the last note. */
    private fun newHoldRound(previous: Int?) {
        stopTick()
        endRecording()
        tracker.reset()
        holdSeed = random.nextLong()
        holdPrevious = previous
        val game = HoldGame(
            _state.value.practiceNotes, settings.loadHoldFlown(), Random(holdSeed),
            tracker = tracker, previous = previous,
        )
        holdGame = game
        _hold.update { it.copy(round = game.state) }
    }

    /** What Hold shows before it was first opened: a full bar and the balloons kept, on the note on screen. */
    private fun idleHoldRound(): HoldState {
        val rules = HoldRules()
        return HoldState(_state.value.currentMidi, rules.beats, rules.beats * rules.beatMs, flown = settings.loadHoldFlown())
    }

    /** One frame of the microphone to Hold's round, and what follows from the change: the tick, the saving, the log. */
    private fun onHoldFrame(frame: PitchFrame) {
        val game = holdGame ?: return
        val before = game.state
        val after = game.onFrame(frame)
        if (recording) game.result?.let { recorder.frame(frame, it, tracker.sounding, tracker.floor, after) }
        if (after === before) return
        _hold.update { it.copy(round = after) }
        if (after.phase != before.phase) {
            when (after.phase) {
                HoldPhase.GROWING -> startTick(after.beats)
                HoldPhase.DROPPED -> stopTick()
                HoldPhase.FLOWN -> Unit
                // The let-go is over and the click after the last beat never came: the tick stops by itself.
                HoldPhase.WAITING -> if (before.phase == HoldPhase.FLOWN) stopTick()
            }
        }
        after.endedFrom(before)?.let { logBalloon(before, after, it) }
        if (after.flown != before.flown) settings.saveHoldFlown(after.flown)
        if (after.roundOver && !before.roundOver) {
            logger.d(
                LogTags.NOTES, "notes.hold_round",
                "notes" to _state.value.practiceNotes.size,
                "score" to after.score,
                "flown" to after.flewThisRound.joinToString(" "),
            )
            endRecording()
            closeHold("summary")
        }
    }

    /** The balloon [before] ended as [after] shows, [end]: flown, or dropped and why. */
    private fun logBalloon(before: HoldState, after: HoldState, end: BalloonEnd) {
        logger.d(
            LogTags.NOTES, "notes.balloon",
            "midi" to before.midi,
            "beats" to before.beats,
            "heldMs" to after.heldMs,
            "end" to end.word,
            "retry" to before.retry,
            "pushedMs" to after.pushedMs,
        )
    }

    /**
     * Her note began: the tick, one click a second from now, for a run (it ends a drum left clicking on the metronome
     * tab, and shows no notification). A player that cannot start (a phone call) gives no session, and the game goes on
     * without a tick; nothing asks again until the next note.
     */
    private fun startTick(beats: Int) {
        tickStopJob?.cancel()
        tickSession = null
        val session = player.start(MetronomeConfig(bpm = TICK_BPM), MetronomePlayer.Owner.RUN)
        if (session == MetronomePlayer.NO_SESSION) return
        tickSession = session
        tickBeats = beats
        clicks = 0
    }

    /** A click of the tick: the one after the last beat (number [tickBeats] from 0) stops it once it has sounded. */
    private fun onClick(event: BeatEvent) {
        if (event.sessionId != tickSession) return
        if (clicks++ != tickBeats) return
        tickStopJob?.cancel()
        tickStopJob = viewModelScope.launch {
            delay(event.msUntilAudible() + TICK_TAIL_MS)
            stopTick()
        }
    }

    /** Stops the tick this game started, if it is still the one playing. */
    private fun stopTick() {
        tickStopJob?.cancel()
        tickStopJob = null
        val session = tickSession ?: return
        tickSession = null
        if (player.playback.value?.sessionId == session) player.stop()
    }

    companion object {
        /** How long the right place stays green and the note sounds before the next note. */
        const val FEEDBACK_MS = 1200

        /**
         * How long each note of Hear's phrase sounds, in the playback and when the child places one. A
         * note a second is a teacher's dictation pace. From the first child test of Hear (2026-11-09:
         * "note is too short ... it should last longer"); it was 450.
         */
        const val NOTE_MS = 900

        /**
         * The gap between two notes of the playback. It doubled from 100 with [NOTE_MS] (the first child
         * test of Hear, 2026-11-09): at the slower pace two notes must still be heard as two, so the gap
         * between them grew in step. It was silence until 2026-12-01; since then the note before ends in it, down its
         * release in a tenth of a second, and its room rings through it.
         */
        const val GAP_MS = 200

        /**
         * The breath before a phrase that has just come on screen, so it does not run into the one
         * before it (the playback of the answer just given). Hear again and the playback of an answer
         * start at once. From the first child test of Hear (2026-11-09).
         */
        const val LEAD_MS = 600

        /** Hold's tick: one click a second, its beat. */
        const val TICK_BPM = 60

        /** How long after the last click is heard Hold's tick is kept, so its sound is not cut. */
        const val TICK_TAIL_MS = 150L
    }
}
