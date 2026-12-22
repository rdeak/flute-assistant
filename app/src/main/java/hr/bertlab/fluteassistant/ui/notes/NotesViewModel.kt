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
import hr.bertlab.fluteassistant.domain.listen.MicAccess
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
import hr.bertlab.fluteassistant.domain.notes.PlayedNote
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleGame
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleMark
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleRecorder
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.ScaleTurn
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.settings.SettingsStore
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/**
 * The notes tab: it keeps the current [NotesRound], whose rules are the round's own
 * ([NotesRound.tapped], [NotesRound.next], [NotesRound.open]), and does what a round cannot:
 * it sounds what is found, plays Hear's phrase, waits out the feedback, and after the tenth
 * note waits for [resetRound]. The tab opens on its grid of games every time ([NotesRound.gameOpen] false): a tile
 * opens a game with a fresh round ([openGame]), and the way back, or leaving the tab, closes it ([closeGame],
 * [leaveTab]). The chosen notes are remembered through [SettingsStore], and so is the sticker book
 * ([NotesRound.progress]), which Find and Hear feed; the game is not (since 2026-12-03 `notes_game` is read and
 * written by nothing).
 *
 * Since 2026-11-28 it also keeps Hold's round ([hold], the rules [HoldGame]'s own) and gives it the microphone
 * ([engine], only while Hold's balloon is on screen and the microphone is allowed), the tick (a session of [player] for
 * [MetronomePlayer.Owner.RUN] from the note's start until the click after its last beat has sounded), the storage (the
 * length, the notes that keep their balloon) and the log.
 *
 * Since 2026-12-03 it keeps the scales game's round too ([scales], the rules [ScaleGame]'s own): the step she is on (the four
 * pictures, the stickers, a round), the round of the sticker she taps ([ScaleChoice.turnOf]), the microphone as Hold's (only while the scales staff is on screen, with the phone's one word
 * on the microphone for both games), a tracker of its own, the recording, the stickers ([ScaleProgress]) and the log.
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
    private val scaleRecorder: ScaleRecorder,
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
        scaleRecorder: ScaleRecorder,
    ) : this(settings, tonePlayer, clock, logger, engine, player, recorder, scaleRecorder, Random.Default)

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

    // The first round is Find's notes, on the grid: no game is open until a tile is tapped.
    private val _state = MutableStateFlow(
        open(
            StaffNotes.sanitize(settings.loadPracticeNotes()),
            NotesGame.FIND,
            settings.loadNoteSound(),
            settings.loadNoteProgress(),
            previous = null,
            gameOpen = false,
        ),
    )
    val state: StateFlow<NotesRound> = _state.asStateFlow()

    /** Hold's tracker, the view model's one: the room's floor it learned goes from one round to the next. */
    private val tracker = NoteOnsetTracker()

    /** Hold's round while Hold is the game ([newHoldRound]); null before Hold was first opened. */
    private var holdGame: HoldGame? = null

    /**
     * What drew the round's notes ([HoldRecorder.start]): the seed of its own random, drawn from the view model's, and the
     * note on screen before it.
     */
    private var holdSeed = 0L
    private var holdPrevious: Int? = null

    /** Hold's microphone: its balloon on screen, the frames reaching [holdGame], the round's recording ([Ear]). */
    private val holdEar = Ear()

    private val _hold = MutableStateFlow(HoldUiState(round = idleHoldRound()))
    val hold: StateFlow<HoldUiState> = _hold.asStateFlow()

    // What the phone says of the microphone, for Hold and the scales game both: not allowed until the phone says so,
    // which the screen asks as it opens either ([onHoldPermission]).
    private val _mic = MutableStateFlow(MicAccess())
    val mic: StateFlow<MicAccess> = _mic.asStateFlow()

    /** The tick's session while one is kept, the beats its stretch asked, and its clicks counted so far. */
    private var tickSession: Long? = null
    private var tickBeats = 0
    private var clicks = 0

    /** The wait for the click after the last beat to sound before the tick stops. */
    private var tickStopJob: Job? = null

    init {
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
            delay(FEEDBACK_MS.milliseconds)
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
            if (lead) delay(LEAD_MS.milliseconds)
            for ((index, midi) in shown.phrase.withIndex()) {
                _state.update { it.copy(sounding = index) }
                soundNote(midi, NOTE_MS)
                delay(NOTE_MS.milliseconds)
                _state.update { it.copy(sounding = null) }
                delay(GAP_MS.milliseconds)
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
     * Throws the round away: score, streak and any feedback in progress go, the chosen notes, the game and its being
     * open stay, and a new note or phrase is drawn. Called by Again on the summary; the new round does not open with
     * the note just answered, but for the scales game, which plays the same thing again in the same form and range (since
     * 2026-12-22) and does nothing where none is up (the ⬅️ and Again in one frame). Leaving the tab is [leaveTab], which closes the
     * game as well.
     */
    fun resetRound() {
        val current = _state.value
        if (scalesOpen && !_scales.value.playing) return
        val again = _scales.value.turn.takeIf { scalesOpen }
        startRound(current.practiceNotes, current.game, current.gameOpen, scaleTurn = again)
    }

    /**
     * The tab was left (`MainScreen`'s `onLeaveTab`, from the tab bar and the rail): the round is
     * thrown away and the game closed, so the next visit opens on the grid. Hold's microphone closes as `left`, and the
     * scales game's with it. The grid
     * does not come back by a way the child chose, so nothing is logged as `notes.grid`. The game left is kept as
     * [closeGame] keeps it ([lastSeen]), so the next game a tile opens avoids what the child saw in it; a tab left again
     * over the grid (a switch to another tab and on) keeps what is kept.
     */
    fun leaveTab() {
        startRound(_state.value.practiceNotes, NotesGame.FIND, gameOpen = false)
    }

    /**
     * Adds or removes [midi] from the notes asked ([StaffNotes.toggled]: the last note stays), saved at once. Any
     * change starts a fresh round from the new set, so the score always belongs to one set
     * of notes. The scales game asks none of them and has no picker, so it does nothing there.
     */
    fun togglePracticeNote(midi: Int) {
        if (scalesOpen) return
        val current = _state.value
        val notes = StaffNotes.toggled(current.practiceNotes, midi)
        if (notes == current.practiceNotes) return
        settings.savePracticeNotes(notes)
        startRound(notes, current.game, current.gameOpen)
    }

    /**
     * A tile of the grid was tapped: [game] opens with a fresh round over the chosen notes, also when it is the game
     * that was open last (a tile always opens a new round). Nothing is remembered: the next visit opens on the grid.
     * Hold is shown at once, its microphone card first if the phone has not allowed the microphone ([onHoldPermission]). The
     * scales game opens on its four pictures every time, with no round and its microphone closed (since 2026-12-22): a
     * sticker starts one ([playScale]).
     */
    fun openGame(game: NotesGame) {
        // First, so the log reads in the order it happened: the tile, then the phrase a Hear round draws as it opens.
        logger.i(LogTags.NOTES, "notes.game", "game" to game.name.lowercase())
        startRound(_state.value.practiceNotes, game, gameOpen = true)
    }

    /**
     * The way back to the grid ([via]: `back_key`, `back_button` or `not_now`, logged as `notes.grid`): the round is
     * thrown away and Hold's microphone closes as `grid`, before anything else can close it as another reason (the scales
     * game's closes too, unlogged). The
     * closed tab holds Find's notes again ([NotesRound.game] is only shown while [NotesRound.gameOpen]), so a game
     * left, Hear's phrase or Hold's balloon, is never drawn, played or listened to on the grid. The game left is kept
     * ([lastSeen]) for the next game to avoid. Nothing if the grid is already up.
     */
    fun closeGame(via: String) {
        if (!_state.value.gameOpen) return
        closeHold("grid")
        startRound(_state.value.practiceNotes, NotesGame.FIND, gameOpen = false)
        logger.i(LogTags.NOTES, "notes.grid", "via" to via)
    }

    /**
     * The game the child last saw, kept while the grid has replaced it, as the round the next game avoids ([shown]): its
     * [NotesRound.currentMidi] is the note on screen in it (Hold's balloon, where the round's own is a hidden Find note;
     * Find's note; Hear's note asked), and a Hear phrase's first note is its own. The grid's round is a hidden Find round
     * nobody saw, so the game opened from it avoids this one instead ([startRound]). Null while a game is open, before any
     * game was left (the first game of a visit to a fresh tab avoids nothing: nobody saw the grid's round) and after the
     * scales game, which had no one note on screen.
     */
    private var lastSeen: NotesRound? = null

    /**
     * [round] as the child sees it, for the next round to avoid: Hold's own state has the balloon, so a Hold round's note is
     * the balloon's; the scales game's staff runs a whole scale with no one note on screen, so it has none to avoid (null),
     * and not the hidden Find round the tab keeps under it.
     */
    private fun shown(round: NotesRound): NotesRound? = when (round.game) {
        NotesGame.HOLD -> round.copy(currentMidi = _hold.value.round.midi)
        NotesGame.SCALES -> null
        NotesGame.FIND, NotesGame.HEAR -> round
    }

    /**
     * A fresh round of [game] over [notes], not opening with what is on screen; any feedback or playback in progress is
     * cut, and Hold's and the scales game's microphones closed and their recordings ended (the screen opens a microphone
     * again for a balloon or a scales staff on screen). [gameOpen] is the new
     * round's: every caller says it, so a round replaced never closes the game by default. Where the round replaced is the
     * grid, what is on screen is the game the grid replaced ([lastSeen]); only what the new round avoids comes from it, the
     * phrase counter, the sound and the book are the grid's, which has them as they were left. After the scales game the new
     * round avoids nothing ([shown]). A summary still waiting to come up is dropped with the round. [scaleTurn] is the
     * scales game's round (a tapped sticker's, Again's or the name button's); with none it is on its four pictures.
     */
    private fun startRound(notes: Set<Int>, game: NotesGame, gameOpen: Boolean, scaleTurn: ScaleTurn? = null) {
        endRound()
        val replaced = _state.value
        val seen = if (replaced.gameOpen) shown(replaced) else lastSeen
        _state.value = open(notes, game, replaced.soundOn, replaced.progress, replaced, gameOpen, avoid = seen)
        // A game replaced by the grid is remembered; a game opened forgets it; the grid replaced by the grid keeps it.
        when {
            gameOpen -> lastSeen = null
            replaced.gameOpen -> lastSeen = seen
        }
        if (game == NotesGame.HOLD) newHoldRound(previous = seen?.currentMidi)
        if (game == NotesGame.SCALES && scaleTurn != null) newScaleRound(scaleTurn) else dropScaleRound(page = null)
    }

    /**
     * Everything a round has going ends: the sound cut, both microphones closed (Hold's logged as `left`), both recordings
     * ended as they stand, and a scales summary still waiting to come up dropped. A round replaced and the view model
     * cleared both end so.
     */
    private fun endRound() {
        cutSound()
        val round = holdGame?.state // as it stands: the microphone closing sets a growing balloon waiting again
        closeHold("left")
        endRecording(round)
        closeScales()
        scaleSummaryJob?.cancel()
        endScaleRecording()
    }

    /**
     * A fresh round ([NotesRound.open]), nothing sounding yet; Hear's first phrase is logged. [previous] is the round it
     * replaces, whose phrase counter it goes on from; [avoid] the round it does not open with again (null: nothing).
     */
    private fun open(
        notes: Set<Int>,
        game: NotesGame,
        soundOn: Boolean,
        progress: NoteProgress,
        previous: NotesRound?,
        gameOpen: Boolean,
        avoid: NotesRound? = previous,
    ): NotesRound =
        NotesRound.open(notes, game, soundOn, progress, random, previous, gameOpen, avoid).also { if (it.hearing) logPhrase(it) }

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
        closeScales()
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

    override fun onCleared() = endRound()

    /** The round being recorded ends as it stands ([round]: as it stood before its microphone closed, where that came first). */
    private fun endRecording(round: HoldState? = holdGame?.state) = holdEar.endRecording { round?.let(recorder::end) }

    // ---- Hold ----

    /**
     * The phone's word on the microphone now ([mic]), asked whenever Hold or the scales game shows; taken away, the
     * microphone closes. One phone, one word: it is Hold's and the scales game's both (the names stay Hold's, which had
     * them first).
     */
    fun onHoldPermission(granted: Boolean) {
        _mic.update { it.seen(granted) }
        if (!granted) {
            closeHold("left")
            closeScales()
        }
    }

    /** The child's answer to the phone's question, for both games; [canAskAgain] false after a no: the card offers Settings. */
    fun onHoldPermissionAnswer(granted: Boolean, canAskAgain: Boolean) {
        _mic.value = MicAccess.answered(granted, canAskAgain)
    }

    /**
     * Not now on the microphone card (`not_now`): Hold's goes back to the grid ([closeGame]); the scales game's, which comes up as a
     * sticker is tapped, back to the stickers ([scaleBack], since 2026-12-22).
     */
    fun onHoldNotNow() = if (_state.value.game == NotesGame.SCALES) scaleBack("not_now") else closeGame("not_now")

    /**
     * Hold's balloon came on screen ([shown]), and the microphone opens for it when the phone allows it ([startHolding]),
     * or it left the screen, for the picker or the summary, and the microphone closes. The screen's lifecycle effect opens
     * it too as the app comes back or the phone says yes ([startHolding]); opening it twice opens one. The scales game's
     * way ([onScaleOnScreen]), and Hold's too since 2026-12-03: until then only the screen's effect opened Hold's, keyed
     * on this as well.
     */
    fun onHoldOnScreen(shown: Boolean) {
        holdEar.onScreen = shown
        if (shown) startHolding() else closeHold(if (_hold.value.round.roundOver) "summary" else "picker")
    }

    /**
     * Opens the microphone for Hold's balloon: only in Hold, with its balloon on screen and the phone's yes, before the
     * round's end; nothing if it is open.
     */
    fun startHolding() {
        val hold = _hold.value
        if (_state.value.game != NotesGame.HOLD || !holdEar.onScreen || !_mic.value.granted || hold.round.roundOver) return
        if (holdEar.isOpen) return
        holdGame?.let { game ->
            holdEar.record { recorder.start(_state.value.practiceNotes, game.rules, tracker.rules, tracker.floor, holdSeed, holdPrevious) }
        }
        _hold.update { it.copy(listening = true, micFailed = false) }
        logger.i(LogTags.NOTES, "notes.hold", "action" to "open")
        holdEar.open(::onHoldFrame, onEnd = { closeHold("left") }) { e ->
            logger.w(LogTags.NOTES, "notes.hold_error", "message" to e.message, error = e)
            stopTick()
            _hold.update { it.copy(listening = false, micFailed = true) }
            logger.i(LogTags.NOTES, "notes.hold", "action" to "close", "reason" to "error")
        }
    }

    /**
     * One listening game's microphone, Hold's and the scales game's alike (one class since 2026-12-03; each game had these
     * three as fields of its own, and the failing path twice): whether its picture is [onScreen] (the balloon, the staff:
     * not the picker, the summary, the microphone card or the grid; the view model's alone to know, no screen reads it), the
     * job that hears the frames while it is open, and whether the round is being recorded, from its first listening to its
     * end. Never two open: one game is open at a time.
     */
    private inner class Ear {
        var onScreen = false
        var recording = false
            private set
        private var job: Job? = null

        val isOpen: Boolean get() = job?.isActive == true

        /**
         * Opens the microphone ([TunerEngine.pitchFrames]): its frames to [onFrame] until the flow ends ([onEnd]) or fails ([onFailed]). A
         * flow that fails before its first suspension (a microphone that would not open) has run [onFailed] before there is
         * a job to keep, so the ear is closed here and not by [close], which would not find it open.
         */
        fun open(onFrame: (PitchFrame) -> Unit, onEnd: () -> Unit, onFailed: (Exception) -> Unit) {
            job = engine.pitchFrames()
                .onEach { onFrame(it) }
                .onCompletion { e -> if (e == null) onEnd() }
                .catch { e ->
                    if (e !is Exception) throw e
                    job = null
                    onFailed(e)
                }
                .launchIn(viewModelScope)
                .takeIf { it.isActive }
        }

        /** Closes the microphone; false, with nothing done, if it was closed. */
        fun close(): Boolean {
            val open = job ?: return false
            job = null
            open.cancel()
            return true
        }

        /** The round's recording starts ([start]), once a round. */
        fun record(start: () -> Unit) {
            if (recording) return
            recording = true
            start()
        }

        /** The round being recorded ends as it stands ([end]); nothing if none is. */
        fun endRecording(end: () -> Unit) {
            if (!recording) return
            recording = false
            end()
        }
    }

    /**
     * The app came back, or the phone said yes to the microphone: opens it for the listening game whose picture is on screen
     * ([startHolding], [startScaleListening]; each asks its own game, so at most one opens).
     */
    fun startListening() {
        startHolding()
        startScaleListening()
    }

    /** The tab was left or the app went away: closes the listening games' microphone, and Hold's tick with it. */
    fun stopListening() {
        closeHold("left")
        closeScales()
    }

    /**
     * Closes the microphone for [reason] (`left`, `picker`, `summary`, `grid`, `error`), logged once; nothing if it is closed.
     * A balloon growing under it waits again ([HoldGame.stopped], since 2026-12-22).
     */
    private fun closeHold(reason: String) {
        if (!holdEar.close()) return
        stopTick()
        val round = holdGame?.stopped()
        _hold.update { it.copy(listening = false, round = round ?: it.round) }
        logger.i(LogTags.NOTES, "notes.hold", "action" to "close", "reason" to reason)
    }

    /**
     * A fresh Hold round over the chosen notes, not opening with [previous]; the tracker forgets the last note.
     * [startRound], its one caller, has ended the round before it and its recording.
     */
    private fun newHoldRound(previous: Int?) {
        stopTick()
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
        if (holdEar.recording) game.result?.let { recorder.frame(frame, it, tracker.sounding, tracker.floor, after) }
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
            delay((event.msUntilAudible() + TICK_TAIL_MS).milliseconds)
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

    // ---- Scales ----

    /**
     * The scales game's own tracker ([ScaleGame.newTracker], under [ScaleGame.TRACKER_RULES]: a three-frame median, where
     * Hold's [tracker] keeps the shared five, with which a slurred scale 40 cents flat stalled), reset at each new round;
     * the room's floor it learned goes from one round to the next.
     */
    private val scaleTracker = ScaleGame.newTracker()

    /** The scales round while one is played or its summary is up ([newScaleRound]); null on the four pictures, the stickers and the grid. */
    private var scaleGame: ScaleGame? = null

    /** The scales game's microphone: its staff on screen, the frames reaching [scaleGame], the round's recording ([Ear]). */
    private val scaleEar = Ear()

    /** The green second after the last note ([FEEDBACK_MS]), at whose end the summary comes up. */
    private var scaleSummaryJob: Job? = null

    private val _scales = MutableStateFlow(idleScales())
    val scales: StateFlow<ScaleUiState> = _scales.asStateFlow()

    /**
     * What the scales game holds before a sticker was tapped: the stored choice and stickers, and a turn nobody sees (the state always
     * has one). Nothing is logged: a round begins when a sticker is tapped.
     */
    private fun idleScales(): ScaleUiState {
        val choice = settings.loadScaleChoice()
        val turn = choice.turnOf(KeyScale(ScaleKey.G_MAJOR))
        val progress = settings.loadScaleProgress()
        return ScaleUiState(turn, ScaleState(ScaleNotes.of(turn.scale)), choice, progress, startProgress = progress)
    }

    /** One of the four pictures was tapped (since 2026-12-22): the stickers of [kind] come up. Nothing starts and nothing is logged. */
    fun openScalePage(kind: ScaleKind) {
        if (!scalesOpen || _scales.value.playing) return
        _scales.update { it.copy(page = kind) }
    }

    /**
     * A sticker was tapped (since 2026-12-22, spec `2026-12-22-scales-tap-to-play-design.md`: what she taps is what she plays): a round
     * of [item] in the chosen form over its own range ([ScaleChoice.turnOf]). While a round is up a second sticker does nothing (two
     * fingers on two stickers, or a tap let go as the round came).
     */
    fun playScale(item: ScaleItem) {
        val scales = _scales.value
        if (!scalesOpen || scales.playing) return
        startRound(_state.value.practiceNotes, NotesGame.SCALES, gameOpen = true, scaleTurn = scales.choice.turnOf(item))
    }

    /** A chip of Minor as (one of three since 2026-12-22): every minor scale's form from now on, saved at once. It starts nothing, and is the stickers' alone. */
    fun chooseScaleForm(mode: Mode) {
        if (!scalesOpen || _scales.value.playing) return
        saveChoice(_scales.value.choice.withForm(mode))
    }

    /**
     * One step back in the scales game (since 2026-12-22), for the ⬅️ (`back_key`), the phone's Back (`back_button`) and the microphone
     * card's Not now (`not_now`): from a round or its summary to the stickers of the kind she was in, logged as `notes.scale_list`; from
     * the stickers to the four pictures; from them to the grid ([closeGame]). A round left ends as a replaced one does ([endRound]): its
     * microphone closes, its recording ends as it stands, and a summary still waiting never comes up. A fifth already saved stays.
     */
    fun scaleBack(via: String) {
        if (!scalesOpen) return
        val scales = _scales.value
        when {
            scales.playing -> {
                endRound()
                dropScaleRound(page = scales.page)
                logger.d(LogTags.NOTES, "notes.scale_list", "kind" to scales.turn.item.kind.name.lowercase(), "via" to via)
            }
            scales.page != null -> _scales.update { it.copy(page = null) }
            else -> closeGame(via)
        }
    }

    /** Whether the scales game is the open game, on any of its steps. */
    private val scalesOpen: Boolean get() = _state.value.let { it.gameOpen && it.game == NotesGame.SCALES }

    /** No scales round any more: the stickers of [page], or with none the four pictures. What the round had going has ended ([endRound]). */
    private fun dropScaleRound(page: ScaleKind?) {
        scaleGame = null
        _scales.update { it.copy(page = page, playing = false, summaryUp = false) }
    }

    /**
     * The name button (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "How far"): the round's thing one range further,
     * round again after its furthest ([ScaleChoice.further]), saved, and the round afresh on the same thing in the same form at the
     * new range ([ScaleChoice.turnOf]: a minor's harmonic round stays the harmonic). Only while a round is up, also in the green second
     * after the last note. The round before is ended as any replaced round is ([startRound]: its recording, a summary still
     * waiting), and as the staff is still on screen the microphone opens again for the new round ([startScaleListening]): no
     * screen change reports it, as the summary's going does for Again. Logged as `notes.scale_far`, then the round's `notes.scale`.
     */
    fun scaleFurther() {
        val current = _state.value
        if (!scalesOpen || !_scales.value.playing) return
        val turn = _scales.value.turn
        val choice = _scales.value.choice.further(turn.item)
        saveChoice(choice)
        logger.d(
            LogTags.NOTES, "notes.scale_far",
            "key" to turn.item.storedName,
            "shape" to turn.scale.shape.name,
            "span" to choice.rangeOf(turn.item).name,
        )
        startRound(current.practiceNotes, NotesGame.SCALES, gameOpen = true, scaleTurn = choice.turnOf(turn.item, turn.scale.mode))
        startScaleListening()
    }

    /** [choice] saved and shown; one that changes nothing is not written. */
    private fun saveChoice(choice: ScaleChoice) {
        if (choice == _scales.value.choice) return
        settings.saveScaleChoice(choice)
        _scales.update { it.copy(choice = choice) }
    }

    /**
     * The scales staff came on screen ([shown]), and the microphone opens for it when the phone allows it ([startScaleListening]),
     * or it left the screen, for the summary, the stickers or the grid, and the microphone closes. The screen's lifecycle
     * effect opens it too as the app comes back ([startScaleListening]); opening it twice opens one. Hold's balloon opens
     * its microphone the same way ([onHoldOnScreen]).
     */
    fun onScaleOnScreen(shown: Boolean) {
        scaleEar.onScreen = shown
        if (shown) startScaleListening() else closeScales()
    }

    /**
     * Opens the microphone for the scales staff: only in the open scales game, with its staff on screen and the phone's yes,
     * before the round's end; nothing if it is open. Not logged (the spec names four events). The round's recording starts
     * at its first listening.
     */
    fun startScaleListening() {
        val scales = _scales.value
        val current = _state.value
        if (current.game != NotesGame.SCALES || !current.gameOpen) return
        if (!scaleEar.onScreen || !_mic.value.granted || scales.round.roundOver) return
        if (scaleEar.isOpen) return
        val game = scaleGame ?: return
        scaleEar.record { scaleRecorder.start(scales.turn.scale, game.rules, scaleTracker.rules, scaleTracker.floor, seed = null, previous = null) }
        _scales.update { it.copy(listening = true, micFailed = false) }
        scaleEar.open(::onScaleFrame, onEnd = ::closeScales) { e ->
            logger.w(LogTags.NOTES, "notes.scale_error", "message" to e.message, error = e)
            _scales.update { it.copy(listening = false, micFailed = true) }
        }
    }

    /** Closes the scales microphone; nothing if it is closed. Not logged. */
    private fun closeScales() {
        if (!scaleEar.close()) return
        _scales.update { it.copy(listening = false) }
    }

    /** The scales round being recorded ends as it stands. */
    private fun endScaleRecording() = scaleEar.endRecording { scaleGame?.let { scaleRecorder.end(it.state) } }

    /**
     * A fresh scales round of [turn]; its tracker forgets the note it heard last. [startRound], its one caller, has ended the round before
     * it (its recording, and a summary still waiting to come up). Logged as `notes.scale`.
     */
    private fun newScaleRound(turn: ScaleTurn) {
        scaleTracker.reset()
        val game = ScaleGame(ScaleNotes.of(turn.scale), tracker = scaleTracker)
        scaleGame = game
        _scales.update {
            it.copy(turn = turn, round = game.state, startProgress = it.progress, page = turn.item.kind, playing = true, summaryUp = false)
        }
        logger.d(
            LogTags.NOTES, "notes.scale",
            "key" to turn.item.storedName,
            "mode" to turn.scale.mode.name,
            "shape" to turn.scale.shape.name,
            "span" to turn.scale.span.name,
            "notes" to game.state.notes.joinToString(" ") { it.midi.toString() },
        )
    }

    /** One frame of the microphone to the scales round, and what follows from it: the recording, each note's log line, the end. */
    private fun onScaleFrame(frame: PitchFrame) {
        val game = scaleGame ?: return
        val before = game.state
        // After the last note frames change nothing: the game's state and its tracker's result stay where the last frame left them.
        if (before.roundOver) return
        val after = game.onFrame(frame)
        if (scaleEar.recording) game.result?.let { scaleRecorder.frame(frame, it, scaleTracker.sounding, scaleTracker.floor, after) }
        _scales.update { it.copy(round = after) }
        // One frame can credit two notes: a note the phone did not hear, then the one she played after it.
        for ((index, note) in after.playedSince(before.played.size)) logNote(index, note)
        if (after.roundOver) endScaleRound(after)
    }

    /** The note credited at [index] of the round: wanted, heard (`none` when the phone did not hear it) and its mark. */
    private fun logNote(index: Int, note: PlayedNote) {
        logger.d(
            LogTags.NOTES, "notes.scale_note",
            "index" to index,
            "wanted" to note.pitch.midi,
            "heard" to note.heard,
            "mark" to note.mark.word,
        )
    }

    /**
     * The last note played: the sticker of the thing played saved ([ScaleProgress.afterRound]: a fifth more, one back if a note was shown,
     * none either way if a note went unheard), the round logged and its recording ended, the microphone closed, and the summary up a green second
     * ([FEEDBACK_MS]) later, so "🎉 That's it!" is seen first. The notes' sticker book is not touched.
     */
    private fun endScaleRound(round: ScaleState) {
        val scales = _scales.value
        val progress = scales.progress.afterRound(scales.turn.item, shown = round.anyShown, unheard = round.anyUnheard)
        if (progress != scales.progress) {
            settings.saveScaleProgress(progress)
            _scales.update { it.copy(progress = progress) }
        }
        logger.i(
            LogTags.NOTES, "notes.scale_round",
            "first" to round.score,
            "shown" to round.played.count { it.mark == ScaleMark.SHOWN },
            "notes" to round.notes.size,
        )
        endScaleRecording()
        closeScales()
        scaleSummaryJob?.cancel()
        scaleSummaryJob = viewModelScope.launch {
            delay(FEEDBACK_MS.milliseconds)
            _scales.update { it.copy(summaryUp = true) }
        }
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
