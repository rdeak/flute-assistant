// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hr.bertlab.fluteassistant.audio.OutputRoute
import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.audio.flute.FluteTonePlayer
import hr.bertlab.fluteassistant.audio.metronome.BeatEvent
import hr.bertlab.fluteassistant.audio.metronome.MetronomePlayer
import hr.bertlab.fluteassistant.audio.tuner.TunerEngine
import hr.bertlab.fluteassistant.core.MonotonicClock
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.core.log.Logger
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.flute.BookStore
import hr.bertlab.fluteassistant.domain.flute.ListenRecorder
import hr.bertlab.fluteassistant.domain.flute.ListenRun
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.Pace
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.TuneInbox
import hr.bertlab.fluteassistant.domain.listen.FrameSummary
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.ListenRules
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.settings.MetronomeSettings
import hr.bertlab.fluteassistant.domain.settings.SettingsStore
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The flute tab. The rules are plain classes in `domain` (the score and its keys in `domain/score`, `engrave`,
 * `perform` and `edit` since 2026-11-26; Your turn and the shelf in `domain/flute`), and this class gives them the
 * clock, the sound, the microphone, the storage and the log:
 *
 * - **Writing.** [ScoreWriter] turns key presses and releases into the tune, a score (since 2026-11-26, the MusicXML
 *   stage): a key sounds through [FluteTonePlayer] while it is held, its note (or the rest key's silence) grows at each
 *   of [HoldLength.growAtMs] and takes the length the hold made; a key let go of and pressed again at once goes on with
 *   the same note. The breath key adds a breath, erase drops the last step. A hold is counted at the writing pace
 *   ([ScoreWriter.WRITING_PULSE], since 2026-11-17), never the metronome's;
 *   Play and Your turn count in the metronome's [Pulse], read from [MetronomeSettings] (the one owner
 *   of the tempo and the beat, which the speed panel sets through [setBpm] and [setTimeSignature]).
 * - **Play.** [Playback.steps] says when each step sounds and where the metronome's clicks fall;
 *   [FluteUiState.beatPulse] counts them for the animal's hop and
 *   [Playing.at] says how far into the playing step the last one fell.
 * - **Your turn**, on the beat since 2026-11-27 ([BeatRun]). [startListening] lays the tune on the beat ([Timetable]),
 *   opens the session, starts the run's own tick ([MetronomePlayer], owner RUN, at the metronome's pulse as it is then,
 *   silent with the bell off, [setTick]; no tick, no run) and opens the tuner's microphone ([TunerEngine]). After a bar's
 *   count-in the tune runs and never waits; the run is fed the frames and the tick's clicks, each with where the clocks
 *   put it on the frames' timeline (none on Bluetooth while the tick sounds, [OutputRoute]), and gives each note its
 *   mark. The animal hops when a click is heard, to that click's place ([FluteUiState.beatPlace]), counted on
 *   [FluteUiState.beatPulse] with no timer of its own. The run ends by itself after its last note's sound or two silent
 *   bars; Stop ([stopRun]), erase, the speed knob, the book button, a key, a file, the tick ending and leaving the tab
 *   end it early, each stopping its tick, and keep the marks so far; any change to the tune clears them (the speed
 *   panel ends a run, so the pulse cannot change during one). The old run, [ListenRun], is never started and goes with
 *   its code. [onMicResult]
 *   receives the phone's answer about the microphone; a no shows the microphone card
 *   ([FluteUiState.micDenied]) until [dismissMic], with Settings on it once the phone will not ask
 *   again ([FluteUiState.micBlocked]).
 * - **Books.** The shelf is read off the main thread when the view model is made ([BookStore]); until it has
 *   loaded the staff is empty, in the metronome's beat, and nothing writes the tune, saves or opens a book. The tune is
 *   saved to the open book (with the metronome's speed and beat) on every change ([save]); which book is open is a
 *   setting. [openBook] switches to another of the [Songbook.SIZE] books: the book left keeps the metronome's speed
 *   and beat as they are at that moment, and the metronome takes the opened book's. The open book follows the
 *   metronome's beat ([onBeat]): a new beat writes its bars again and saves it, the line, the marks and the chosen step
 *   as they were.
 *
 * Activity-scoped, so the tune survives tab switches and rotation; [enterTab] and [leaveTab]
 * follow the tab's visibility so the player is open only while the flute is on screen.
 * [openSpeed] and [openShelf] end the playback, the listening and a held key before the
 * metronome's ring or the shelf takes the stage.
 *
 * Logs under [LogTags.FLUTE]: `flute.note` per note ended (midi, heldMs, length, added: false
 * at the cap, joined: joined to the note before; replaced: it took the chosen step's place, since 2026-11-24), `flute.rest`
 * per rest ended (heldMs, length, added, replaced), `flute.rejoin` (midi, none for the rest, gapMs) when a key let go of
 * goes on, `flute.breath` (added: false at the cap or right after a breath; replaced), `flute.select` (index: the step
 * chosen on the staff, none when let go; reason: tap; key or breath, the key that changed it (key with an index: a
 * split hold went on with its step, chosen again); or play, listen, book, speed or leave when that let it go; since
 * 2026-11-24), `flute.join` (waiting: true when the ⌒ key set a join, false when its
 * second tap cancelled one or there was nothing to join from), `flute.join_cancel` (reason: rest, breath, erase,
 * select, play, listen, book, speed or leave: a waiting join dropped), `flute.sign` (waiting: true when the ♯♭ key set a sign, false when its
 * second tap dropped it, since 2026-11-17), `flute.sign_cancel` (reason: erase, play, listen, book, speed or leave: a waiting sign
 * dropped), `flute.octave` (octave: 1 to 4, when an octave pill changed the octave the keys write in, since
 * 2026-11-18), `flute.play` (notes, rests, bpm, time), `flute.play_done`,
 * `flute.stop` (reason: pill, key, erase, leave, speed or book), `flute.erase` (left; selected: the chosen step erased),
 * `flute.speed_open` and `flute.speed_done` (bpm, time), `flute.shelf_open` (book: the open
 * one's index), `flute.book_open` (from, to, notes: the steps in the book opened, bpm and time:
 * what the metronome must be set to, none for an empty book, which leaves it alone) and
 * `flute.shelf_close` (book, when the open book was picked again and nothing changed); while
 * listening on the beat (since 2026-11-27), `flute.listen` (notes; countIn: the count-in's clicks; run: beat; tick: whether
 * the run's tick sounds), `flute.listen_refused` (reason: tick, the player would not start the run's tick; at `w`),
 * `flute.timing` (source: sound, clock or none, where the clicks' time came from; anchorMs: where the count-in's first
 * click is heard on the run's timeline, none when nothing measured it; after the count-in, and again whenever the source
 * changes, since the final review of 2026-11-27), `flute.given` (index,
 * mark: what the step earned, or long when its mark changed; heard: the note heard for it; offMs: how far its start was
 * from its time's; soundedMs; cents; each none when not known), `flute.tick` (on: the speed panel's switch for the
 * tick turned); the old run's, no longer written since 2026-11-27 (`ListenRun` stays until it goes): `flute.heard` (index, expected, heard, fresh, verdict:
 * right, retry, ignored or wrong: the pitch, at the note's onset; cents: where it locked, from
 * the expected note), `flute.held` (index, heldMs: the note became long enough and earned its
 * mark; mark: first_try, retry, high or low; cents: the median of its pitch off the written note),
 * `flute.short` (index, heldMs, needMs: it stopped before that; faded: it had faded away first;
 * mark: short when the run moved on, none when it waits), `flute.changed` (index, mark: long; soundedMs, writtenMs,
 * cents: the mark of a note already marked changed, since 2026-11-16), `flute.repeat_forgiven` (index), `flute.listen_summary` every
 * [ListenRules.SUMMARY_FRAMES] frames (the tuner's summary fields, gate, expected, hearing),
 * `flute.hearing` (hearing, levelMean) when it changes, `flute.listen_done` (stars, retries, high,
 * low, short, long, tongued, early, late, other, nothing: the marks of each kind; often: missed, late or early, the
 * ended screen's line, none for none; the old run's bpm, pairs, knob and speed went with it), `flute.listen_stop`
 * (reason: pill, key, erase, leave, speed, book, tick: the run's tick ended by itself, or silent: the run ended by itself
 * after two bars of nothing; over: the run had ended and its screen stood), `flute.listen_error`
 * (message) and `flute.mic` (granted). Since stage 2 (a file opened with the app): `flute.file_placed` (book, replaced:
 * the book held a tune, notes: its steps, key: its fifths, pickup: in sixteenths), `flute.file_dropped` (a waiting
 * tune given up) and `flute.library_open` (the credits' button; opened: whether a browser took the page), and from the file opener `flute.file_open` (type, bytes)
 * and `flute.file_refused` (reason); never a word of the file. `flute.stop` and `flute.listen_stop` take reason file too.
 */
@HiltViewModel
class FluteViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val books: BookStore,
    private val metronome: MetronomeSettings,
    private val tonePlayer: FluteTonePlayer,
    private val engine: TunerEngine,
    private val clock: MonotonicClock,
    private val logger: Logger,
    private val recorder: ListenRecorder,
    private val inbox: TuneInbox,
    private val player: MetronomePlayer,
    private val outputRoute: OutputRoute,
) : ViewModel() {

    /** Empty in the metronome's beat until the shelf has loaded ([load]). */
    private val writer = ScoreWriter(Score(time = metronome.config.value.timeSignature))
    private val _state = MutableStateFlow(FluteUiState(score = writer.score, tick = settings.loadListenTick()))

    /** False until the shelf has loaded ([load]): until then nothing writes the tune, saves or opens a book. */
    private var loaded = false

    val state: StateFlow<FluteUiState> = _state.asStateFlow()

    /** Grows the held key's note or rest at each of [HoldLength.growAtMs] while the key stays down. */
    private var growJob: Job? = null
    private var playbackJob: Job? = null
    private var activationJob: Job? = null

    /** The microphone, while "Your turn" listens. */
    private var listenJob: Job? = null
    /** A tapped note sounding until its length is over ([soundStep]); null when none. */
    private var tapSoundJob: Job? = null

    /** The old "Your turn", which waited for each note; never started since 2026-11-27, it goes with `ListenRun`. */
    private var run: ListenRun? = null

    /**
     * A "Your turn" on the beat in progress (since 2026-11-27): the [run], its tick's [session] with the player, its
     * [timetable], whether its tick sounds ([tickHeard], the switch as the run began), its timeline at the end of the
     * newest frame ([heardMs], the frames' hops added up) and that frame ([newest]), and the timing last told ([told]).
     */
    private class BeatRunning(val run: BeatRun, val session: Long, val timetable: Timetable, val tickHeard: Boolean) {
        var heardMs = 0.0
        var newest: PitchFrame? = null
        /** The timing last told to the session and the log; null before the count-in ended. */
        var told: BeatRun.Timing? = null
    }

    /** The run on the beat in progress; null when none, and while an ended run's screen stands. */
    private var beatRun: BeatRunning? = null
    /** The room's own level as the last run left it, which the next one starts from. */
    private var roomFloor: Float? = null
    private val listenSummary = FrameSummary()

    init {
        // After every property above: a load that does not suspend (a test's store) runs through here at once.
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) { load() }
        // The run's tick: its clicks and its end, heard from the start (the player's flows are hot, and a run's first
        // click comes as soon as it starts).
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) { player.beatEvents.collect(::onTick) }
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) { player.sessionEnded.collect(::onTickEnded) }
    }

    /**
     * Reads the shelf ([BookStore], off the main thread), opens the open book, and from then on follows the metronome's
     * beat for it ([onBeat]): the first beat heard is the metronome's now, so a book stored in another beat is written
     * again in it.
     */
    private suspend fun load() {
        val scores = books.loadScores()
        val open = (settings.loadOpenBook() ?: 0).coerceIn(0, Songbook.SIZE - 1)
        writer.open(scores[open])
        loaded = true
        _state.update { it.copy(score = writer.score, openBook = open, books = scores.map(::Book)) }
        // What came in from a file waits for the books (a file can be what starts the app), then shows on the shelf.
        viewModelScope.launch { inbox.opened.collect(::onIncoming) }
        metronome.config.map { it.timeSignature }.distinctUntilChanged().collect(::onBeat)
    }

    /**
     * A file opened with the app was read and checked ([opened]: its tune or its refusal, since stage 2): what runs stops
     * and a held key ends, as the book button does, and the shelf shows it ([FluteUiState.incoming]). Null: nothing waits.
     */
    private fun onIncoming(opened: Opened?) {
        if (opened != null) clearStage(reason = "file")
        _state.update { it.copy(incoming = opened) }
    }

    /**
     * A book of the shelf was tapped while something from a file waits. A tune goes into book [index], which opens (since
     * stage 2, the user: "in case full is choosen override whatever it is inside"): the book left is saved as when another
     * book is opened, the chosen book's old tune is gone, the staff shows the new one and the metronome takes its speed
     * and beat. After a refusal the tap only opens the book, as a tap on the shelf always does ([openBook]), and the
     * refusal goes. Nothing with nothing waiting, and no tune is placed with [index] off the shelf.
     */
    fun placeIncoming(index: Int) {
        val tune = when (val incoming = _state.value.incoming) {
            is Opened.Tune -> incoming.score
            is Opened.Refused -> {
                openBook(index)
                dropIncoming()
                return
            }
            null -> return
        }
        if (!loaded || index !in 0 until Songbook.SIZE) return
        clearStage(reason = "file")
        val open = _state.value.openBook
        // The open book as the child sees it now, not as it was last stored (the final review, M7).
        val replaced = !_state.value.shelf[index].isEmpty
        val shelf = _state.value.books.toMutableList()
        if (index != open) shelf[open] = Book(leaveOpenBook(next = index))
        writer.open(tune)
        takePulseOf(tune)
        books.save(index, tune)
        shelf[index] = Book(tune)
        inbox.clear()
        _state.update { it.copy(score = writer.score, openBook = index, books = shelf, marks = emptyMap(), heardInstead = emptyMap(), incoming = null) }
        logger.i(
            LogTags.FLUTE,
            "flute.file_placed",
            "book" to index,
            "replaced" to replaced,
            "notes" to tune.line.items.size,
            "key" to tune.key.fifths,
            "pickup" to tune.pickup / Duration.SIXTEENTH,
        )
    }

    /** Gives up the tune that waits (`flute.file_dropped`), or lets a refusal go: the shelf's line goes. */
    fun dropIncoming() {
        val incoming = _state.value.incoming
        inbox.clear()
        if (incoming == null) return
        _state.update { it.copy(incoming = null) }
        if (incoming is Opened.Tune) logger.i(LogTags.FLUTE, "flute.file_dropped")
    }

    /**
     * The credits' Tune library was tapped (`flute.library_open`; the frame has no tag of its own); [opened] says whether
     * a browser took the website's tunes page, false on a phone with none, where the button does nothing.
     */
    fun logLibraryOpen(opened: Boolean) {
        logger.i(LogTags.FLUTE, "flute.library_open", "opened" to opened)
    }

    /**
     * The metronome's beat is [time] (when the shelf has loaded, and on every change, from the speed panel or the
     * metronome tab): the open book is written again in it and saved, its line, the marks of the last "Your turn" and
     * the chosen step as they were. A running tune stops and a held key ends first: a tune runs, and a key holds, at one
     * beat.
     */
    private fun onBeat(time: TimeSignature) {
        if (writer.score.time == time) return
        stopRunning(reason = "speed")
        endHeld()
        if (!writer.retime(time)) return
        written()
        store()
    }

    /** The tab came on screen: open the output now so the first press is not late. */
    fun enterTab() {
        tonePlayer.open()
    }

    /**
     * The tab left the screen: silence everything, close the microphone, keep the tune and its marks, give the output back.
     * A tune from a file that waits is given up (another tab, the app left, the activity re-created): it waits only while
     * its shelf is on the screen.
     */
    fun leaveTab() {
        clearStage(reason = "leave")
        dropIncoming()
        tonePlayer.close()
    }

    /**
     * A finger went down on the letter key [key] (0 = C to 6 = B, since 2026-11-18): sound the note it writes at once, its
     * own in the chosen octave, and add it to the tune, or go on with its note ([ScoreWriter]). While the ♯♭ key waits it
     * writes its letter's black note, and D and A do nothing but go on with a hold the touch screen split
     * ([ScoreWriter.takes]); in octave 4 only c⁴ writes.
     */
    fun onKeyPressed(key: Int) {
        if (!loaded) return
        if (!writer.takes(key, clock.nowMillis())) return // a key the keys do not have is not taken either
        hushTap(silence = false) // the key's own note takes the voice
        stopRunning(reason = "key")
        activationJob?.cancel()
        press(key)
        // Sounded after the press, so a key that goes on with its hold sounds the note it wrote, signed or not. Over a held
        // note the new one takes the voice, with no note off, so nothing clicks.
        writer.held?.midi?.let { tonePlayer.noteOn(NoteMath.midiToFrequency(it), TONE_VOLUME) }
    }

    /** The finger lifted off (or slid off) the key [key]; ignored unless that key is the one held. */
    fun onKeyReleased(key: Int) {
        if (holdsNote(key)) letGo()
    }

    /** A screen reader activated the key [key]: sound the note it writes for one beat of the writing pace and add it, a quarter note. */
    fun onKeyActivated(key: Int) {
        onKeyPressed(key)
        if (holdsNote(key)) letGoAfterTap { holdsNote(key) }
    }

    /** A finger went down on the rest key: silence a held note and add a rest that grows while the key stays down, or go on with its rest. */
    fun onRestPressed() {
        if (!loaded) return
        hushTap(silence = true)
        stopRunning(reason = "key")
        activationJob?.cancel()
        if (writer.held?.midi != null) tonePlayer.noteOff()
        press(key = null)
    }

    /** The finger lifted off (or slid off) the rest key; ignored unless the rest is the one held. */
    fun onRestReleased() {
        if (holdsRest()) letGo()
    }

    /** A screen reader activated the rest key: a rest of one beat of the writing pace, a quarter rest. */
    fun onRestActivated() {
        onRestPressed()
        letGoAfterTap(::holdsRest)
    }

    /**
     * The breath key: ends a held key and marks a breath, unless the last step is one already; with a step chosen on the
     * staff the breath takes its place, unless a breath stands beside it. A tapped note is silenced first, as by the
     * rest key: the breath may take its place.
     */
    fun onBreath() {
        if (!loaded) return
        hushTap(silence = true)
        stopRunning(reason = "key")
        endHeld()
        val breath = writer.breath()
        if (breath.added || breath.dropped.any) written()
        logDropped(breath.dropped, reason = "breath")
        if (breath.added) save()
        logger.d(LogTags.FLUTE, "flute.breath", "added" to breath.added, "replaced" to breath.replaced)
        if (breath.replaced) logger.d(LogTags.FLUTE, "flute.select", "index" to null, "reason" to "breath")
    }

    /** Plays the tune from the first step, or stops a playback in progress. Nothing to play, or the flute listening: nothing happens. */
    fun togglePlayback() {
        if (!loaded) return
        if (_state.value.isPlaying) {
            stopPlayback(reason = "pill")
            return
        }
        if (_state.value.isEmpty || _state.value.isListening) return
        hushTap(silence = true)
        endHeld()
        dropWaiting(reason = "play")
        val items = writer.tune
        val pulse = pulse()
        logger.d(
            LogTags.FLUTE,
            "flute.play",
            "notes" to items.count { it is Sounding },
            "rests" to items.count { it is Silence },
            *pulse.fields(),
        )
        // Undispatched, so the first note sounds and lights before this call returns.
        playbackJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            for (step in Playback.steps(items, pulse, writer.score.startAt)) {
                _state.update {
                    it.copy(playing = Playing(step.index), beatPulse = if (step.clickAtStart) it.beatPulse + 1 else it.beatPulse)
                }
                // A slurred note glides on from the note before with no new attack (a tie is one step).
                when {
                    step.midi == null -> Unit
                    step.joined -> tonePlayer.glide(NoteMath.midiToFrequency(step.midi), TONE_VOLUME)
                    else -> tonePlayer.noteOn(NoteMath.midiToFrequency(step.midi), TONE_VOLUME)
                }
                var waited = 0L
                for (moment in step.inside) {
                    delay(moment.atMs - waited)
                    waited = moment.atMs
                    if (moment.at == null) {
                        tonePlayer.noteOff()
                    } else {
                        _state.update { it.copy(playing = Playing(step.index, moment.at), beatPulse = it.beatPulse + 1) }
                    }
                }
                delay(step.durationMs - waited)
            }
            playbackJob = null
            _state.update { it.copy(playing = null) }
            logger.d(LogTags.FLUTE, "flute.play_done")
        }
    }

    /**
     * "Your turn" on the beat (since 2026-11-27): the run's own tick starts, a bar's count-in and then the tune at the
     * knob's speed, never waiting, and the microphone opens; each note is asked what sounded in its time ([BeatRun]).
     * Nothing happens while the tune plays back, while it is listening already, when the tune holds no note, or while
     * something from a file waits on the shelf, which stands over the tab: the phone's yes to the microphone can come
     * after a slow file was read ([onMicResult]). With no tick there is no run.
     */
    fun startListening() {
        if (!loaded) return
        val current = _state.value
        if (current.isPlaying || current.isListening || !current.canListen || current.incoming != null) return
        hushTap(silence = true) // the microphone must not hear a tapped note
        endHeld()
        dropWaiting(reason = "listen")
        if (!beginBeatRun()) return
        listenJob = viewModelScope.launch { listen() }
    }

    /**
     * A new run on the beat. Its session opens first, so the tick's `metronome.start` line, the flute.listen line and
     * the first hop are in it (the final review of 2026-11-27). Then its tick starts, for the run
     * ([MetronomePlayer.Owner.RUN]: a metronome ticking is ended, and the run's starts from its count-in's first click),
     * at the knob's speed and beat, silent with the switch off; when the player will not start it there is no run, and
     * the session closes empty (`flute.listen_refused`). False when there is no tick.
     */
    private fun beginBeatRun(): Boolean {
        val pulse = pulse()
        val tick = _state.value.tick
        val timetable = Timetable.of(writer.tune, pulse, writer.score.startAt)
        val setup = BeatRun.Setup(writer.tune, timetable, floor = roomFloor, tickHeard = tick)
        // The session first, so the tick's metronome.start line is in it (the final review); a refused tick closes it empty.
        recorder.start(setup) // the same value the run has: the session writes down what ran
        val session = player.start(MetronomeConfig(pulse.bpm, pulse.timeSignature), MetronomePlayer.Owner.RUN, audible = tick)
        if (session == MetronomePlayer.NO_SESSION) {
            logger.w(LogTags.FLUTE, "flute.listen_refused", "reason" to "tick")
            recorder.end(emptyMap())
            _state.update { it.copy(soundBusy = true) }
            return false
        }
        val run = BeatRun(setup)
        beatRun = BeatRunning(run, session, timetable, tick)
        listenSummary.reset()
        _state.update { it.copy(listening = run.listening, marks = emptyMap(), heardInstead = emptyMap(), beatPlace = null) }
        logger.d(
            LogTags.FLUTE, "flute.listen",
            "notes" to writer.tune.count { it is Sounding }, "countIn" to timetable.countIn, "run" to "beat", "tick" to tick,
        )
        return true
    }

    /** The screen has said the sound is busy ([FluteUiState.soundBusy]). */
    fun dismissSoundBusy() = _state.update { it.copy(soundBusy = false) }

    /** The tick's switch beside OK in the speed panel: kept, and the next run takes it as it stands (`flute.tick`). */
    fun setTick(on: Boolean) {
        settings.saveListenTick(on)
        _state.update { it.copy(tick = on) }
        logger.d(LogTags.FLUTE, "flute.tick", "on" to on)
    }

    /**
     * A click the player queued. One of the run's tick is told to the run and to the session at once, between the
     * frames, with where the clocks put it on the run's timeline ([clockMs]); click n is counted from the session's bar
     * and beat. The animal hops when the click is heard (as the metronome's light flashes, no later than
     * [MAX_HOP_WAIT_MS]), to the tick's place in the tune, if the run still ticks; past the tune's end it stays.
     */
    private fun onTick(event: BeatEvent) {
        val running = beatRun ?: return
        if (event.sessionId != running.session) return
        val click = (event.click.barIndex * running.timetable.pulse.timeSignature.beatsPerBar + event.click.beatIndex).toInt()
        val clockMs = clockMs(running, event)
        running.run.onClick(click, clockMs)
        recorder.click(click, clockMs)
        val place = running.timetable.placeAt(click) ?: return
        viewModelScope.launch {
            val waitMs = ((event.audibleAtNanos - System.nanoTime()) / 1_000_000).coerceIn(0L, MAX_HOP_WAIT_MS)
            if (waitMs > 0) delay(waitMs)
            if (beatRun?.session != event.sessionId) return@launch
            _state.update { it.copy(beatPlace = place, beatPulse = it.beatPulse + 1) }
        }
    }

    /**
     * Where the clocks put [event]'s click on [running]'s timeline: the newest frame's end there, and how long after that
     * frame was taken the click is heard. Null when the frame has no time of its own, before the first frame, and on
     * Bluetooth while the tick sounds (its clocks are not to be trusted for when the child hears it); switched off,
     * nothing sounds and the beat is the hop on the screen, which the clocks time well.
     */
    private fun clockMs(running: BeatRunning, event: BeatEvent): Double? {
        if (running.tickHeard && outputRoute.bluetooth) return null
        val captured = running.newest?.capturedAtNanos ?: return null
        return running.heardMs + (event.audibleAtNanos - captured) / NANOS_PER_MS
    }

    /** The player ended a session by itself (focus lost, headphones out, a failure): the run whose tick it was ends, as by Stop. */
    private fun onTickEnded(session: Long) {
        if (beatRun?.session != session) return
        stopListening(reason = "tick")
    }

    /**
     * A new run of the tune; its session opens first, so the flute.listen line and the first hop are in it. The animal
     * lands on the first note, or on a rest that opens the tune, with a hop.
     */
    private fun beginRun() {
        val setup = ListenRun.Setup(writer.tune, pulse(), floor = roomFloor, startAt = writer.score.startAt)
        val run = ListenRun(setup).also { this.run = it }
        listenSummary.reset()
        _state.update { it.copy(listening = run.listening, marks = emptyMap(), beatPulse = it.beatPulse + 1) }
        recorder.start(setup) // the same value the run has: the session writes down what ran
        logger.d(LogTags.FLUTE, "flute.listen", "notes" to writer.tune.count { it is Sounding })
    }

    /** Hears the microphone until the job is cancelled; a failure ends the listening. */
    private suspend fun listen() {
        try {
            // Every frame, in order (the engine buffers, it does not conflate): the tracker
            // counts frames, a gap being two in a row, and the main thread is busiest right
            // after a judged note, when the staff scrolls and the animal hops, which is just
            // when the next note's gap frames arrive.
            engine.pitchFrames().collect(::onBeatFrame)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.w(LogTags.FLUTE, "flute.listen_error", "message" to e.message, error = e)
            endListening()
        }
    }

    /** The one wide Stop while the tune runs: ends the playback or the listening, whichever is on. */
    fun stopRun() {
        if (_state.value.isPlaying) stopPlayback(reason = "pill") else stopListening(reason = "pill")
    }

    /**
     * The phone's answer about the microphone, asked for by "Your turn": a yes goes on to listen (unless a file's tune
     * reached the shelf while the question was up, [startListening]), a no shows the microphone card.
     */
    fun onMicResult(granted: Boolean, canAskAgain: Boolean = true) {
        logger.i(LogTags.FLUTE, "flute.mic", "granted" to granted)
        _state.update { it.copy(micDenied = !granted, micBlocked = !granted && !canAskAgain) }
        if (granted) startListening() else dropWaiting(reason = "listen") // Listen to me was tapped, as when it starts
    }

    /** "Not now" on the microphone card: back to the tune. */
    fun dismissMic() {
        _state.update { it.copy(micDenied = false) }
    }

    /**
     * The speed knob was tapped and the metronome's ring is about to take the stage: end the
     * playback (the tempo is about to change), the listening and any held key.
     */
    fun openSpeed() {
        clearStage(reason = "speed")
        logger.d(LogTags.FLUTE, "flute.speed_open", *pulse().fields())
    }

    /** The speed panel's ring: the metronome's tempo, for both tabs ([MetronomeSettings]). */
    fun setBpm(bpm: Int) = metronome.update { it.withBpm(bpm) }

    /** The speed panel's beat buttons: the metronome's beat, for both tabs. */
    fun setTimeSignature(timeSignature: TimeSignature) = metronome.update { it.copy(timeSignature = timeSignature) }

    /** OK on the metronome's ring: the tune is back, its staff in the time signature chosen there (the screen reads the metronome's). */
    fun closeSpeed() {
        logger.d(LogTags.FLUTE, "flute.speed_done", *pulse().fields())
    }

    /**
     * The book button was tapped and the shelf is about to take the stage: end the playback, the
     * listening and any held key, as [openSpeed] does (the tone player stays open).
     */
    fun openShelf() {
        clearStage(reason = "book")
        logger.d(LogTags.FLUTE, "flute.shelf_open", "book" to _state.value.openBook)
    }

    /**
     * A book of the shelf was picked: the book left keeps its tune with the metronome's speed and
     * beat as they are now, the staff shows the book at [index], and the metronome takes that
     * book's speed and beat (its bpm brought onto the ring's range). The metronome stays as it is
     * for an empty book: the child writes it at the speed and beat the metronome has, and the book
     * records them when it is left. Nothing changes when the open book is picked again or [index]
     * is off the shelf.
     */
    fun openBook(index: Int) {
        if (!loaded || index !in 0 until Songbook.SIZE) return
        val open = _state.value.openBook
        if (index == open) {
            logger.d(LogTags.FLUTE, "flute.shelf_close", "book" to open)
            return
        }
        clearStage(reason = "book") // before the tune is read: a held note is part of the book left
        val leaving = leaveOpenBook(next = index)
        val target = _state.value.books[index].score
        writer.open(target)
        val pulse = if (target.isEmpty) null else takePulseOf(target)
        // An empty book has no beat of its own: it takes the metronome's, as the child writes in it.
        writer.retime(metronome.config.value.timeSignature)
        _state.update { s ->
            s.copy(
                score = writer.score,
                openBook = index,
                books = s.books.toMutableList().also { it[open] = Book(leaving) },
                marks = emptyMap(),
                heardInstead = emptyMap(),
            )
        }
        logger.d(
            LogTags.FLUTE,
            "flute.book_open",
            "from" to open,
            "to" to index,
            "notes" to target.line.items.size,
            *pulse.fields(),
        )
    }

    /**
     * The open book is left for book [next] ([openBook], and a file's tune placed in another book): it is saved as the
     * child sees it now, with the metronome's speed and its beat as it is now, even before the beat's change has reached
     * [onBeat], and [next] is the book that opens with the app. Gives the tune it was saved with.
     */
    private fun leaveOpenBook(next: Int): Score {
        onBeat(metronome.config.value.timeSignature)
        val leaving = scoreNow()
        books.save(_state.value.openBook, leaving)
        settings.saveOpenBook(next)
        return leaving
    }

    /** The metronome takes [score]'s speed, brought onto the ring's range, and its beat: the pulse it gives. */
    private fun takePulseOf(score: Score): Pulse {
        val pulse = Pulse(TempoBand.clamp(score.tempo), score.time)
        metronome.update { it.withBpm(pulse.bpm).copy(timeSignature = pulse.timeSignature) }
        return pulse
    }

    /**
     * Drops the step chosen on the staff, or else the last step of the tune; ignored while a key is held or the tune is
     * empty. Stops playback and listening first, and silences a tapped note: one taken out of the tune must not sound on.
     */
    fun eraseLast() {
        if (!loaded) return
        hushTap(silence = true)
        stopRunning(reason = "erase")
        val erase = writer.erase()
        if (erase.dropped.any) { // a waiting join or sign went first, and nothing was erased
            written()
            logDropped(erase.dropped, reason = "erase")
            return
        }
        if (!erase.erased) return
        written()
        save()
        logger.d(LogTags.FLUTE, "flute.erase", "left" to writer.tune.size, "selected" to erase.selected)
    }

    /**
     * Ends a playback in progress, saying what ended it (`pill`, `key`, `erase`, `leave`, `speed`
     * or `book`); its beat hops end with it. Nothing playing: nothing happens.
     */
    private fun stopPlayback(reason: String) {
        if (!_state.value.isPlaying) return
        playbackJob?.cancel()
        playbackJob = null
        tonePlayer.noteOff()
        _state.update { it.copy(playing = null) }
        logger.d(LogTags.FLUTE, "flute.stop", "reason" to reason)
    }

    /**
     * Ends the listening early, saying what ended it (`pill`, `key`, `erase`, `leave`, `speed` or
     * `book`); the marks so far stay. Not listening: nothing happens.
     */
    private fun stopListening(reason: String) {
        if (!_state.value.isListening) return
        // over: the run had ended and only its screen, with the speed line, still stood.
        logger.d(LogTags.FLUTE, "flute.listen_stop", "reason" to reason, "over" to (run == null && beatRun == null && listenJob == null)) // before the session closes, so it is in it
        endListening()
    }

    /**
     * Closes the microphone and clears everything of the listening but the marks; no log line of its own. With
     * [keepScreen] (a finished run with a speed line, since 2026-11-14) the screen stays as the run ended until it is
     * stopped, which then only clears it: the microphone, the recording and the room's floor are done with here.
     */
    private fun endListening(keepScreen: Boolean = false) {
        listenJob?.cancel()
        listenJob = null
        val shown = _state.value.listening
        if (listenSummary.frames > 0) logListenSummary(shown?.index, shown?.hearing ?: Hearing.CLEAR) // the last partial second
        run?.let {
            recorder.end(it.marks)
            roomFloor = it.floor ?: roomFloor
        }
        run = null
        beatRun?.let { running ->
            beatRun = null // first: the end of its own tick is then no run's
            recorder.end(running.run.marks)
            roomFloor = running.run.floor ?: roomFloor
            stopTick(running.session)
        }
        if (!keepScreen) _state.update { it.copy(listening = null) }
    }

    /** Stops the player when it still ticks for [session], the run's; a session that ended by itself is left as it is. */
    private fun stopTick(session: Long) {
        if (player.playback.value?.sessionId == session) player.stop()
    }

    /** One microphone frame of a run on the beat: the run judges it, and this logs, shows and records what it made of it. */
    private fun onBeatFrame(frame: PitchFrame) {
        val running = beatRun ?: return
        val run = running.run
        running.heardMs += frame.hopMs
        running.newest = frame
        val waited = run.listening.index
        val step = run.onFrame(frame)
        val listening = step.listening
        if (step.hearingMean != null) {
            logger.d(LogTags.FLUTE, "flute.hearing", "hearing" to listening.hearing, "levelMean" to step.hearingMean)
        }
        listenSummary.add(frame, step.row.decision)
        if (listenSummary.frames >= ListenRules.SUMMARY_FRAMES) logListenSummary(waited, listening.hearing)
        step.given.forEach(::logGiven)
        _state.update {
            if (step.given.isEmpty()) it.copy(listening = listening)
            else it.copy(listening = listening, marks = run.marks.toMap(), heardInstead = run.heardInstead.toMap())
        }
        recorder.frame(step.row)
        // The timing is told when the count-in is over, and again whenever it changes (the clocks may come later).
        if (!listening.countIn && running.told != run.timing) {
            running.told = run.timing
            recorder.timing(run.timing)
            logger.d(LogTags.FLUTE, "flute.timing", "source" to run.timing.name.lowercase(), "anchorMs" to run.anchor)
        }
        if (step.done) {
            if (step.silent) logger.d(LogTags.FLUTE, "flute.listen_stop", "reason" to "silent", "over" to false)
            else logBeatDone(run.marks, listening.often)
        }
        // A run that ended with a line about what went wrong often keeps its screen, with that line, until it is stopped.
        if (run.isOver) endListening(keepScreen = listening.ended)
    }

    /** `flute.given`: a mark given to a step, or changed, with what the run knew of the note heard for it. */
    private fun logGiven(given: BeatRun.Given) {
        logger.d(
            LogTags.FLUTE, "flute.given",
            "index" to given.index, "mark" to given.mark.name.lowercase(), "heard" to given.heard,
            "offMs" to given.offMs, "soundedMs" to given.soundedMs, "cents" to given.cents,
        )
    }

    /** `flute.listen_done` of a run on the beat: how many steps earned each of the [marks], and its screen's line ([often]). */
    private fun logBeatDone(marks: Map<Int, StepMark>, often: Often?) {
        fun count(mark: StepMark) = marks.count { it.value == mark }
        logger.d(
            LogTags.FLUTE,
            "flute.listen_done",
            "stars" to count(StepMark.FIRST_TRY),
            "retries" to count(StepMark.RETRY),
            "high" to count(StepMark.HIGH),
            "low" to count(StepMark.LOW),
            "short" to count(StepMark.SHORT),
            "long" to count(StepMark.LONG),
            "tongued" to count(StepMark.TONGUED),
            "early" to count(StepMark.EARLY),
            "late" to count(StepMark.LATE),
            "other" to count(StepMark.OTHER),
            "nothing" to count(StepMark.NOTHING),
            "often" to often?.name?.lowercase(),
        )
    }

    /** One microphone frame while listening: the run judges it, and this logs, shows and records what it made of it. */
    private fun onListenFrame(frame: PitchFrame) {
        val run = run ?: return
        val waited = run.listening.index
        val step = run.onFrame(frame)
        val listening = run.listening
        if (step.hearingMean != null) {
            logger.d(LogTags.FLUTE, "flute.hearing", "hearing" to listening.hearing, "levelMean" to step.hearingMean)
        }
        listenSummary.add(frame, step.row.decision)
        if (listenSummary.frames >= ListenRules.SUMMARY_FRAMES) logListenSummary(waited, listening.hearing)
        logJudged(step)
        _state.update {
            // The animal hops when the run says, to another place: a click inside the note it walks, the next note, or
            // back to the head of a note played again.
            val marks = if (step.marksChanged) run.marks.toMap() else it.marks
            it.copy(listening = listening, marks = marks, beatPulse = if (step.hop) it.beatPulse + 1 else it.beatPulse)
        }
        if (step.done) logListenDone(run.marks, step.pace)
        recorder.frame(step.row)
        // A run that ended at another animal's speed keeps its screen, with that line, until it is stopped.
        if (run.isOver) endListening(keepScreen = run.listening.ended)
    }

    /** What the run judged on one frame, a line each: `flute.heard`, `flute.repeat_forgiven`, `flute.short`, `flute.held`, `flute.changed`. */
    private fun logJudged(step: ListenRun.Step) {
        step.heard?.let {
            logger.d(
                LogTags.FLUTE, "flute.heard",
                "index" to it.index, "expected" to it.expected, "heard" to it.onset.midi, "fresh" to it.onset.fresh,
                "verdict" to it.verdict.name.lowercase(), "cents" to step.cents, "stopDrop" to it.stopDrop,
            )
        }
        for (forgiven in step.forgiven) logger.d(LogTags.FLUTE, "flute.repeat_forgiven", "index" to forgiven)
        step.short?.let {
            logger.d(
                LogTags.FLUTE, "flute.short",
                "index" to it.index, "heldMs" to it.heldMs, "needMs" to it.needMs, "faded" to it.faded, "mark" to it.mark?.name?.lowercase(),
            )
        }
        step.held?.let {
            logger.d(LogTags.FLUTE, "flute.held", "index" to it.index, "heldMs" to it.heldMs, "mark" to it.mark?.name?.lowercase(), "cents" to it.cents)
        }
        step.changed?.let {
            logger.d(
                LogTags.FLUTE, "flute.changed",
                "index" to it.index, "mark" to it.mark.name.lowercase(), "soundedMs" to it.soundedMs, "writtenMs" to it.writtenMs, "cents" to it.cents,
            )
        }
    }

    /** `flute.listen_done`: how many steps earned each of the [marks], and the child's speed ([pace]). */
    private fun logListenDone(marks: Map<Int, StepMark>, pace: Pace?) {
        fun count(mark: StepMark) = marks.count { it.value == mark }
        logger.d(
            LogTags.FLUTE,
            "flute.listen_done",
            "stars" to count(StepMark.FIRST_TRY),
            "retries" to count(StepMark.RETRY),
            "high" to count(StepMark.HIGH),
            "low" to count(StepMark.LOW),
            "short" to count(StepMark.SHORT),
            "long" to count(StepMark.LONG),
            "tongued" to count(StepMark.TONGUED),
            "bpm" to pace?.bpm, "pairs" to pace?.pairs, "knob" to pace?.knobBpm, "speed" to (pace?.speaks == true),
        )
    }

    /** `flute.listen_summary`, with the step waited on ([index]) and what the microphone makes of the sound. */
    private fun logListenSummary(index: Int?, hearing: Hearing) {
        logger.d(
            LogTags.FLUTE, "flute.listen_summary",
            *listenSummary.fields(), "gate" to ListenRules.MIN_PROBABILITY,
            "expected" to index?.let { (writer.tune.getOrNull(it) as? Sounding)?.midi }, "hearing" to hearing,
        )
        listenSummary.reset()
    }

    /**
     * The letter key [key] (null: the rest key) went down: the writer adds its step or goes on with the
     * one let go of, and it grows from there while the key stays down. A new step is a write to
     * the tune and is saved; a hold that only goes on is not.
     */
    private fun press(key: Int?) {
        val press = writer.press(key, clock.nowMillis()) ?: return // a key not taken; onKeyPressed asks first
        growJob?.cancel()
        written()
        logDropped(press.dropped, reason = "rest") // only the rest key drops a waiting join
        press.ended?.let(::logEnded)
        if (press.rejoinGapMs == null) {
            save()
        } else {
            // The note gone on with, as flute.note names it: E♭ for E's key when the sign wrote it.
            logger.d(LogTags.FLUTE, "flute.rejoin", "midi" to writer.held?.midi, "gapMs" to press.rejoinGapMs)
            // The hold that changed the chosen step goes on with it chosen again; the release before logged it let go.
            if (writer.held?.replaces == true) logger.d(LogTags.FLUTE, "flute.select", "index" to writer.selected, "reason" to "key")
        }
        val pulse = ScoreWriter.WRITING_PULSE
        growJob = viewModelScope.launch {
            var waited = press.elapsedMs
            for (at in HoldLength.growAtMs(pulse)) {
                if (at <= waited) continue
                delay(at - waited)
                waited = at
                writer.grow(HoldLength.of(at, pulse))
                written()
            }
        }
    }

    /**
     * Ends whatever key is held now, silencing a note, and lets no press go on with a key let go
     * of before: something other than the finger is acting on the tune. Nothing held: only the latter.
     */
    private fun endHeld() {
        activationJob?.cancel()
        letGo()
        writer.forget()
    }

    /**
     * The held key is let go: a sounding note is silenced, and its step takes the length [heldMs] makes, by default
     * the time since its press. Nothing held: nothing happens.
     */
    private fun letGo(heldMs: Long? = null) {
        if (writer.held?.midi != null) tonePlayer.noteOff()
        val now = clock.nowMillis()
        ended(if (heldMs == null) writer.release(now) else writer.release(now, heldMs))
    }

    /** A screen reader's tap: the key just pressed is let go after one beat of the writing pace, if it is [stillHeld] then. */
    private fun letGoAfterTap(stillHeld: () -> Boolean) {
        activationJob = viewModelScope.launch {
            delay(ScoreWriter.TAP_MS)
            if (stillHeld()) letGo(heldMs = ScoreWriter.TAP_MS)
        }
    }

    /** A hold ended ([ended], null when no key was held): its step stops growing, shows the length it made and is saved. */
    private fun ended(ended: ScoreWriter.Ended?) {
        if (ended == null) return
        growJob?.cancel()
        growJob = null
        written()
        save()
        logEnded(ended)
    }

    private fun logEnded(ended: ScoreWriter.Ended) {
        if (ended.midi != null) {
            logger.d(
                LogTags.FLUTE, "flute.note",
                "midi" to ended.midi, "heldMs" to ended.heldMs, "length" to ended.length, "added" to ended.added, "joined" to ended.joined,
                "replaced" to ended.replaced,
            )
        } else {
            logger.d(
                LogTags.FLUTE, "flute.rest",
                "heldMs" to ended.heldMs, "length" to ended.length, "added" to ended.added, "replaced" to ended.replaced,
            )
        }
        // The key that changed the chosen step let the choice go (since 2026-11-24).
        if (ended.replaced && writer.selected == null) logger.d(LogTags.FLUTE, "flute.select", "index" to null, "reason" to "key")
    }

    /** Shows what the writer holds: the tune, the key under a finger, whether a join or a sign waits, the octave and the chosen step. */
    private fun written() {
        _state.update {
            it.copy(
                score = writer.score, held = writer.held, joinWaiting = writer.joinWaiting, signWaiting = writer.signWaiting,
                octave = writer.octave, selected = writer.selected,
            )
        }
    }

    /**
     * A tap on the step at [index] of the staff (since 2026-11-24): it is chosen for the keys to change, or let go when it
     * was the chosen one ([ScoreWriter.select]). Nothing while the tune runs, whose staff takes no tap.
     */
    fun onStepTapped(index: Int) {
        if (!loaded) return
        if (_state.value.isRunning) return
        soundStep(index)
        val before = writer.selected
        val joinWaited = writer.joinWaiting
        val selected = writer.select(index)
        if (selected == before) return // a tap while a key is held, or off the tune
        written()
        logger.d(LogTags.FLUTE, "flute.select", "index" to selected, "reason" to "tap")
        if (joinWaited && !writer.joinWaiting) logDropped(ScoreWriter.Dropped(join = true), reason = "select")
    }

    /**
     * The ⌒ key (since 2026-11-16): the next note pressed is joined to the last one, or a second tap cancels the join.
     * It never ends a held key, unlike the breath key: a tap while a key is held joins the held note to the next, so that
     * note goes on sounding and growing until the next press ends it. A key held on the chosen step is not joined to
     * anything: the next note is written at the end ([ScoreWriter.canJoin]).
     */
    fun onJoin() {
        if (!loaded) return
        stopRunning(reason = "key")
        val waiting = writer.join()
        written()
        logger.d(LogTags.FLUTE, "flute.join", "waiting" to waiting)
    }

    /**
     * The ♯♭ key (since 2026-11-17): the next note key pressed writes its letter's sharp or flat, or a second tap drops it.
     * It never ends a held key: a tap while a key is held waits for the next press.
     */
    fun onSign() {
        if (!loaded) return
        stopRunning(reason = "key")
        val waiting = writer.sign()
        written()
        logger.d(LogTags.FLUTE, "flute.sign", "waiting" to waiting)
    }

    /**
     * An octave pill (since 2026-11-18, spec `2026-11-18-flute-every-octave-design.md`, Revision 3): the letter keys write
     * in [octave], 1 to 4, until another pill is tapped. The chosen one again does nothing. It never ends a held key,
     * whose note goes on under its finger, and drops no waiting join or sign.
     */
    fun onOctave(octave: Int) {
        if (!writer.chooseOctave(octave)) return
        stopRunning(reason = "key")
        written()
        logger.d(LogTags.FLUTE, "flute.octave", "octave" to octave)
    }

    /** Whether the rest key is the one held now. */
    private fun holdsRest(): Boolean = writer.held?.isRest == true

    /** Whether the note key [key] is the one held now. */
    private fun holdsNote(key: Int): Boolean = writer.held?.let { it.midi != null && it.key == key } == true

    /** Ends a playback or a listening in progress, whichever is on, saying what ended it. */
    private fun stopRunning(reason: String) {
        stopPlayback(reason)
        stopListening(reason)
    }

    /**
     * Something other than a key takes the tab ([reason]: `leave`, `speed` or `book`): the playback or the listening
     * ends, then a held key, and a waiting join or sign is dropped.
     */
    private fun clearStage(reason: String) {
        hushTap(silence = true)
        stopRunning(reason)
        endHeld()
        dropWaiting(reason)
    }

    /**
     * A tap on the stage beside the notes (since 2026-11-24, the user: "when user tap on white section with metronom and
     * notes, but does not select any note it should deselect currently selected note"): the chosen step is let go.
     * Nothing while the tune runs, while a key is held ([ScoreWriter.unselect]: a second finger must not end the choice
     * under the held key), or with nothing chosen.
     */
    fun onStageTapped() {
        if (_state.value.isRunning) return
        val joinWaited = writer.joinWaiting
        if (!writer.unselect()) return
        written()
        logger.d(LogTags.FLUTE, "flute.select", "index" to null, "reason" to "tap")
        if (joinWaited && !writer.joinWaiting) logDropped(ScoreWriter.Dropped(join = true), reason = "select")
    }

    /**
     * A tapped step sounds (since 2026-11-24, the user: "when user tap on note it should play that note also"): a note
     * for its written length at the knob's speed, as Play plays it; a rest is silence.
     */
    private fun soundStep(index: Int) {
        if (writer.held != null) return // the key under a finger keeps the voice
        hushTap(silence = false)
        val note = writer.tune.getOrNull(index) as? Sounding
        if (note == null) {
            tonePlayer.noteOff()
            return
        }
        tonePlayer.noteOn(NoteMath.midiToFrequency(note.midi), TONE_VOLUME)
        // A tied note is one note, all of its length (since 2026-11-25; one line item since 2026-11-26).
        tapSoundJob = viewModelScope.launch {
            delay(Playback.durationMs(note.duration, pulse()))
            tonePlayer.noteOff()
        }
    }

    /**
     * Ends a tapped note's sound before something else takes the voice: [silence] fades it out (the rest key, the breath
     * key and the sponge, which may take the note out of the tune, Play, Listen to me, whose microphone must not hear it,
     * and leaving the stage); without it a note key's own sound takes over with no note off. Either way its end can no
     * longer cut what sounds next.
     */
    private fun hushTap(silence: Boolean) {
        val job = tapSoundJob ?: return
        tapSoundJob = null
        if (!job.isActive) return
        job.cancel()
        if (silence) tonePlayer.noteOff()
    }

    /** Drops a waiting join and a waiting sign, and lets a chosen step go, shown and logged with what dropped them. */
    private fun dropWaiting(reason: String) {
        val dropped = writer.dropWaiting()
        val unselected = writer.unselect()
        if (dropped.any || unselected) written()
        logDropped(dropped, reason)
        if (unselected) logger.d(LogTags.FLUTE, "flute.select", "index" to null, "reason" to reason)
    }

    /**
     * What the writer dropped ([dropped]: which key or event drops what is the writer's rule), logged with what dropped
     * it: `flute.join_cancel`, then `flute.sign_cancel`.
     */
    private fun logDropped(dropped: ScoreWriter.Dropped, reason: String) {
        if (dropped.join) logger.d(LogTags.FLUTE, "flute.join_cancel", "reason" to reason)
        if (dropped.sign) logger.d(LogTags.FLUTE, "flute.sign_cancel", "reason" to reason)
    }

    /**
     * The metronome tab's pulse: its tempo, in its ring's range (a stored one from an older build
     * may lie outside), counted in its time signature's beats as the metronome clicks them.
     */
    private fun pulse(): Pulse {
        val config = metronome.config.value
        return Pulse(TempoBand.clamp(config.bpm), config.timeSignature)
    }

    /**
     * Every write to the tune comes through here: it is saved to the open book, with the
     * metronome's speed and beat it is written at, and the marks of the last "Your turn", keyed
     * by step, no longer fit it.
     */
    private fun save() {
        if (_state.value.marks.isNotEmpty()) _state.update { it.copy(marks = emptyMap(), heardInstead = emptyMap()) }
        store()
    }

    /** Stores the open book as it stands ([scoreNow]); the marks are left as they are ([onBeat] keeps them). */
    private fun store() = books.save(_state.value.openBook, scoreNow())

    /** The tune as it stands, with the speed the metronome has now (its beat is the score's, [onBeat]). */
    private fun scoreNow(): Score = writer.score.copy(tempo = metronome.config.value.bpm)

    /** A pulse's two fields of a log line, `none` for both when there is none (an empty book). */
    private fun Pulse?.fields(): Array<Pair<String, Any?>> = arrayOf("bpm" to this?.bpm, "time" to this?.timeSignature?.label)

    override fun onCleared() {
        tapSoundJob?.cancel()
        playbackJob?.cancel()
        activationJob?.cancel()
        growJob?.cancel()
        listenJob?.cancel()
        beatRun?.let { stopTick(it.session) } // a run's tick never outlives its screen
        tonePlayer.close()
    }

    private companion object {
        /** The longest the animal waits for a click to be heard, as the metronome's light does (`MetronomeViewModel`). */
        const val MAX_HOP_WAIT_MS = 1_000L
        const val NANOS_PER_MS = 1_000_000.0
    }
}
