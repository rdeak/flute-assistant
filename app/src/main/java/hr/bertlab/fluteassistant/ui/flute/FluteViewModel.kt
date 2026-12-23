// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hr.bertlab.fluteassistant.audio.DUET_VOLUME
import hr.bertlab.fluteassistant.audio.OutputRoute
import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.audio.flute.FluteTonePlayer
import hr.bertlab.fluteassistant.audio.metronome.BeatEvent
import hr.bertlab.fluteassistant.audio.metronome.ClickHold
import hr.bertlab.fluteassistant.audio.metronome.MetronomePlayer
import hr.bertlab.fluteassistant.audio.tuner.TunerEngine
import hr.bertlab.fluteassistant.core.MonotonicClock
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.core.log.Logger
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.KeysWriter
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.part
import hr.bertlab.fluteassistant.domain.edit.PianoWriter
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.edit.Sticker
import hr.bertlab.fluteassistant.domain.edit.StickerGroup
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.flute.BookStore
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.flute.FirstTune
import hr.bertlab.fluteassistant.domain.flute.FirstTuneState
import hr.bertlab.fluteassistant.domain.flute.InstallAge
import hr.bertlab.fluteassistant.domain.flute.ListenRecorder
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.PartEdit
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.TuneInbox
import hr.bertlab.fluteassistant.domain.listen.FrameSummary
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.ListenRules
import hr.bertlab.fluteassistant.domain.listen.MicAccess
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Holds
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.perform.PlayAsk
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.tour.TourKind
import hr.bertlab.fluteassistant.domain.settings.MetronomeSettings
import hr.bertlab.fluteassistant.domain.settings.SettingsStore
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.math.roundToLong
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * The flute tab. The rules are plain classes in `domain` (the score and its keys in `domain/score`, `engrave`,
 * `perform` and `edit` since 2026-11-26; Your turn and the shelf in `domain/flute`), and this class gives them the
 * clock, the sound, the microphone, the storage and the log:
 *
 * - **Writing.** [ScoreWriter] turns key presses and releases into the tune, a score (since 2026-11-26, the MusicXML
 *   stage): a key sounds through [FluteTonePlayer] while it is held, its note (or the rest key's silence) changes at each
 *   of [HoldLength.nextChangeMs], going round past a full bar (since 2026-12-12), and takes the length the hold made; a
 *   key let go of and pressed again at once goes on with the same note. Every key writes at the caret (the end, unless a
 *   tap moved it; since 2026-12-12): the breath key adds a breath, erase drops the step before the caret. A hold is
 *   counted at the writing pace
 *   ([ScoreWriter.WRITING_PULSE], since 2026-11-17), never the metronome's;
 *   Play and Your turn count in the metronome's [Pulse], read from [MetronomeSettings] (the one owner
 *   of the tempo and the beat, which the speed panel sets through [setBpm] and [setTimeSignature]).
 * - **Play.** Since 2026-11-28 it counts in first, as a run does ([countIn]: the stones of `Timetable.leadIn`, a tick
 *   for each with the bell on, [Playing.stone]). Then [Playback.steps] says when each step sounds and where the
 *   metronome's clicks fall; [FluteUiState.beatPulse] counts them for the animal's hop and
 *   [Playing.at] says how far into the playing step the last one fell. Since 2026-12-08 one loop plays a [Performance]:
 *   the flute's steps and a piano's notes as moments, each waited for by [playClock] from the tune's first step, a
 *   moment's sounds sent together ([FluteTonePlayer.play]); a part whose picture was tapped asleep is left out, until
 *   that Play ends (since 2026-12-12). Since 2026-12-15, with a part of the tune chosen ([FluteUiState.chosenPart]) Play
 *   plays only it: the whole tune's [Performance] cut to the part ([Performance.window]), counted in by [Timetable.ofPart].
 * - **Your turn**, on the beat since 2026-11-27 ([BeatRun]). [startListening] lays the tune on the beat ([Timetable]),
 *   opens the session, starts the run's own tick ([MetronomePlayer], owner RUN, at the metronome's pulse as it is then,
 *   silent with the bell off, [setTick]; no tick, no run) and opens the tuner's microphone ([TunerEngine]). After a bar's
 *   count-in the tune runs and never waits; the run is fed the frames and the tick's clicks, each with where the clocks
 *   put it on the frames' timeline (none on Bluetooth while the tick sounds, [OutputRoute]), and gives each note its
 *   mark. The animal hops when a click is heard, to that click's place ([FluteUiState.beatPlace]), counted on
 *   [FluteUiState.beatPulse] with no timer of its own. The run ends by itself after its last note's sound or two silent
 *   bars; Stop ([stopRun]), erase, the speed knob, the book button, a key, a file, the tick ending and leaving the tab
 *   end it early, each stopping its tick, and take the marks with it; a run ended by itself keeps its screen and its
 *   marks until Stop or any of those (since 2026-12-11: the marks are shown on Listen to me's screen alone). Any change
 *   to the tune clears them too (the speed panel ends a run, so the pulse cannot change during one). The run that waited for each note went in Task 12 of
 *   2026-11-27. [onMicResult]
 *   receives the phone's answer about the microphone; a no shows the microphone card
 *   ([FluteUiState.micDenied]) until [dismissMic], with Settings on it once the phone will not ask
 *   again ([FluteUiState.micBlocked]).
 * - **Books.** The shelf is read off the main thread when the view model is made ([BookStore]); until it has
 *   loaded the staff is empty, in the metronome's beat, and nothing writes the tune, saves or opens a book. The tune is
 *   saved to the open book (with the metronome's speed and beat) on every change ([save]); which book is open is a
 *   setting. [openBook] switches to another of the [Songbook.SIZE] books: the book left keeps the metronome's speed
 *   and beat as they are at that moment, and the metronome takes the opened book's. The open book follows the
 *   metronome's beat ([onBeat]): a new beat writes its bars again and saves it, the line and the chosen step as they
 *   were (it ends a run, and a run's marks go with it).
 *
 * Activity-scoped, so the tune survives tab switches and rotation; [enterTab] and [leaveTab]
 * follow the tab's visibility so the player is open only while the flute is on screen.
 * [openSpeed] and [openSlots] end the playback, the listening and a held key before the
 * metronome's ring or the slot drawer takes the stage.
 *
 * Logs under [LogTags.FLUTE]: `flute.note` per note ended (midi, heldMs, length, added: false
 * at the cap, joined: joined to the note before; replaced: it took the chosen step's place, since 2026-11-24; inserted:
 * added before the end, at the caret, since 2026-12-12), `flute.rest` per rest ended (heldMs, length, added, replaced,
 * inserted), `flute.caret` (at: the caret's place, end at the end; reason: tap, clef, bar, stage, open or erase; when a tap,
 * writing opened or 🧽 moved it, since 2026-12-12), `flute.rejoin` (midi, none for the rest, gapMs) when a key let go of
 * goes on, `flute.breath` (added: false at the cap or right after a breath; replaced; inserted), `flute.select` (index: the step
 * chosen on the staff, none when let go; reason: tap, the second tap on a step or the one letting it go since 2026-12-12, a
 * bar line's too since 2026-12-15; key or breath, the key that changed it (key with an index: a split hold went on with its
 * step, chosen again); or play, listen, book, speed, leave, part, ok or back (writing left, since 2026-12-10) when that let
 * it go; or sticker, a sticker put on the chosen step; since 2026-11-24), `flute.join` (waiting: true when the ⌒ key set a
 * join, false when its second tap canceled one or there was nothing to join from), `flute.join_cancel` (reason: rest,
 * breath, erase, select, play, listen, book, speed, leave, part, ok, back (writing left, since 2026-12-10), or stickers,
 * the sticker key opened: a waiting join dropped), `flute.sign` (waiting: true when the ♯♭ key set a sign, false when its
 * second tap dropped it, since 2026-11-17), `flute.sign_cancel` (reason: erase, play, listen, book, speed, leave, part, ok,
 * back or stickers: a waiting sign dropped), `flute.stickers` (open, group: note or loud, reason: key, group, sticker, or what closed it: join, sign,
 * rest, breath, erase, select, play, listen, book, speed, leave, part, file, ok or back; when the sticker key's face opened, changed group
 * or closed, since 2026-12-09), `flute.mark` (step, kind: staccato, accent, tenuto, fermata, pp to ff, crescendo or
 * diminuendo, on: put on or taken off; a sticker placed, since 2026-12-09), `flute.octave` (octave: 1 to 4, when an octave pill changed the octave the keys write in, since
 * 2026-11-18), `flute.play` (notes, rests, bpm, time; since 2026-11-28 leadIn: the clicks of its count-in, a stone each,
 * and tick: whether a tick sounds for them; since 2026-12-08 piano: its notes, only when it has any; since 2026-12-09
 * holds: its fermatas, each a hold, only when it has any; since 2026-12-15 from and to: the chosen part's first and last
 * step, only when one is chosen), `flute.play_done`,
 * `flute.nap` (part: flute or piano, asleep: whether its picture in Play was tapped asleep, since 2026-12-08),
 * `flute.part` (part: flute or piano, when an instrument tab on the writing card, the toggle over the writing staff until
 * 2026-12-11, chose whose notes the keys write, since stage 2 of the piano); with the piano chosen, its own: `flute.piano_note` (midi, heldMs, length, added, replaced,
 * inserted: added before the end, at the caret, since 2026-12-15) and
 * `flute.piano_rest` (heldMs, length, added, replaced, inserted) per key ended, `flute.piano_rejoin` (midi, gapMs), `flute.piano_caret`
 * (at: the piano's caret place, end at the end; reason: tap, clef, bar, stage, open or erase; when a tap, writing opened or 🧽
 * moved it, since 2026-12-15, as `flute.caret`), `flute.piano_select`
 * (index, none when let go; reason: tap, the second tap on a step or on a bar line or the one letting it go since
 * 2026-12-15; key, the key that changed it, a letter's or the rest key's, when it was let go; erase, or part, play,
 * listen, book, speed, leave, file, ok or back when that let it go), `flute.piano_erase` (left: the piano's steps; selected),
 * `flute.piano_octave` (octave: 2 to 5), `flute.piano_sign`
 * (waiting) and `flute.piano_sign_cancel` (reason),
 * `flute.stop` (reason: pill, key, erase, leave, speed or book), `flute.erase` (left; selected: the chosen step erased),
 * `flute.speed_open` and `flute.speed_done` (bpm, time), `flute.write_open` (part: flute or piano, a tap on the first screen's
 * lines opened writing with it chosen, since 2026-12-10) and `flute.write_ok` (how: ok or back, writing left), `flute.shelf_open` (book: the open
 * one's index; since 2026-12-10 the slot drawer opened, the name kept), `flute.book_open` (from, to, notes: the steps in the book opened, bpm and time:
 * what the metronome must be set to, none for an empty book, which leaves it alone) and
 * `flute.shelf_close` (book, when the drawer closed with nothing changed: Back, a swipe down, the scrim, or the open slot
 * tapped); since 2026-12-11 (stage 6) `flute.load_open` (book: the open slot, the Load drawer opened by the tab's 📂),
 * `flute.load_pick` (which: web or file, a tile picked, the drawer closed) and `flute.load_close` (book, the Load drawer
 * closed with nothing picked: Back, a swipe down, the scrim); while
 * listening on the beat (since 2026-11-27), `flute.listen` (notes; countIn: the count-in's clicks; run: beat; tick: whether
 * the run's tick sounds; from and to, since 2026-12-16: the chosen part's first and last step, only with a part, the run
 * then over the part alone), `flute.listen_refused` (reason: tick, the player would not start the run's tick; at `w`),
 * `flute.timing` (source: sound, clock or none, where the clicks' time came from; anchorMs: where the count-in's first
 * click is heard on the run's timeline, none when nothing measured it; lagMs, since 2026-12-02: how long after the
 * clocks' time the count-in heard the tick, which anchorMs then holds, none when it measured nothing; after the
 * count-in, and again whenever the source changes, since the final review of 2026-11-27), `flute.given` (index,
 * mark: what the step earned, or long when its mark changed; heard: the note heard for it; offMs: how far its start was
 * from its time's; soundedMs; cents; each none when not known), `flute.tick` (on: the speed panel's switch for the
 * tick turned); the old run's `flute.heard`, `flute.held`, `flute.short`, `flute.changed` and `flute.repeat_forgiven`,
 * not written since 2026-11-27, went with it in Task 12 (`DESIGN.md`, "Log events"); `flute.listen_summary` every
 * [ListenRules.SUMMARY_FRAMES] frames (the tuner's summary fields, gate, expected, hearing),
 * `flute.hearing` (hearing, levelMean) when it changes, `flute.listen_done` (stars, retries, high,
 * low, short, long, tongued, early, late, other, nothing: the marks of each kind; often: missed, late or early, the
 * ended screen's line, none for none; the old run's bpm, pairs, knob and speed went with it), `flute.listen_stop`
 * (reason: pill, key, erase, leave, speed, book, tick: the run's tick ended by itself, or silent: the run ended by itself
 * after two bars of nothing; over: the run had ended by itself and its screen stood, so a run's `flute.listen_done` or
 * `silent` line is followed by one with over when its screen closes, since 2026-12-11), `flute.listen_error`
 * (message) and `flute.mic` (granted). Since stage 2 (a file opened with the app): `flute.file_placed` (book: the open slot it went into, since 2026-12-10, replaced:
 * the book held a tune, notes: its steps, key: its fifths, pickup: in sixteenths) and `flute.library_open` (the Load drawer's 🌍, the credits' button until 2026-12-11; opened: whether a browser took the page), and from the file opener `flute.file_open` (type, bytes)
 * and `flute.file_refused` (reason); never a word of the file. `flute.stop` and `flute.listen_stop` take the reason `file` too.
 * Since 2026-12-22 `flute.first_tune` (saved: whether the disk holds it), Twinkle placed on a new install.
 * Since 2026-12-15 (the part of the tune Play plays): `flute.part_choose` (from, to: the chosen part's first and last step;
 * how: hold, a long press and its drag, handle, one of the band's two handles, or reader, a screen reader's choice; once the
 * choice settles, the finger lifted, a reader's at once) and `flute.part_clear` (reason: x, the band's ✕; slot, another slot
 * opened; file, a file came into the open slot; tab, another tab chosen; erased, writing took all its notes; empty, writing
 * left the line with no step at all; one line for each part that ends, none when no part stood).
 * Since 2026-12-17 (the piano folded on the first screen): `flute.piano_open` and `flute.piano_fold` (by: tap, a finger on the
 * strip or on ▴; reader, a screen reader's click), once each time the child opens or folds it; the fold that comes back with
 * another slot, a file or another tab is not logged. Since 2026-12-17 (the first screen's 🗑️): `flute.clear_ask` (what: all
 * or piano, a 🗑️ tapped and its drawer asking), `flute.clear` (what; flute: the flute's steps and piano: the piano's notes
 * there were, Erase tapped and the tune or the piano erased) and `flute.clear_keep` (what; how: keep, ↩️ Keep tapped, or
 * dismiss, Back, a swipe down or the scrim).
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
    /** Play's clock (since 2026-12-08): each moment waits for its own time from the tune's start, so a late one catches up. */
    private val playClock: TimeSource.WithComparableMarks,
    /** Whether the app is new on this phone, which the first tune asks (since 2026-12-22). */
    private val installAge: InstallAge,
) : ViewModel() {

    /** Empty in the metronome's beat until the shelf has loaded ([load]). */
    private val writer = ScoreWriter(Score(time = metronome.config.value.timeSignature))

    /** The piano's keys (since stage 2 of the piano): they write the piano of [writer]'s score, the one owner of the tune. */
    private val piano = PianoWriter(writer)
    private val _state = MutableStateFlow(FluteUiState(score = writer.score, tick = settings.loadListenTick()))

    /** False until the shelf has loaded ([load]): until then nothing writes the tune, saves or opens a book. */
    private var loaded = false

    /**
     * What a tour of the tab puts aside (since 2026-12-23), null while none stands: the child's tune with the part they chose,
     * the piano as it stood, the part the keys write and their octave. [inSlot]: the slot's own tune is the tour's, on a new
     * install, so what the tour writes is the child's and is saved; otherwise nothing is saved while this stands ([store]).
     */
    private class Aside(
        val inSlot: Boolean,
        val score: Score,
        val part: ChosenPart?,
        val pianoOpen: Boolean,
        val writing: Part,
        val octave: Int,
    )

    private var aside: Aside? = null

    /** The first tune is due and a file that started the app is still being read: whichever way it ends decides (since 2026-12-22). */
    private var firstTuneWaits = false

    /** Listen to me asked the phone for the microphone and no answer or file has come since ([askingMic], plan call 13). */
    private var micAsked = false

    val state: StateFlow<FluteUiState> = _state.asStateFlow()

    /** Changes the held key's note or rest at each of [HoldLength.nextChangeMs] while the key stays down. */
    private var growJob: Job? = null
    private var playbackJob: Job? = null

    /** Whether the tab is on the screen ([enterTab] to [leaveTab]): only then are the piano's files read ahead. */
    private var shown = false
    private var activationJob: Job? = null

    /** The microphone, while "Your turn" listens. */
    private var listenJob: Job? = null
    /** The open view the robot helps with now ([beginHelp]); null for none. */
    private var helping: TourKind? = null

    /** A run of Listen to me stopped for the robot's help: its screen stands, and it starts again when the help is over. */
    private var runWaits = false

    /** A tapped note sounding until its length is over ([soundStep]); null when none. */
    private var tapSoundJob: Job? = null
    /** A tapped piano step's notes sounding until each one's length is over ([soundPianoStep]); null when none. */
    private var pianoTapJob: Job? = null

    /**
     * A piano key the finger let go of rings the rejoin window out ([ScoreWriter.HOLD_REJOIN_MS]) before it stops, so a
     * bounce the touch screen splits a press with goes on sounding, struck once (the review of stage 2); its note, and the
     * stop that waits. Whatever takes the sound stops it at once ([hushPianoTap], [endHeld]).
     */
    private var pianoRinging: Int? = null
    private var pianoRingJob: Job? = null

    /**
     * A "Your turn" on the beat in progress (since 2026-11-27): the [run] (with what it runs under, [BeatRun.setup], and
     * its own clock, [BeatRun.nowMs]), its tick's [session] with the player, the newest frame ([newest]) and the timing
     * last told ([told]).
     */
    private class BeatRunning(val run: BeatRun, val session: Long) {
        var newest: PitchFrame? = null
        /** The timing last told to the session and the log; null before the count-in ended. */
        var told: BeatRun.Timing? = null
    }

    /** The run on the beat in progress; null when none, and while an ended run's screen stands. */
    private var beatRun: BeatRunning? = null

    /**
     * The tick of Play's count-in (since 2026-11-28): its [session] with the player, and its [clicks] as they are queued,
     * which the count-in waits for stone by stone. [over]: the session has ended, stopped by Play (its last tick has rung
     * out, a click of it did not come, Play was stopped) or by itself (a call took the sound): what is left of the
     * count-in goes by the clock, and Play never stops for it.
     */
    private class PlayTick(val session: Long) {
        val clicks = Channel<BeatEvent>(Channel.UNLIMITED)
        var over = false
    }

    /** The tick of the Play last begun with one; a new Play's takes its place. */
    private var playTick: PlayTick? = null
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
     * again in it. A new install finds [FirstTune] in slot 1 (since 2026-12-22): the settings are looked at before anything
     * can store one, and the tune shows with the first loaded state, so no empty page flashes before it. Where a file
     * started the app the slot waits for it ([firstTuneWaits]).
     */
    private suspend fun load() {
        val untouched = settings.isEmpty()
        val asked = settings.loadFirstTune()
        val scores = books.loadScores()
        val due = FirstTune.due(asked, installAge.neverUpdated(), untouched, slotsEmpty = scores.all { it.isEmpty })
        when {
            asked == FirstTuneState.SETTLED -> Unit
            due -> settings.saveFirstTune(FirstTuneState.DUE)
            else -> {
                settings.saveFirstTune(FirstTuneState.SETTLED)
                if (asked == FirstTuneState.UNKNOWN) settings.saveTourSeen() // no new install: no tour by itself
            }
        }
        val fileFirst = inbox.reading.value || inbox.opened.value != null
        val stored = settings.loadOpenBook()
        val open = if (due) 0 else (stored ?: 0).coerceIn(0, Songbook.SIZE - 1)
        if (due && stored != null && stored != 0) settings.saveOpenBook(0)
        writer.open(scores[open])
        loaded = true
        _state.update { it.copy(score = writer.score, openBook = open, books = scores.map(::Book)) }
        if (due && !fileFirst) placeFirstTune()
        firstTuneWaits = due && fileFirst
        _state.update { it.copy(tourReady = !fileFirst && !settings.loadTourSeen()) }
        preparePiano()
        // What came in from a file waits for the books (a file can be what starts the app), then goes into the open slot.
        viewModelScope.launch { inbox.opened.collect(::onIncoming) }
        if (firstTuneWaits) {
            viewModelScope.launch {
                inbox.reading.first { !it }
                // Refused, or let go before it came: Twinkle after all, unless the child wrote something meanwhile.
                val s = _state.value
                if (firstTuneWaits && inbox.opened.value !is Opened.Tune && s.held == null && s.shelf.all { it.isEmpty }) placeFirstTune()
                firstTuneWaits = false
            }
        }
        metronome.config.map { it.timeSignature }.distinctUntilChanged().collect(::onBeat)
    }

    /**
     * [FirstTune] goes into slot 1, the open one, and the metronome takes its speed and beat. The question is settled only
     * once the disk holds it, so after a save that failed the next start asks again.
     */
    private fun placeFirstTune() {
        val tune = FirstTune.score
        writer.open(tune)
        takePulseOf(tune)
        _state.update { s ->
            s.copy(
                score = writer.score,
                caret = null,
                pianoCaret = null,
                books = s.books.toMutableList().also { it[s.openBook] = Book(tune) },
            )
        }
        preparePiano()
        val index = _state.value.openBook
        viewModelScope.launch {
            val saved = books.saveNow(index, tune)
            if (saved) settings.saveFirstTune(FirstTuneState.SETTLED)
            logger.i(LogTags.FLUTE, "flute.first_tune", "saved" to saved)
        }
    }

    /**
     * A file opened with the app was read and checked ([opened]: its tune or its refusal, since stage 2). Since 2026-12-10
     * (spec `2026-12-10-flute-tab-redesign-design.md`, the user: "when file is loaded it should automatically populate
     * current slot") nothing waits: what runs stops, a held key ends with the length it made, a waiting ♯♭ or ⌒ and the
     * sticker face close (reason `file`), and a tune goes into the open slot at once ([placeInOpenSlot]); a refusal leaves
     * the slot as it was and its line shows ([FluteUiState.refused]). Either way writing, the speed panel, a drawer and the
     * microphone card close and the first screen shows. A Listen to me asked for before it is not started by the phone's
     * yes ([askingMic]), and [FluteUiState.fileCame] tells the frame to show the flute tab. Null is the inbox emptied: nothing.
     */
    private fun onIncoming(opened: Opened?) {
        if (opened == null) return
        // What a tour put aside comes back before the file goes over it (since 2026-12-23): the child's tune, the metronome's speed.
        endTour()
        metronome.putBack()
        clearStage(reason = "file")
        inbox.clear()
        micAsked = false
        when (opened) {
            is Opened.Tune -> {
                placeInOpenSlot(opened.score)
                if (firstTuneWaits) fileInsteadOfFirstTune(opened.score)
            }
            is Opened.Refused -> _state.update { it.copy(refused = opened.reason) }
        }
        _state.update { it.copy(view = FluteView.FIRST, drawer = null, micDenied = false, fileCame = true) }
    }

    /**
     * A file's [tune] goes into the open slot, over what it held (the user at stage 2: "in case full is chosen override
     * whatever it is inside"): the staff shows it, the metronome takes its speed and beat, and a refusal's line goes. `flute.file_placed`: `replaced` is the open book as the child sees it now, not as it was last stored (M7).
     */
    private fun placeInOpenSlot(tune: Score) {
        clearPart(reason = "file")
        foldQuietly()
        val index = _state.value.openBook
        val replaced = !_state.value.shelf[index].isEmpty
        writer.open(tune)
        takePulseOf(tune)
        books.save(index, tune)
        _state.update { s ->
            s.withoutMarks().copy(
                score = writer.score,
                caret = null, // the writers', at the end of the tune that came
                pianoCaret = null,
                books = s.books.toMutableList().also { it[index] = Book(tune) },
                refused = null,
            )
        }
        preparePiano()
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

    /** The app was first started by a file: once the disk holds its [tune] there is no Twinkle and no tour by itself. */
    private fun fileInsteadOfFirstTune(tune: Score) {
        firstTuneWaits = false
        val index = _state.value.openBook
        viewModelScope.launch {
            if (!books.saveNow(index, tune)) return@launch
            settings.saveFirstTune(FirstTuneState.SETTLED)
            settings.saveTourSeen()
        }
    }

    /** The frame has shown the flute tab for the file that came ([FluteUiState.fileCame]). */
    fun fileSeen() = _state.update { it.copy(fileCame = false) }

    /**
     * The refusal's line has gone ([FluteUiState.refused]): at the next finger lifted anywhere on the tab, seen by `FluteContent`'s
     * watcher, and at an act that changes the screen or starts something (the final review of stage 2): a screen reader's double
     * tap and switch access act through the semantics, which the tap watcher never sees, and the line came back with each return
     * to the first screen and was said again. A key does not take it: the watcher does at the finger's lift, so no key moves
     * under it on a phone on its side.
     */
    fun dismissRefused() = _state.update { it.copy(refused = null) }

    /**
     * Listen to me asked the phone for the microphone (plan call 13): only a yes to this ask starts it ([onMicResult]), and
     * a file that comes in before the answer forgets it, so the yes does not listen to a tune the child did not choose.
     */
    fun askingMic() {
        dismissRefused()
        micAsked = true
    }

    /**
     * The Load drawer's 🌍 opened the website's tunes page (`flute.library_open`, after `flute.load_pick`; since 2026-12-11,
     * the credits' Tune library button from stage 2 until then, the name kept); [opened] says whether a browser took it,
     * false on a phone with none, where the tile does nothing more.
     */
    fun logLibraryOpen(opened: Boolean) {
        logger.i(LogTags.FLUTE, "flute.library_open", "opened" to opened)
    }

    /**
     * The metronome's beat is [time] (when the shelf has loaded, and on every change, from the speed panel or the
     * metronome tab): the open book is written again in it and saved, its line and the chosen step as they were. A running
     * tune stops and a held key ends first: a tune runs, and a key holds, at one beat. A "Your turn" ended by itself stops
     * too, so its screen and its marks go (since 2026-12-11 the marks stand on that screen alone).
     */
    private fun onBeat(time: TimeSignature) {
        if (writer.score.time == time) return
        stopRunning(reason = "speed")
        endHeld()
        if (!writer.retime(time)) return
        written()
        store()
    }

    /**
     * The tab came on screen: open the output now so the first press is not late. [micGranted] is what the screen found
     * of the microphone as it came: allowed, the microphone card goes (since 2026-12-22: allowed in the phone's Settings,
     * where the card's own button leads, it still stood over the tune on the way back). Nothing is listened to for it.
     */
    fun enterTab(micGranted: Boolean = false) {
        if (micGranted) _state.update { it.copy(micDenied = false, micBlocked = false) }
        tonePlayer.open()
        shown = true
        preparePiano()
    }

    /** The tab left the screen: silence everything, close the microphone (a run's marks go with it), keep the tune, give the output back. */
    fun leaveTab() {
        shown = false
        clearStage(reason = "leave")
        tonePlayer.close()
    }

    /**
     * Another tab was chosen on the bar or the rail (since 2026-12-10, plan call 2; `MainScreen`'s `onLeaveTab`): the first
     * screen shows on the way back, with no drawer, no refusal's line and no microphone card (the card since 2026-12-22;
     * what the phone said stays, [FluteUiState.micBlocked]), and the chosen part is cleared (since 2026-12-15;
     * `flute.part_clear`, reason `tab`, when there was one) after what runs has been stopped: the tab's own stop
     * ([leaveTab], from `FluteScreen`) comes a frame later, and the part must not be gone while its Play still runs. The
     * app going to the background or a language switch keep the screen and the part ([leaveTab] alone).
     */
    fun leftTab() {
        stopRunning(reason = "leave")
        clearPart(reason = "tab")
        foldQuietly()
        _state.update { it.copy(view = FluteView.FIRST, drawer = null, refused = null, micDenied = false) }
    }

    /**
     * The tour of the tab begins (since 2026-12-23, spec `2026-12-22-onboarding-tour-design.md`): what runs stops, a held key
     * ends in the child's tune, the first screen shows, and [FirstTune] stands on it with the child's own tune put aside, unsaved
     * and untouched, until [endTour]. The [first] tour of a new install is played in the slot itself where that still holds
     * [FirstTune]: the note added there is the child's. False, with nothing changed, until the books are read: the tour would be
     * played on the child's own tune.
     */
    fun beginTour(first: Boolean): Boolean {
        if (!loaded || aside != null) return false
        clearStage(reason = "tour")
        micAsked = false
        val s = _state.value
        val tune = scoreNow()
        val inSlot = first && tune == FirstTune.score
        aside = Aside(inSlot, tune, s.chosenPart, s.pianoOpen, s.writing, s.octave)
        showTune(FirstTune.score, part = null, pianoOpen = false, writing = Part.FLUTE)
        _state.update { it.copy(tourReady = false) }
        preparePiano()
        return true
    }

    /** The tour of the tab is over, by any way: the child's tune is back as it was. Nothing with no tour. */
    fun endTour() {
        val kept = aside ?: return
        clearStage(reason = "tour")
        clearTourPart()
        if (kept.inSlot) {
            _state.update { it.copy(view = FluteView.FIRST) }
        } else {
            writer.chooseOctave(kept.octave)
            showTune(kept.score, kept.part, kept.pianoOpen, kept.writing)
        }
        aside = null // last: until here nothing is saved
        preparePiano()
    }

    /** [tune] stands on the first screen as the open slot's does, with nothing saved: the tour's, or the child's coming back. */
    private fun showTune(tune: Score, part: ChosenPart?, pianoOpen: Boolean, writing: Part) {
        writer.open(tune)
        _state.update {
            it.withoutMarks().copy(
                score = writer.score, chosenPart = part, pianoOpen = pianoOpen, writing = writing, octave = writer.octave,
                caret = null, pianoCaret = null, view = FluteView.FIRST, drawer = null, micDenied = false,
            )
        }
    }

    /**
     * The robot helps with the open view (since 2026-12-23, spec `2026-12-23-robot-help-per-view-design.md`): the child's tune
     * stays and nothing is put aside. In Play both parts are woken and the tune starts again at its end while the help stands,
     * so there is a piano to put to sleep. In writing a held key ends with the length it had, and what waits or is chosen stays. A
     * run of Listen to me stops, as nobody reads and plays at once, and its screen stands with its marks ([runWaits]).
     */
    fun beginHelp(kind: TourKind) {
        helping = kind
        when (kind) {
            TourKind.PLAY -> _state.update { it.copy(asleep = emptySet()) }
            TourKind.WRITING -> endHeld()
            TourKind.LISTEN -> if (beatRun != null || listenJob != null) { // else it had ended by itself, and stays so
                logger.d(LogTags.FLUTE, "flute.listen_stop", "reason" to "help", "over" to false)
                endListening(keepScreen = true)
                // Nothing is heard any more: no bubble for it, nor the screen awake.
                _state.update { it.copy(listening = it.listening?.copy(heardNow = null, pitch = null)) }
                runWaits = true
            }
            else -> Unit
        }
    }

    /**
     * That help is over. [again]: a run that waits starts again from its count-in, over the same part; else (a file came, the app
     * was put away) its screen closes. Nothing with no help.
     */
    fun endHelp(again: Boolean) {
        helping = null
        if (!runWaits) return
        endListening()
        if (again) startListening()
    }

    /** The tour's first Play: the first line alone. A second tap while it plays changes nothing. */
    fun playFirstLine() = play(ChosenPart(FirstTune.FIRST_LINE.first, FirstTune.FIRST_LINE.last))

    /** The tour's second Play: the part the child chose. */
    fun playPart() = play(_state.value.chosenPart)

    /** The robot chooses the part itself, where the child's hold would not come. */
    fun chooseTricky() {
        if (canChoosePart) putPart(FirstTune.TRICKY.first, FirstTune.TRICKY.last)
    }

    fun clearTourPart() = clearPart(reason = "tour")

    /** Writing opens for the tour with the flute's keys in their first octave, so its lit key is G4. */
    fun openWritingOnG() {
        openWriting(Part.FLUTE)
        onOctave(1)
    }

    fun closeTourWriting() {
        if (_state.value.view == FluteView.WRITING) closeWriting(WriteDone.OK)
    }

    /**
     * The folded piano's strip was tapped (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`): the first
     * screen shows the piano's lines under the flute's ([FluteUiState.pianoOpen]), logged `flute.piano_open` with [reader] (a
     * screen reader's click) or a finger. Only at rest on the first screen, with a piano to show and the books read.
     */
    fun openPiano(reader: Boolean = false) {
        val s = _state.value
        if (!loaded || s.view != FluteView.FIRST || s.isRunning || !s.hasPiano || s.pianoOpen) return
        _state.update { it.copy(pianoOpen = true) }
        logger.d(LogTags.FLUTE, "flute.piano_open", "by" to by(reader))
    }

    /**
     * The open piano's ▴ was tapped (since 2026-12-17): the piano folds into the strip, logged `flute.piano_fold`. Never in a
     * run.
     */
    fun foldPiano(reader: Boolean = false) {
        val s = _state.value
        if (s.isRunning || !s.pianoOpen) return
        _state.update { it.copy(pianoOpen = false) }
        logger.d(LogTags.FLUTE, "flute.piano_fold", "by" to by(reader))
    }

    private fun by(reader: Boolean): String = if (reader) "reader" else "tap"

    /**
     * The piano folds again, with no log line, as the screen opens anew: another slot, a file in the open slot, another tab
     * (since 2026-12-17; the spec: "folded every time the screen opens").
     */
    private fun foldQuietly() {
        if (_state.value.pianoOpen) _state.update { it.copy(pianoOpen = false) }
    }

    /**
     * A tap on the lines of the first screen (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`): writing
     * opens with [part] chosen, as the toggle chooses it ([onPart]). Nothing while the tune runs or before the books are read.
     */
    fun openWriting(part: Part) {
        if (!loaded || _state.value.isRunning) return
        dismissRefused()
        onPart(part)
        val place = caretPlace(Part.FLUTE)
        val pianoPlace = caretPlace(Part.PIANO)
        writer.caretToEnd() // the caret at the end, in view (since 2026-12-12)
        piano.caretToEnd() // and the piano's (since 2026-12-15)
        written()
        _state.update { it.copy(view = FluteView.WRITING) }
        logger.d(LogTags.FLUTE, "flute.write_open", "part" to part.name.lowercase())
        logCaret(Part.FLUTE, place, reason = "open")
        logCaret(Part.PIANO, pianoPlace, reason = "open")
    }

    /**
     * ✓ OK or the phone's Back on the writing screen ([how]): everything leaving writing must close closes, as a book switch
     * does: a tapped note is silenced, a held key ends with the length it made, a waiting ♯♭ or ⌒ is dropped, the sticker
     * face closes writing nothing and a chosen step is let go (reason `ok` or `back`). The tune is already saved.
     */
    fun closeWriting(how: WriteDone) {
        val reason = how.name.lowercase()
        hushTap(silence = true)
        endHeld()
        dropWaiting(reason)
        _state.update { it.copy(view = FluteView.FIRST) }
        logger.d(LogTags.FLUTE, "flute.write_ok", "how" to reason)
    }

    /**
     * A finger went down on the letter key [key] (0 = C to 6 = B, since 2026-11-18): sound the note it writes at once, its
     * own in the chosen octave, and add it to the tune, or go on with its note ([ScoreWriter]). While the ♯♭ key waits it
     * writes its letter's black note, and D and A do nothing but go on with a hold the touch screen split
     * ([ScoreWriter.takes]); in octave 4 only c⁴ writes.
     */
    fun onKeyPressed(key: Int) {
        if (!loaded) return
        if (pianoChosen) return pianoPressed(key)
        if (!writer.takes(key, clock.nowMillis())) return // a key the keys do not have is not taken either
        hushTap(silence = false) // the key's own note takes the voice
        stopRunning(reason = "key")
        activationJob?.cancel()
        press(key)
        // Sounded after the press, so a key that goes on with its hold sounds the note it wrote, signed or not. Over a held
        // note the new one takes the voice, with no note off, so nothing clicks.
        writer.held?.midi?.let { tonePlayer.noteOn(NoteMath.midiToFrequency(it), TONE_VOLUME) }
    }

    /** The finger lifted off (or slid off) the key [key]; ignored unless that key is the one held, the flute's or the piano's. */
    fun onKeyReleased(key: Int) {
        for (part in Part.entries) if (holdsNote(part, key)) letGo(part, ringOn = true)
    }

    /** A screen reader activated the key [key]: sound the note it writes for one beat of the writing pace and add it, a quarter note. */
    fun onKeyActivated(key: Int) {
        onKeyPressed(key)
        for (part in Part.entries) if (holdsNote(part, key)) letGoAfterTap({ holdsNote(part, key) }) { letGo(part, it) }
    }

    /** A finger went down on the rest key: silence a held note and add a rest that grows while the key stays down, or go on with its rest. */
    fun onRestPressed() {
        if (!loaded) return
        if (pianoChosen) return pianoPressed(key = null)
        hushTap(silence = true)
        stopRunning(reason = "key")
        activationJob?.cancel()
        if (writer.held?.midi != null) tonePlayer.noteOff()
        press(key = null)
    }

    /** The finger lifted off (or slid off) the rest key; ignored unless the rest is the one held, the flute's or the piano's. */
    fun onRestReleased() {
        for (part in Part.entries) if (holdsRest(part)) letGo(part)
    }

    /** A screen reader activated the rest key: a rest of one beat of the writing pace, a quarter rest. */
    fun onRestActivated() {
        onRestPressed()
        for (part in Part.entries) if (holdsRest(part)) letGoAfterTap({ holdsRest(part) }) { letGo(part, it) }
    }

    /**
     * The breath key: ends a held key and marks a breath at the caret, unless a breath stands beside it or the caret is
     * before the first step; with a step chosen on the staff the breath takes its place, unless a breath stands beside it. A tapped note is silenced first, as by the
     * rest key: the breath may take its place.
     */
    fun onBreath() {
        if (!loaded || pianoChosen) return // the piano has no breath
        hushTap(silence = true)
        stopRunning(reason = "key")
        endHeld()
        val breath = writer.breath()
        if (breath.added || breath.dropped.any) written()
        logDropped(breath.dropped, reason = "breath")
        if (breath.dropped.stickers) return // it only closed the sticker face
        if (breath.added) save()
        logger.d(LogTags.FLUTE, "flute.breath", "added" to breath.added, "replaced" to breath.replaced, "inserted" to breath.inserted)
        if (breath.replaced) logSelect(Part.FLUTE, null, reason = "breath")
    }

    /**
     * Plays the tune from the first step, or stops a playback in progress. Nothing to play, or the flute listening:
     * nothing happens. Since 2026-11-28 Play counts in first, as a run does ([countIn]): the stones of the lead-in, a
     * tick for each with the bell on, and then the tune as it always played.
     *
     * With a part chosen ([FluteUiState.chosenPart], since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`, "Play
     * with a part") Play plays only the part: the whole tune's [Performance] cut to it ([Performance.window]), counted in
     * by the part's own place in its bar ([Timetable.ofPart]: a bar, then the clicks up to the part's first step). The part
     * is read once, as Play begins: nothing changes it while the tune runs. A tune with no part plays as before, to the ms.
     */
    fun togglePlayback() {
        if (!loaded) return
        dismissRefused()
        if (_state.value.isPlaying) stopPlayback(reason = "pill") else play(_state.value.chosenPart)
    }

    /**
     * Play, over [part] alone when there is one: the child's chosen one, or the tour's first line, which stands on no band.
     * [again]: the round that ends goes over into another, never "stopped" between, and what sleeps sleeps on ([helping]).
     */
    private fun play(part: ChosenPart?, again: Boolean = false) {
        if ((_state.value.isPlaying && !again) || !_state.value.canPlay || _state.value.isListening) return
        hushTap(silence = true)
        endHeld()
        dropWaiting(reason = "play")
        _state.update { it.copy(view = FluteView.FIRST) } // the first screen in motion (since 2026-12-10)
        val score = writer.score
        // The tune as Play plays it: with a piano that goes on past the flute's line, a rest to its end (never saved).
        val played = Performance.scoreToPlay(score)
        val items = played.line.items
        val pulse = pulse()
        val timetable = Timetable.of(items, part?.steps, pulse, played.startAt)
        // The step the count-in leads to: the first note or rest (the part's first step with a part). A tune with neither has nothing to count in.
        val first = timetable.slots.firstOrNull()?.index
        val tick = if (first != null && _state.value.tick) startPlayTick(pulse, timetable.leadIn) else null
        val pianoNotes = score.piano.notes.size
        val holds = score.line.items.count { it.marks.fermata }
        logger.d(
            LogTags.FLUTE,
            "flute.play",
            "notes" to score.line.items.count { it is Sounding },
            "rests" to score.line.items.count { it is Silence },
            *pulse.fields(),
            "leadIn" to if (first != null) timetable.leadIn else 0,
            "tick" to (tick != null),
            *(if (pianoNotes > 0) arrayOf("piano" to pianoNotes) else emptyArray()),
            *(if (holds > 0) arrayOf("holds" to holds) else emptyArray()),
            *partFields(part),
        )
        val whole = Performance.of(items, played.piano, pulse, played.startAt)
        // A part is the whole's own moments from its first step to its last, so a mark, a slur or a piano key set before it
        // sounds as in the whole. The child's line says whether it goes on to the piano's end, never Play's, which has a rest there.
        val performance = part?.let { whole.window(it.steps, throughEnd = it.throughEnd(score.line.items)) } ?: whole
        val volume = playVolume
        _state.update { it.copy(playScore = played.takeIf { p -> p !== score }, pianoStep = null) } // a round before this one left its last step lit
        // Undispatched, so the animal stands on the count-in's first stone before this call returns.
        playbackJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            // A part's count-in is its own lead-in (`Timetable.ofPart`): its stones stand before the part's first step (since 2026-12-16).
            if (first != null) countIn(tick, first, timetable)
            // Each moment at its own time from here: a main thread that was late catches up, never drifts.
            val start = playClock.markNow()
            for ((atMs, index, at, click, pianoStep, asks) in performance.moments) {
                val wait = atMs - start.elapsedNow().inWholeMilliseconds
                if (wait > 0) delay(wait.milliseconds)
                _state.update {
                    it.copy(
                        playing = Playing(index, at),
                        beatPulse = if (click) it.beatPulse + 1 else it.beatPulse,
                        pianoStep = pianoStep ?: it.pianoStep,
                    )
                }
                val sounding = asks.filter(::awake)
                if (sounding.isNotEmpty()) tonePlayer.play(sounding, volume)
            }
            val rest = performance.lengthMs - start.elapsedNow().inWholeMilliseconds
            if (rest > 0) delay(rest.milliseconds)
            playbackJob = null
            logger.d(LogTags.FLUTE, "flute.play_done")
            if (helping == TourKind.PLAY) play(part, again = true) else _state.update(::ended)
        }
    }

    /** Play's volume: a tune with a piano plays its flute softer, the piano under it, the whole Play through (`DUET_VOLUME`). */
    private val playVolume: Float get() = if (_state.value.hasPiano) DUET_VOLUME else TONE_VOLUME

    /** The chosen [part]'s steps as `flute.play` and `flute.listen` log them (`from`, `to`); none with no part. */
    private fun partFields(part: ChosenPart?): Array<Pair<String, Any?>> =
        if (part != null) arrayOf("from" to part.first, "to" to part.last) else emptyArray()

    /** Whether [ask]'s part is awake: a part asleep is left out of Play from the moment it was tapped. */
    private fun awake(ask: PlayAsk): Boolean = ask.part !in _state.value.asleep

    /**
     * [state] with Play over: nothing playing, Play's own score and piano step gone, and both parts awake (since 2026-12-12,
     * the user's ok: a nap ends with its Play, so the first screen, which shows both awake, tells the truth about the next).
     */
    private fun ended(state: FluteUiState): FluteUiState =
        state.copy(playing = null, playScore = null, pianoStep = null, asleep = emptySet())

    /**
     * [part]'s picture in Play was tapped (since 2026-12-08): it falls asleep, and what it sounds ends (the flute's held
     * note; every key the piano holds), or it wakes and plays from its next note on (`flute.nap`). Nothing with no Play: a
     * nap is Play's alone (since 2026-12-12).
     */
    fun onNap(part: Part) {
        if (!_state.value.isPlaying) return
        val asleep = part !in _state.value.asleep
        _state.update { it.copy(asleep = if (asleep) it.asleep + part else it.asleep - part) }
        if (asleep) {
            when (part) {
                Part.FLUTE -> tonePlayer.play(listOf(PlayAsk.FluteOff), playVolume)
                Part.PIANO -> tonePlayer.pianoOff()
            }
        }
        logger.d(LogTags.FLUTE, "flute.nap", "part" to part.name.lowercase(), "asleep" to asleep)
    }

    /** The piano's files are read ahead while a tune with a piano is on the stage of the shown tab. */
    private fun preparePiano() {
        if (shown && (_state.value.hasPiano || _state.value.writing == Part.PIANO)) tonePlayer.preparePiano()
    }

    /**
     * Starts the tick of Play's count-in: the metronome's own session, a run's kind ([MetronomePlayer.Owner.RUN]: it
     * ends a metronome ticking on its tab, and shows nothing there), of which only the count-in's [leadIn] clicks sound.
     * Null when the phone will not give it the sound: Play then counts in silent, and says nothing about it.
     */
    private fun startPlayTick(pulse: Pulse, leadIn: Int): PlayTick? {
        val session = player.start(
            MetronomeConfig(pulse.bpm, pulse.timeSignature), MetronomePlayer.Owner.RUN, audible = true, sounding = leadIn,
        )
        if (session == MetronomePlayer.NO_SESSION) return null
        return PlayTick(session).also { playTick = it }
    }

    /**
     * Play's count-in (since 2026-11-28; the user: "add same count-in from listen in play view also", ticking for the
     * count-in only): the animal on the first stone at once, then a stone as each click of [tick] is queued, and the
     * tune's first step ([first]) its written distance after the last one (`Timetable.leadGapMs`). A stone is shown when
     * its click is queued and not when it is heard, as Play shows a note when it asks for its sound: the tone and the
     * tick reach the ear about as late as each other, so the hops are even and the first note sounds a click after the
     * last tick. With no tick (the bell off, the sound refused), or once it is over, a stone a click by the clock. The
     * tick's session is stopped when its last tick has rung out, [TICK_OUT_MS] after it is heard.
     */
    private suspend fun CoroutineScope.countIn(tick: PlayTick?, first: Int, timetable: Timetable) {
        val leadIn = timetable.leadIn
        val clickMs = timetable.pulse.clickMs.roundToLong()
        val beats = timetable.pulse.timeSignature.beatsPerBar
        _state.update { it.copy(playing = Playing(first, stone = 0), beatLead = leadIn) }
        var stone = 0
        var last: BeatEvent? = null
        // A click's time by the clock since the stone before: what a stone with no click of its own waits out, so a
        // tick that dies part of the way to a stone does not make that stone late.
        var sinceStone: Job? = null
        while (stone < leadIn) {
            last = awaitClick(tick, stone, clickMs, beats, sinceStone)
            sinceStone?.cancel()
            // The click's own number, so a dropped one skips its stone and the stones stay with the ticks.
            val shown = last?.let { clickOf(it, beats).coerceAtMost(leadIn - 1) } ?: stone
            _state.update { it.copy(playing = Playing(first, stone = shown), beatPulse = it.beatPulse + 1) }
            stone = shown + 1
            if (stone < leadIn) sinceStone = launch { delay(clickMs.milliseconds) }
        }
        if (tick != null && !tick.over) {
            val heardInMs = last?.msUntilAudible() ?: 0L
            viewModelScope.launch {
                delay((heardInMs + TICK_OUT_MS).milliseconds)
                endPlayTick(tick)
            }
        }
        delay(timetable.leadGapMs.roundToLong().milliseconds)
    }

    /**
     * Waits until click [stone] of the count-in's [tick] is queued and gives its event (a later click's, when that one
     * was dropped). Null, by the clock, with no tick or once it is over: at once for the first stone, and for the others
     * when a click's time has passed since the stone before ([sinceStone], running since that stone was shown). A click
     * that has not come after a click and a half (the first: [BeatEvent.MAX_WAIT_MS], the engine may be slow to start)
     * ends the tick, and its stone is shown then.
     */
    private suspend fun awaitClick(tick: PlayTick?, stone: Int, clickMs: Long, beats: Int, sinceStone: Job?): BeatEvent? {
        if (tick == null || tick.over) {
            sinceStone?.join()
            return null
        }
        val event = withTimeoutOrNull((if (stone == 0) BeatEvent.MAX_WAIT_MS else clickMs * 3 / 2).milliseconds) {
            var found: BeatEvent? = null
            while (found == null) {
                val next = tick.clicks.receiveCatching().getOrNull() ?: break // closed: the session ended by itself
                if (clickOf(next, beats) >= stone) found = next
            }
            found
        }
        if (event != null) return event
        if (tick.over) {
            sinceStone?.join() // the session ended while this stone waited: what is left of its click, by the clock
        } else {
            endPlayTick(tick) // its click did not come: no tick that the stones are not with
        }
        return null
    }

    /** The number of a tick's click among its session's, the first 0, in a bar of [beats]. */
    private fun clickOf(event: BeatEvent, beats: Int): Int = (event.click.barIndex * beats + event.click.beatIndex).toInt()

    /** Play ends its count-in's [tick] itself, which is not the tick dying: once, and only while it is still the player's. */
    private fun endPlayTick(tick: PlayTick) {
        if (tick.over) return
        tick.over = true
        tick.clicks.close()
        stopTick(tick.session)
    }

    /**
     * "Your turn" on the beat (since 2026-11-27): the run's own tick starts, a bar's count-in and then the tune at the
     * knob's speed, never waiting, and the microphone opens; each note is asked what sounded in its time ([BeatRun]).
     * Nothing happens while the tune plays back, while it is listening already, or when the tune, or the chosen part,
     * holds no note ([FluteUiState.canListen]). With no tick there is no run.
     */
    fun startListening() {
        if (!loaded) return
        dismissRefused()
        val current = _state.value
        if (current.isPlaying || current.isListening || !current.canListen) return
        hushTap(silence = true) // the microphone must not hear a tapped note
        endHeld()
        tonePlayer.hush() // nor the room that rings on after the last note (the voice since 2026-11-30)
        dropWaiting(reason = "listen")
        if (!beginBeatRun()) return
        _state.update { it.copy(view = FluteView.FIRST) } // the first screen in motion (since 2026-12-10)
        // Every frame, in order (the engine buffers, it does not conflate): the tracker counts frames, a gap being two in
        // a row, and the main thread is busiest right after a judged note, when the staff scrolls and the animal hops, which
        // is just when the next note's gap frames arrive. The finer frames: a short note is heard by them. A failure ends
        // the listening.
        listenJob = engine.pitchFrames(finer = true)
            .onEach { onBeatFrame(it) }
            .catch { e ->
                if (e !is Exception) throw e
                logger.w(LogTags.FLUTE, "flute.listen_error", "message" to e.message, error = e)
                endListening()
            }
            .launchIn(viewModelScope)
    }

    /**
     * A new run on the beat. Its session opens first, so the tick's `metronome.start` line, the `flute.listen` line and
     * the first hop are in it (the final review of 2026-11-27). Then its tick starts, for the run
     * ([MetronomePlayer.Owner.RUN]: a metronome ticking is ended, and the run's starts from its count-in's first click),
     * at the knob's speed and beat, silent with the switch off; when the player will not start it there is no run, and
     * the session closes empty (`flute.listen_refused`). False when there is no tick.
     *
     * With a part chosen (since 2026-12-16, stage 2 of the part, plan Task 9) the run is over the part alone: its timetable
     * is the part's own, as Play's count-in is (`Timetable.ofPart`: a bar, then the clicks up to the part's first step, and
     * the holds of the part's own fermatas), and the setup says the part ([BeatRun.Setup.part]). The part stays when the
     * run ends; a run with none is the whole tune's, as before.
     */
    private fun beginBeatRun(): Boolean {
        val pulse = pulse()
        val tick = _state.value.tick
        val part = _state.value.chosenPart
        // The tick waits through each fermata's hold (since 2026-12-10, plan Task 11): the timetable and the tick take the
        // same holds, the tick's counted from the session's first click.
        val fermatas = Holds.of(writer.tune, pulse.timeSignature)
        val timetable = Timetable.of(writer.tune, part?.steps, pulse, writer.score.startAt, fermatas)
        val holds = timetable.holds.map { ClickHold(timetable.countIn + it.at, it.ms) }
        // What an earlier run measured of how late this phone hears its tick: where this run's beat is until its own
        // count-in measures it (it often cannot: its first click is never in the sound).
        val setup = BeatRun.Setup(
            writer.tune, timetable, floor = roomFloor, tickHeard = tick, tickLagMs = settings.loadTickLag(), part = part?.steps,
        )
        // The session first, so the tick's metronome.start line is in it (the final review); a refused tick closes it empty.
        recorder.start(setup) // the same value the run has: the session writes down what ran
        val session = player.start(MetronomeConfig(pulse.bpm, pulse.timeSignature), MetronomePlayer.Owner.RUN, audible = tick, holds = holds)
        if (session == MetronomePlayer.NO_SESSION) {
            logger.w(LogTags.FLUTE, "flute.listen_refused", "reason" to "tick")
            recorder.end(emptyMap())
            _state.update { it.copy(soundBusy = true) }
            return false
        }
        val run = BeatRun(setup)
        beatRun = BeatRunning(run, session)
        listenSummary.reset()
        // The animal stands on the first stone of the lead-in from the start; only a click heard moves it ([onTick]).
        _state.update { it.withoutMarks().copy(listening = run.listening, beatPlace = timetable.placeAt(0), beatLead = timetable.leadIn) }
        logger.d(
            LogTags.FLUTE, "flute.listen",
            "notes" to writer.tune.count { it is Sounding }, "countIn" to timetable.countIn, "run" to "beat", "tick" to tick,
            *partFields(part),
        )
        return true
    }

    /** The screen has said the sound is busy ([FluteUiState.soundBusy]). */
    fun dismissSoundBusy() = _state.update { it.copy(soundBusy = false) }

    /**
     * The tick's switch beside OK in the speed panel: kept, and the next run, or the next Play for its count-in (since
     * 2026-11-28), takes it as it stands (`flute.tick`).
     */
    fun setTick(on: Boolean) {
        settings.saveListenTick(on)
        _state.update { it.copy(tick = on) }
        logger.d(LogTags.FLUTE, "flute.tick", "on" to on)
    }

    /**
     * A click the player queued. One of the run's tick is told to the run and to the session at once, between the
     * frames, with where the clocks put it on the run's timeline ([clockMs]); click n is counted from the session's bar
     * and beat. The animal hops when the click is heard (as the metronome's light flashes, [BeatEvent.msUntilAudible]),
     * to the tick's place in the tune, if the run still ticks; past the tune's end it stays.
     */
    private fun onTick(event: BeatEvent) {
        // A click of Play's count-in goes to the count-in, which waits for it ([countIn]).
        playTick?.takeIf { it.session == event.sessionId }?.let { tick ->
            tick.clicks.trySend(event)
            return
        }
        val running = beatRun ?: return
        if (event.sessionId != running.session) return
        val timetable = running.run.setup.timetable
        val click = (event.click.barIndex * timetable.pulse.timeSignature.beatsPerBar + event.click.beatIndex).toInt()
        val clockMs = clockMs(running, event)
        running.run.onClick(click, clockMs)
        recorder.click(click, clockMs)
        val place = timetable.placeAt(click) ?: return
        viewModelScope.launch {
            val waitMs = event.msUntilAudible()
            if (waitMs > 0) delay(waitMs.milliseconds)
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
        if (running.run.setup.tickHeard && outputRoute.bluetooth) return null
        val captured = running.newest?.capturedAtNanos ?: return null
        return running.run.nowMs + (event.audibleAtNanos - captured) / NANOS_PER_MS
    }

    /**
     * The player ended a session by itself (focus lost, headphones out, a failure): the run whose tick it was ends, as by
     * Stop. The tick of Play's count-in ending, by itself or by Play's own stop, only leaves the rest of the count-in to
     * the clock: Play never stops for its tick.
     */
    private fun onTickEnded(session: Long) {
        playTick?.takeIf { it.session == session }?.let { tick ->
            tick.over = true
            tick.clicks.close()
            return
        }
        if (beatRun?.session != session) return
        stopListening(reason = "tick")
    }

    /** The one wide Stop while the tune runs: ends the playback or the listening, whichever is on. */
    fun stopRun() {
        if (_state.value.isPlaying) stopPlayback(reason = "pill") else stopListening(reason = "pill")
    }

    /**
     * The phone's answer about the microphone, asked for by "Your turn" ([askingMic]): a yes goes on to listen, unless a file
     * came in while the question was up (plan call 13: the yes was for the tune that was there); a no shows the microphone
     * card, but not after such a file (the new tune shows). Any answer forgets the ask.
     */
    fun onMicResult(granted: Boolean, canAskAgain: Boolean = true) {
        logger.i(LogTags.FLUTE, "flute.mic", "granted" to granted)
        val asked = micAsked
        micAsked = false
        val mic = MicAccess.answered(granted, canAskAgain)
        // The card only for a no to this ask: a file that came after it showed the new tune (the final review of stage 2).
        _state.update { it.copy(micDenied = !mic.granted && asked, micBlocked = mic.blocked) }
        if (!granted) dropWaiting(reason = "listen") // Listen to me was tapped, as when it starts
        else if (asked) startListening()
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
        _state.update { it.copy(view = FluteView.SPEED) }
        logger.d(LogTags.FLUTE, "flute.speed_open", *pulse().fields())
    }

    /** The speed panel's ring: the metronome's tempo, for both tabs ([MetronomeSettings]). */
    fun setBpm(bpm: Int) = metronome.update { it.withBpm(bpm) }

    /** The speed panel's beat buttons: the metronome's beat, for both tabs. */
    fun setTimeSignature(timeSignature: TimeSignature) = metronome.update { it.copy(timeSignature = timeSignature) }

    /** OK on the metronome's ring: the tune is back, its staff in the time signature chosen there (the screen reads the metronome's). */
    fun closeSpeed() {
        _state.update { it.copy(view = FluteView.FIRST) }
        logger.d(LogTags.FLUTE, "flute.speed_done", *pulse().fields())
    }

    /**
     * The tune's tab (the book button on its side, until 2026-12-11) was tapped and the slot drawer opens over the screen (since 2026-12-10;
     * the shelf before): end the playback, the listening and any held key, as [openSpeed] does (the tone player stays open).
     * `flute.shelf_open` keeps its name (plan call 3).
     */
    fun openSlots() = openDrawer(FluteDrawer.SLOTS, event = "flute.shelf_open")

    /** [drawer] opens over the screen, logged as [event] with the open book: what runs or is held ends first ([clearStage]). */
    private fun openDrawer(drawer: FluteDrawer, event: String) {
        clearStage(reason = "book")
        _state.update { it.copy(drawer = drawer) }
        logger.d(LogTags.FLUTE, event, "book" to _state.value.openBook)
    }

    /**
     * A slot of the drawer was tapped: the drawer closes and that book opens ([openBook]) on the first screen (the spec's
     * moves: "the first screen shows it", from writing on its side too); the open one's tile only closes the drawer and
     * changes nothing else.
     */
    fun chooseSlot(index: Int) {
        val other = index != _state.value.openBook
        _state.update { it.copy(drawer = null) }
        openBook(index)
        if (other && _state.value.openBook == index) _state.update { it.copy(view = FluteView.FIRST) }
    }

    /**
     * The tune's tab's 📂 was tapped (since 2026-12-11, stage 6; the spec, "Load") and the Load drawer opens over the first
     * screen, as [openSlots] opens the slot drawer: the playback, the listening and any held key end first.
     * `flute.load_open` (book: the open slot, where a tune brought in goes).
     */
    fun openLoad() = openDrawer(FluteDrawer.LOAD, event = "flute.load_open")

    /**
     * A tile of the Load drawer was picked ([which]: the website or a file on the phone): the drawer closes and
     * `flute.load_pick` says which; the screen then opens the browser or the file picker (`LoadWays`). Nothing else changes:
     * the open slot stays, and a file that comes back goes into it as every file does ([placeInOpenSlot]). With no Load drawer
     * open it does nothing. It answers whether it acted, and the screen opens the browser or the picker only then: a second
     * tap in the same frame, after the first closed the drawer, opens nothing (the final review of 2026-12-11).
     */
    fun pickLoad(which: LoadPick): Boolean {
        if (_state.value.drawer != FluteDrawer.LOAD) return false
        _state.update { it.copy(drawer = null) }
        logger.d(LogTags.FLUTE, "flute.load_pick", "which" to which.name.lowercase())
        return true
    }

    /**
     * The drawer closed with nothing chosen (Back, a swipe down, the scrim): `flute.shelf_close` for the slot drawer, as the
     * open slot tapped, and `flute.load_close` for the Load drawer (since 2026-12-11), each with the open slot (book); for a
     * clear drawer (since 2026-12-17) `flute.clear_keep` (what, how dismiss), as its Keep ([keepTune]).
     */
    fun dismissDrawer() {
        val drawer = _state.value.drawer ?: return
        _state.update { it.copy(drawer = null) }
        when (drawer) {
            FluteDrawer.CLEAR_ALL, FluteDrawer.CLEAR_PIANO -> logClearKeep(drawer, "dismiss")
            FluteDrawer.LOAD -> logger.d(LogTags.FLUTE, "flute.load_close", "book" to _state.value.openBook)
            FluteDrawer.SLOTS -> logger.d(LogTags.FLUTE, "flute.shelf_close", "book" to _state.value.openBook)
        }
    }

    /**
     * A 🗑️ of the first screen was tapped (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`,
     * "Clearing"; the user's pick G1, a drawer that asks): its drawer opens over the screen and nothing is erased yet,
     * `flute.clear_ask` (what). Only where that 🗑️ stands ([FluteUiState.showsClearAll], [FluteUiState.showsClearPiano]): on
     * the first screen, the books read, no drawer open, nothing running and no part chosen.
     */
    fun askClear(what: ClearWhat) {
        val s = _state.value
        val shown = when (what) {
            ClearWhat.ALL -> s.showsClearAll
            ClearWhat.PIANO -> s.showsClearPiano
        }
        if (!loaded || s.view != FluteView.FIRST || s.drawer != null || !shown) return
        dismissRefused()
        _state.update { it.copy(drawer = what.drawer) }
        logger.d(LogTags.FLUTE, "flute.clear_ask", "what" to what.name.lowercase())
    }

    /**
     * The clear drawer's 🗑️ Erase (since 2026-12-17): the drawer closes and the writer erases what it asked about, the whole
     * tune ([ScoreWriter.clearAll]: the beat and the speed stay) or the piano ([ScoreWriter.removePiano]); the slot is
     * stored, the carets go to the end, the writers' as the state's, nothing stays chosen and the piano is folded.
     * `flute.clear` (what; flute and piano: the steps and notes there were). A key held is ended first, as a new beat ends
     * it, so Erase never closes the drawer with the tune as it was. With no clear drawer open it does nothing: a file that
     * came while it asked closed it, and a second tap in the same frame finds it closed.
     */
    fun clear() {
        val what = ClearWhat.of(_state.value.drawer) ?: return
        _state.update { it.copy(drawer = null) }
        endHeld()
        val flute = writer.tune.size
        val pianoNotes = writer.score.piano.notes.size
        val cleared = when (what) {
            ClearWhat.ALL -> writer.clearAll()
            ClearWhat.PIANO -> writer.removePiano()
        }
        if (!cleared) return
        writer.caretToEnd()
        piano.caretToEnd()
        _state.update {
            it.withoutMarks().copy(
                score = writer.score,
                caret = null,
                pianoCaret = null,
                selected = null,
                pianoSelected = null,
                pianoOpen = false,
            )
        }
        save()
        logger.d(LogTags.FLUTE, "flute.clear", "what" to what.name.lowercase(), "flute" to flute, "piano" to pianoNotes)
    }

    /** The clear drawer's ↩️ Keep (since 2026-12-17): the drawer closes and nothing changes, `flute.clear_keep` (how keep). */
    fun keepTune() {
        val what = ClearWhat.of(_state.value.drawer) ?: return
        _state.update { it.copy(drawer = null) }
        logClearKeep(what.drawer, "keep")
    }

    /** `flute.clear_keep`: what the closed [drawer] asked about (all or piano) and [how] it closed (keep or dismiss). */
    private fun logClearKeep(drawer: FluteDrawer, how: String) {
        val what = ClearWhat.of(drawer) ?: return
        logger.d(LogTags.FLUTE, "flute.clear_keep", "what" to what.name.lowercase(), "how" to how)
    }

    /**
     * A book of the shelf was picked: the book left keeps its tune with the metronome's speed and
     * beat as they are now, the staff shows the book at [index], and the metronome takes that
     * book's speed and beat (its bpm brought onto the ring's range). The metronome stays as it is
     * for an empty book: the child writes it at the speed and beat the metronome has, and the book
     * records them when it is left. Nothing changes when the open book is picked again or [index]
     * is off the shelf. Another slot clears the chosen part (since 2026-12-15; `flute.part_clear`, reason `slot`).
     */
    fun openBook(index: Int) {
        if (!loaded || index !in 0 until Songbook.SIZE) return
        val open = _state.value.openBook
        if (index == open) {
            logger.d(LogTags.FLUTE, "flute.shelf_close", "book" to open)
            return
        }
        clearPart(reason = "slot") // first, so nothing written while the book is left can move it or log a second end
        foldQuietly()
        clearStage(reason = "book") // before the tune is read: a held note is part of the book left
        val leaving = leaveOpenBook(next = index)
        val target = _state.value.books[index].score
        writer.open(target)
        val pulse = if (target.isEmpty) null else takePulseOf(target)
        // An empty book has no beat of its own: it takes the metronome's, as the child writes in it.
        writer.retime(metronome.config.value.timeSignature)
        _state.update { s ->
            s.withoutMarks().copy(
                score = writer.score,
                caret = null, // the writers', at the end of the book opened
                pianoCaret = null,
                openBook = index,
                books = s.books.toMutableList().also { it[open] = Book(leaving) },
            )
        }
        preparePiano()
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
     * Drops the step chosen on the staff, or else the step before the caret (since 2026-12-12, a backspace: the last step
     * until then), logging where the caret went (`flute.caret`, reason `erase`); ignored while a key is held, the tune is
     * empty or the caret is before the first step. With 🎹 chosen it is the piano's step, a silence too (`flute.piano_erase`,
     * then `flute.piano_select` when it was the chosen one and `flute.piano_caret` when the caret moved; since 2026-12-15,
     * `PianoWriter.erase`). Stops playback and listening first, and silences a tapped note: one taken out of the tune must not sound on.
     * [part] is the part the sponge's hold began under (since stage 2 of the piano): a repeat of a hold begun before the
     * toggle changed the part erases nothing, as its tick can come in the frame before the key is drawn anew; null (a call
     * that is no hold's) erases in the chosen part.
     *
     * Says whether a hold may go on: false when the press only dropped what waited (a join, a sign, the sticker face, the
     * piano's sign), so the hold stops there and the next press erases (since 2026-12-10, the user's yes to the review;
     * before, the hold's first repeat erased), and false when nothing was erased (the caret at the start, a key held: the
     * stage gate's review of 2026-12-13), as a hold has nothing to go on with. Every press that erased says true.
     */
    fun eraseLast(part: Part? = null): Boolean {
        if (!loaded) return true
        if (part != null && part != _state.value.writing) return true
        hushTap(silence = true)
        stopRunning(reason = "erase")
        val writing = _state.value.writing
        val ofPiano = writing == Part.PIANO
        val keys = keysOf(writing)
        val place = caretPlace(writing)
        val erase = keys.erase()
        if (erase.dropped.any) { // what waited went first (a join, a sign, the sticker face; the piano's sign), and nothing was erased
            written()
            if (ofPiano) logger.d(LogTags.FLUTE, "flute.piano_sign_cancel", "reason" to "erase") else logDropped(erase.dropped, reason = "erase")
            return false
        }
        if (!erase.erased) return false
        written()
        save()
        logger.d(LogTags.FLUTE, if (ofPiano) "flute.piano_erase" else "flute.erase", "left" to keys.stepCount, "selected" to erase.selected)
        // The piano's chosen step erased says so in a line of its own too; the flute's says it in `flute.erase` alone.
        if (ofPiano && erase.selected) logSelect(Part.PIANO, index = null, reason = "erase")
        logCaret(writing, place, reason = "erase")
        return true
    }

    /**
     * Ends a playback in progress, saying what ended it (`pill`, `key`, `erase`, `leave`, `speed`
     * or `book`); its beat hops end with it. Nothing playing: nothing happens.
     */
    private fun stopPlayback(reason: String) {
        if (helping == TourKind.PLAY) helping = null
        if (!_state.value.isPlaying) return
        // Play first, then its count-in's tick, at once (whatever stops Play silences it). In that order: ending the
        // tick closes its clicks, which wakes a count-in waiting for one, and on a phone's main dispatcher it would
        // run on and hop once more before the cancel reached it.
        playbackJob?.cancel()
        playTick?.let(::endPlayTick)
        playTick = null
        playbackJob = null
        tonePlayer.noteOff()
        tonePlayer.pianoOff()
        _state.update(::ended)
        logger.d(LogTags.FLUTE, "flute.stop", "reason" to reason)
    }

    /**
     * Ends the listening early, saying what ended it (`pill`, `key`, `erase`, `leave`, `speed` or
     * `book`), or closes an ended run's screen; the marks go with it (since 2026-12-11: they are shown on Listen to me's
     * screen alone, never on the first screen at rest or in Play). Not listening: nothing happens.
     */
    private fun stopListening(reason: String) {
        if (!_state.value.isListening) return
        // over: the run had ended by itself and only its screen still stood (a silent end logged its own `silent` first).
        logger.d(LogTags.FLUTE, "flute.listen_stop", "reason" to reason, "over" to (beatRun == null && listenJob == null)) // before the session closes, so it is in it
        endListening()
    }

    /**
     * Closes the microphone and clears everything of the listening, its marks and the heard notes' bubbles too (since
     * 2026-12-11); no log line of its own. With [keepScreen] (a run over by itself, [Listening.ended]) the screen stays as
     * the run ended, its marks and its one line if it has one, until it is stopped, which then only clears it: the
     * microphone, the recording and the room's floor are done with here.
     */
    private fun endListening(keepScreen: Boolean = false) {
        listenJob?.cancel()
        listenJob = null
        val shown = _state.value.listening
        if (listenSummary.frames > 0) logListenSummary(shown?.index, shown?.hearing ?: Hearing.CLEAR) // the last partial second
        beatRun?.let { running ->
            beatRun = null // first: the end of its own tick is then no run's
            recorder.end(running.run.marks)
            roomFloor = running.run.floor ?: roomFloor
            // What the run heard of its own tick, for the runs after it; a run that heard too little changes nothing.
            running.run.heardLagMs?.let(settings::saveTickLag)
            stopTick(running.session)
        }
        if (keepScreen) return
        runWaits = false
        _state.update { it.copy(listening = null, marks = emptyMap(), heardInstead = emptyMap()) }
    }

    /**
     * Stops the player when it still ticks for [session], a run's or the count-in's before Play; a session that ended by
     * itself, or that another start has replaced, is left as it is.
     */
    private fun stopTick(session: Long) {
        if (player.playback.value?.sessionId == session) player.stop()
    }

    /** One microphone frame of a run on the beat: the run judges it, and this logs, shows and records what it made of it. */
    private fun onBeatFrame(frame: PitchFrame) {
        val running = beatRun ?: return
        val run = running.run
        running.newest = frame
        val due = run.listening.index
        val step = run.onFrame(frame)
        val listening = step.listening
        if (step.hearingMean != null) {
            logger.d(LogTags.FLUTE, "flute.hearing", "hearing" to listening.hearing, "levelMean" to step.hearingMean)
        }
        listenSummary.add(frame, step.row.decision)
        if (listenSummary.frames >= ListenRules.SUMMARY_FRAMES) logListenSummary(due, listening.hearing)
        step.given.forEach(::logGiven)
        _state.update {
            if (step.given.isEmpty()) it.copy(listening = listening)
            else it.copy(listening = listening, marks = run.marks.toMap(), heardInstead = run.heardInstead.toMap())
        }
        recorder.frame(step.row)
        // The timing is told when the count-in is over, and again whenever it changes (the clocks may come later).
        if (!listening.countIn && running.told != run.timing) {
            running.told = run.timing
            recorder.timing(run.timing, run.tickLagMs)
            logger.d(
                LogTags.FLUTE, "flute.timing",
                "source" to run.timing.name.lowercase(), "anchorMs" to run.anchorMs, "lagMs" to run.tickLagMs,
            )
        }
        if (step.done) {
            if (step.silent) logger.d(LogTags.FLUTE, "flute.listen_stop", "reason" to "silent", "over" to false)
            else logBeatDone(run.marks, listening.often)
        }
        // A run over by itself keeps its screen, its marks and its line if it has one, until it is stopped (with a line only
        // until 2026-12-11).
        if (run.isOver) endListening(keepScreen = true)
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

    /** `flute.listen_summary`, with the note whose time it was ([index]) and what the microphone makes of the sound. */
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
     * one let go of, and it grows from there while the key stays down. A new step changes
     * the tune and is saved; a hold that only goes on is not.
     */
    private fun press(key: Int?) {
        val now = clock.nowMillis()
        val press = writer.press(key, now) ?: return // a key not taken; onKeyPressed asks first
        if (press.dropped.stickers) { // the rest key only closed the sticker face: nothing written, held or grown
            written()
            logDropped(press.dropped, reason = "rest")
            return
        }
        pressed(Part.FLUTE, press, now)
    }

    /**
     * The piano's letter key [key] (null: the rest key) went down, with 🎹 chosen (since stage 2 of the piano): the piano's
     * writer adds its note or silence at its caret (the end, or the middle since 2026-12-15), changes the chosen step or goes
     * on with the key let go of, as the flute's keys do, and it grows while the key stays down. Its note sounds on the piano; a press over a held key lets that key go
     * in the same moment. A change is saved; a hold that only goes on is not.
     */
    private fun pianoPressed(key: Int?) {
        if (key != null && !piano.takes(key, clock.nowMillis())) return
        val ringing = takeRinging() // before the hush, which would stop it: a bounce goes on with it
        hushTap(silence = true)
        stopRunning(reason = "key")
        activationJob?.cancel()
        val before = piano.held?.midi
        val now = clock.nowMillis()
        val press = piano.press(key, now)
        if (press == null) {
            ringing?.let(::pianoKeyOff)
            return
        }
        val held = piano.held
        val goesOn = ringing != null && press.rejoinGapMs != null && held?.midi == ringing
        val asks = if (goesOn) {
            emptyList()
        } else {
            listOfNotNull(ringing?.let(PlayAsk::PianoOff), before?.let(PlayAsk::PianoOff), held?.midi?.let(PlayAsk::PianoOn))
        }
        if (asks.isNotEmpty()) tonePlayer.play(asks, TONE_VOLUME)
        pressed(Part.PIANO, press, now)
    }

    /**
     * A press [part]'s writer took at [now]: the step before it, if a key was held, is logged as ended, and its own step
     * grows from there while the key stays down. A new step changes the tune and is saved; a hold that only goes on is not,
     * and says so (`flute.rejoin`, `flute.piano_rejoin`, with the note gone on with as its note's line names it: E♭ for E's
     * key when the sign wrote it).
     */
    private fun pressed(part: Part, press: ScoreWriter.Press, now: Long) {
        val keys = keysOf(part)
        growJob?.cancel()
        written()
        if (part == Part.FLUTE) logDropped(press.dropped, reason = "rest") // only the flute's rest key drops what waits: a join
        press.ended?.let { logEnded(part, it) }
        if (press.rejoinGapMs == null) {
            save()
        } else {
            val held = keys.held
            logger.d(LogTags.FLUTE, if (part == Part.PIANO) "flute.piano_rejoin" else "flute.rejoin", "midi" to held?.midi, "gapMs" to press.rejoinGapMs)
            // The hold that changed the chosen step goes on with it chosen again; the release before logged it let go.
            if (held?.replaces == true && keys.selected != null) logSelect(part, keys.selected, reason = "key")
        }
        growJob = growing(now, press.elapsedMs, writer.holdTop, keys::grow)
    }

    /**
     * The held key's step changes at each of [HoldLength.nextChangeMs] at the writing pace, from [elapsedMs] held already
     * when the writer took the press at [now], through [grow], going round at [top] (since 2026-12-12) for as long as the
     * key stays down: the release cancels it. Each change is counted from the larger of the time [clock] says the key has
     * been held and the waits added up. On a phone the clock is never behind the waits, so it leads: a wait ends a little
     * late there, and with no end to the round the waits alone would add the lateness up until the length shown was not
     * the one the release writes. The waits lead only where the clock stands still, as a test's fake clock does.
     */
    private fun growing(now: Long, elapsedMs: Long, top: HoldLength, grow: (HoldLength) -> Unit): Job {
        val pulse = ScoreWriter.WRITING_PULSE
        val pressedAt = now - elapsedMs // the writer's own origin, so the length shown and the one written agree
        return viewModelScope.launch {
            var waited = elapsedMs
            while (true) {
                val held = maxOf(waited, clock.nowMillis() - pressedAt)
                val at = HoldLength.nextChangeMs(held, pulse, top)
                delay((at - held).milliseconds)
                waited += at - held
                grow(HoldLength.of(maxOf(waited, clock.nowMillis() - pressedAt), pulse, top))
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
        stopRinging()
        for (part in Part.entries) letGo(part)
        writer.forget()
        piano.forget()
    }

    /**
     * [part]'s held key is let go: its note stops sounding (the flute's at once; the piano's, once the finger has let go of
     * it, [ringOn], only after the rejoin window, [pianoRinging]), and its step takes its length from [heldMs], by default the
     * time since its press, stops growing, shows that length and is saved. Nothing held: nothing happens.
     */
    private fun letGo(part: Part, heldMs: Long? = null, ringOn: Boolean = false) {
        val keys = keysOf(part)
        val midi = keys.held?.midi
        if (part == Part.FLUTE && midi != null) tonePlayer.noteOff()
        val ended = keys.release(clock.nowMillis(), heldMs) ?: return
        if (part == Part.PIANO && midi != null) {
            if (ringOn) ringOut(midi) else pianoKeyOff(midi)
        }
        growJob?.cancel()
        growJob = null
        written()
        save()
        logEnded(part, ended)
    }

    /** A screen reader's tap: the key just pressed is let go after one beat of the writing pace through [letGo], if it is [stillHeld] then. */
    private fun letGoAfterTap(stillHeld: () -> Boolean, letGo: (Long) -> Unit) {
        activationJob = viewModelScope.launch {
            delay(ScoreWriter.TAP_MS.milliseconds)
            if (stillHeld()) letGo(ScoreWriter.TAP_MS)
        }
    }

    /**
     * The step a hold of [part]'s made, logged: `flute.note` or `flute.rest` (the piano's `flute.piano_note` and
     * `flute.piano_rest`; only the flute's note has a `joined`), then the chosen step let go, if the key changed it.
     */
    private fun logEnded(part: Part, ended: ScoreWriter.Ended) {
        val ofPiano = part == Part.PIANO
        when {
            ended.midi == null -> logger.d(
                LogTags.FLUTE, if (ofPiano) "flute.piano_rest" else "flute.rest",
                "heldMs" to ended.heldMs, "length" to ended.length, "added" to ended.added, "replaced" to ended.replaced,
                "inserted" to ended.inserted,
            )
            ofPiano -> logger.d(
                LogTags.FLUTE, "flute.piano_note",
                "midi" to ended.midi, "heldMs" to ended.heldMs, "length" to ended.length, "added" to ended.added, "replaced" to ended.replaced,
                "inserted" to ended.inserted,
            )
            else -> logger.d(
                LogTags.FLUTE, "flute.note",
                "midi" to ended.midi, "heldMs" to ended.heldMs, "length" to ended.length, "added" to ended.added, "joined" to ended.joined,
                "replaced" to ended.replaced, "inserted" to ended.inserted,
            )
        }
        // The key that changed the chosen step let the choice go when it was let go (since 2026-11-24), a letter's and the rest key's alike.
        if (ended.replaced && keysOf(part).selected == null) logSelect(part, index = null, reason = "key")
    }

    /** `flute.select`, or the piano's `flute.piano_select`: the step chosen now ([index], null for none) and what did it. */
    private fun logSelect(part: Part, index: Int?, reason: String) =
        logger.d(LogTags.FLUTE, if (part == Part.PIANO) "flute.piano_select" else "flute.select", "index" to index, "reason" to reason)

    /**
     * Shows what the writer holds: the tune, the key under a finger, whether a join or a sign waits, the octave and the chosen
     * step. The one place the chosen part moves (since 2026-12-15): the flute's line the writer holds is read against the
     * state's own, which still stands as it was before the change, and the part follows its notes ([partAfterWrite]); every
     * change the keys make comes through here (what replaces the whole tune, [load], [openBook] and [placeInOpenSlot], copies
     * `writer.score` itself and clears the part instead).
     */
    private fun written() {
        val before = _state.value
        val part = partAfterWrite(before)
        _state.update {
            it.copy(
                chosenPart = part,
                score = writer.score, held = writer.held, joinWaiting = writer.joinWaiting,
                signWaiting = if (it.writing == Part.PIANO) piano.signWaiting else writer.signWaiting,
                octave = writer.octave, selected = writer.selected, caret = writer.caret.takeIf { c -> c < writer.tune.size },
                pianoOctave = piano.octave, pianoHeld = piano.held, pianoSelected = piano.selected,
                pianoCaret = piano.caret.takeIf { c -> c < piano.part.steps.size },
                stickersOpen = writer.stickersOpen, stickerGroup = writer.group,
            )
        }
        if (before.chosenPart != null && part == null) {
            logPartClear(reason = if (writer.tune.isEmpty()) "empty" else "erased")
        }
    }

    /**
     * [state]'s chosen part once the writer's line has changed from the state's (since 2026-12-15, [PartEdit.after]), null
     * when it is gone. Where the edit was is the state's own chosen step and caret, which still stand as they were before the
     * change ([PartEdit.near]): a run of equal steps leaves the place open and the keys' own place says which one was meant.
     */
    private fun partAfterWrite(state: FluteUiState): ChosenPart? {
        val part = state.chosenPart ?: return null
        val before = state.score.line.items
        val after = writer.tune
        if (before == after) return part
        return PartEdit.after(part, before, after, near = PartEdit.near(state.selected, state.caret, before.size, after.size))
    }

    /**
     * The chosen part ends ([reason]: `x`, `slot`, `file` or `tab`; since 2026-12-15): `flute.part_clear`, once, and nothing
     * when no part stood. Writing's own ends, `erased` and `empty`, are logged by [written].
     */
    private fun clearPart(reason: String) {
        if (_state.value.chosenPart == null) return
        _state.update { it.copy(chosenPart = null) }
        logPartClear(reason)
    }

    /**
     * Whether a part can be chosen, moved or cleared now: the books are read, no tune runs and the first screen shows, with
     * no drawer over it (the drawer since 2026-12-22: a part chosen under the clear drawer, which opens only with none
     * chosen, stood over an empty line once Erase had run).
     */
    private val canChoosePart: Boolean
        get() = loaded && _state.value.let { !it.isRunning && it.view == FluteView.FIRST && it.drawer == null }

    /**
     * The long press on a step, or the drag after it or a handle's (since 2026-12-15): the part runs from the step [from] to
     * the step [to] under the finger, in either order ([ChosenPart.of]: a step past the line's end is its last, a breath at
     * an end moves one step in). The band follows the finger, so nothing is logged until [onPartSettled]. Nothing for a line
     * with no note, while a tune runs or off the first screen.
     */
    fun onPartMove(from: Int, to: Int) {
        if (canChoosePart) putPart(from, to)
    }

    /**
     * The finger lifted: the part stands as the gesture left it, and `flute.part_choose` says so once (from, to, how: [how]
     * lowercase). Nothing logged when no part is chosen.
     */
    fun onPartSettled(how: PartHow) {
        if (!canChoosePart) return
        _state.value.chosenPart?.let { logPartChosen(it, how) }
    }

    /** The ✕ on the band: the part is cleared (`flute.part_clear`, reason `x`). */
    fun onPartClear() {
        if (canChoosePart) clearPart(reason = "x")
    }

    /**
     * A screen reader's "Choose a part from here" on the step at [index]: the part runs from it to the part's last step, else
     * is that step alone. Logged at once, as `flute.part_choose` with how `reader`.
     */
    fun onPartFrom(index: Int) {
        if (!canChoosePart) return
        putPart(index, _state.value.chosenPart?.last ?: index)?.let { logPartChosen(it, PartHow.READER) }
    }

    /**
     * A screen reader's "End the part here" on the step at [index]: the part runs from its first step to it, else is that step
     * alone. Logged at once, as [onPartFrom].
     */
    fun onPartTo(index: Int) {
        if (!canChoosePart) return
        putPart(_state.value.chosenPart?.first ?: index, index)?.let { logPartChosen(it, PartHow.READER) }
    }

    /** The part the steps [from] and [to] choose in the flute's line, put in the state and given; null, and nothing put, for a line with no note. */
    private fun putPart(from: Int, to: Int): ChosenPart? {
        val part = ChosenPart.of(_state.value.score.line.items, from, to) ?: return null
        _state.update { it.copy(chosenPart = part) }
        return part
    }

    private fun logPartChosen(part: ChosenPart, how: PartHow) =
        logger.d(LogTags.FLUTE, "flute.part_choose", "from" to part.first, "to" to part.last, "how" to how.name.lowercase())

    private fun logPartClear(reason: String) = logger.d(LogTags.FLUTE, "flute.part_clear", "reason" to reason)

    /**
     * A tap on the step at [index] of the staff (since 2026-11-24; the user's pick C since 2026-12-12,
     * [ScoreWriter.tapStep]): the caret goes right after it, or, when it stands there already, the step is chosen for the
     * keys to change; the chosen step is let go. The step sounds whichever it is. Nothing while the tune runs, whose staff
     * takes no tap.
     */
    fun onStepTapped(index: Int) {
        if (!loaded || pianoChosen) return // with 🎹 chosen the flute's names are not tapped
        if (_state.value.isRunning) return
        soundStep(index)
        tapStep(Part.FLUTE, index, reason = "tap")
    }

    /**
     * The tap on [part]'s step at [index], by its writer's table ([KeysWriter.tapStep]), shown and logged: `flute.select`
     * (the piano's `flute.piano_select`; reason `tap`) when the choice changed, `flute.caret` (`flute.piano_caret`; with
     * [reason]: `tap` for a step's own tap, `bar` for a bar line's) when the caret moved, and, on the flute's staff, a sticker
     * face closed or a waiting join dropped as a tap's (reason `select`; the piano has neither). Silent: a step's tap sounds
     * it before ([soundStep], [soundPianoStep]). Nothing while a key is held or for a step the part does not have.
     */
    private fun tapStep(part: Part, index: Int, reason: String) {
        val keys = keysOf(part)
        val before = keys.selected
        val place = caretPlace(part)
        val flute = part == Part.FLUTE
        val joinWaited = flute && writer.joinWaiting
        val faceOpen = flute && writer.stickersOpen
        if (!keys.tapStep(index)) return // a tap while a key is held, or off the part
        written()
        if (faceOpen && !writer.stickersOpen) logDropped(ScoreWriter.Dropped(stickers = true), reason = "select")
        if (keys.selected != before) logSelect(part, keys.selected, reason = "tap")
        logCaret(part, place, reason)
        if (joinWaited && !writer.joinWaiting) logDropped(ScoreWriter.Dropped(join = true), reason = "select")
    }

    /**
     * A tap on the writing staff's clef or time figures (since 2026-12-12): the caret before the first step, nothing chosen;
     * the piano's caret with 🎹 chosen (since 2026-12-15).
     */
    fun onClefTapped() = placeCaret(0, reason = "clef")

    /**
     * A tap on a bar line of the writing staff (since 2026-12-12): the tap on [stepBefore], the step or breath before it
     * (since 2026-12-15, by the same table as the step's own tap, [tapStep]; the piano's step before it with 🎹 chosen):
     * the caret right after it, or, when it stands there already, the step chosen; the chosen step is let go.
     * Logged as a step's tap is, the caret's line with reason `bar`, but silent: the bar line is not the step. Nothing while
     * the tune runs, whose staff takes no tap, or while a key is held.
     */
    fun onBarTapped(stepBefore: Int) {
        if (!loaded || _state.value.isRunning) return
        tapStep(_state.value.writing, stepBefore, reason = "bar")
    }

    /**
     * The chosen part's caret at [at] and nothing chosen ([KeysWriter.placeCaret]), shown and logged with [reason]: the
     * clef's tap and the card's (a bar line's is [onBarTapped]); a chosen step let go logs `flute.select` (the piano's
     * `flute.piano_select`), then the caret's line, and the flute's waiting join or sticker face dropped is logged as a
     * tap's. Nothing while the tune runs or while a key is held. The other part's caret is never touched.
     */
    private fun placeCaret(at: Int, reason: String) {
        if (!loaded || _state.value.isRunning) return
        val part = _state.value.writing
        val keys = keysOf(part)
        val before = keys.selected
        val place = caretPlace(part)
        val flute = part == Part.FLUTE
        val joinWaited = flute && writer.joinWaiting
        val faceOpen = flute && writer.stickersOpen
        if (!keys.placeCaret(at)) return
        val dropped = ScoreWriter.Dropped(join = joinWaited && !writer.joinWaiting, stickers = faceOpen && !writer.stickersOpen)
        if (before == null && caretPlace(part) == place && !dropped.any) return
        written()
        if (before != null) logSelect(part, index = null, reason = "tap")
        logCaret(part, place, reason)
        if (dropped.any) logDropped(dropped, reason = "select")
    }

    /** [part]'s caret as `flute.caret` and `flute.piano_caret` name it: its place, or `end` at the end. */
    private fun caretPlace(part: Part): Any = keysOf(part).let { if (it.caret < it.stepCount) it.caret else "end" }

    /**
     * `flute.caret` (the flute's, since 2026-12-12) or `flute.piano_caret` (the piano's, since 2026-12-15), when [part]'s
     * caret is no longer at [before]: moved by a tap, opening writing or 🧽.
     */
    private fun logCaret(part: Part, before: Any, reason: String) {
        val at = caretPlace(part)
        val event = if (part == Part.PIANO) "flute.piano_caret" else "flute.caret"
        if (at != before) logger.d(LogTags.FLUTE, event, "at" to at, "reason" to reason)
    }

    /**
     * The ⌒ key (since 2026-11-16): the next note pressed is joined to the step before the caret (the last one, with the
     * caret at the end; since 2026-12-12), or a second tap cancels the join.
     * It never ends a held key, unlike the breath key: a tap while a key is held joins the held note to the next, so that
     * note goes on sounding and growing until the next press ends it. A key held on the chosen step is not joined to
     * anything ([ScoreWriter.canJoin]).
     */
    fun onJoin() {
        if (!loaded || pianoChosen) return // a slur would change nothing a piano plays
        stopRunning(reason = "key")
        val faceOpen = writer.stickersOpen
        val waiting = writer.join()
        written()
        if (faceOpen) return logDropped(ScoreWriter.Dropped(stickers = true), reason = "join") // it only closed the face
        logger.d(LogTags.FLUTE, "flute.join", "waiting" to waiting)
    }

    /**
     * The ♯♭ key (since 2026-11-17): the next note key pressed writes its letter's sharp or flat, or a second tap drops it.
     * It never ends a held key: a tap while a key is held waits for the next press.
     */
    fun onSign() {
        if (!loaded) return
        stopRunning(reason = "key")
        val part = _state.value.writing
        val faceOpen = part == Part.FLUTE && writer.stickersOpen
        val waiting = keysOf(part).sign()
        written()
        if (faceOpen) return logDropped(ScoreWriter.Dropped(stickers = true), reason = "sign") // it only closed the face
        logger.d(LogTags.FLUTE, if (part == Part.PIANO) "flute.piano_sign" else "flute.sign", "waiting" to waiting)
    }

    /**
     * The sticker key (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The keys"): its second face
     * opens on the group used last, or a second tap closes it ([ScoreWriter.stickers]). A running tune stops, as for every
     * tool key; a tapped note is silenced and a held key ended first, as the face takes the letter keys; opening drops a
     * waiting join or sign. Refused with no step to put a sticker on. Nothing with 🎹 chosen, which has no sticker key.
     */
    fun onStickers() {
        if (!loaded || pianoChosen) return
        stopRunning(reason = "key")
        hushTap(silence = true)
        endHeld()
        val wasOpen = writer.stickersOpen
        val face = writer.stickers()
        written()
        logDropped(face.dropped, reason = "stickers")
        if (face.open != wasOpen) logStickers(face.open, reason = "key")
    }

    /** A group pill on the open face: the letter keys show [group]'s stickers. The one shown again does nothing. */
    fun onStickerGroup(group: StickerGroup) {
        if (!writer.chooseGroup(group)) return
        written()
        logStickers(open = true, reason = "group")
    }

    /**
     * A sticker on the open face: it is put on the step the writer names (the chosen one, else the last that is not a
     * breath) or taken off ([ScoreWriter.stick]), saved, and the face closes and lets the choice go. One that writes
     * nothing (staccato, accent or tenuto on a rest, a key that is off) does nothing.
     */
    fun onSticker(sticker: Sticker) {
        val chosen = writer.selected
        val stuck = writer.stick(sticker) ?: return
        written()
        save()
        logger.d(LogTags.FLUTE, "flute.mark", "step" to stuck.step, "kind" to stuck.kind.name.lowercase(), "on" to stuck.on)
        logStickers(open = false, reason = "sticker")
        if (chosen != null) logSelect(Part.FLUTE, null, reason = "sticker")
    }

    /**
     * An octave pill (since 2026-11-18, spec `2026-11-18-flute-every-octave-design.md`, Revision 3): the letter keys write
     * in [octave], 1 to 4, until another pill is tapped. The chosen one again does nothing. It never ends a held key,
     * whose note goes on under its finger, and drops no waiting join or sign.
     */
    fun onOctave(octave: Int) {
        // Each part's own octaves: the piano's, 2 to 5, are kept apart from the flute's (since stage 2 of the piano).
        val part = _state.value.writing
        if (!keysOf(part).chooseOctave(octave)) return
        stopRunning(reason = "key")
        written()
        logger.d(LogTags.FLUTE, if (part == Part.PIANO) "flute.piano_octave" else "flute.octave", "octave" to octave)
    }

    /** Whether [part]'s rest key is the one held now. */
    private fun holdsRest(part: Part): Boolean = keysOf(part).held?.isRest == true

    /** Whether [part]'s letter key [key] is the one held now. */
    private fun holdsNote(part: Part, key: Int): Boolean = keysOf(part).held?.let { it.midi != null && it.key == key } == true

    /**
     * [part]'s writer, as the keys ask it: what a tap on a step, the caret, a pill, ♯♭, 🧽 and a key let go do is written
     * once for the flute and the piano ([KeysWriter]).
     */
    private fun keysOf(part: Part): KeysWriter = if (part == Part.PIANO) piano else writer

    /** Whether the keys write the piano (🎹 chosen on the instrument tabs). */
    private val pianoChosen: Boolean get() = _state.value.writing == Part.PIANO

    /** Ends a playback or a listening in progress, whichever is on, saying what ended it. */
    private fun stopRunning(reason: String) {
        stopPlayback(reason)
        stopListening(reason)
    }

    /**
     * Something other than a key takes the tab ([reason]: `leave`, `speed`, `book` or `file`): a refused file's line goes
     * ([dismissRefused]; a file's own refusal is set after this), the playback or the listening ends, then a held key, and a
     * waiting join or sign is dropped.
     */
    private fun clearStage(reason: String) {
        dismissRefused()
        hushTap(silence = true)
        stopRunning(reason)
        endHeld()
        dropWaiting(reason)
    }

    /**
     * A tap on the stage beside the notes (since 2026-11-24, the user: "when user tap on white section with metronome and
     * notes, but does not select any note it should deselect currently selected note"): the chosen step is let go, and
     * the caret goes to the end (since 2026-12-12; the piano's too since 2026-12-15, with 🎹 chosen). Nothing while the tune
     * runs or while a key is held ([ScoreWriter.placeCaret]: a second finger must not end the choice under the held key).
     */
    fun onStageTapped() {
        if (_state.value.isRunning) return
        placeCaret(keysOf(_state.value.writing).stepCount, reason = "stage")
    }

    /**
     * An instrument tab on the writing card (since stage 2 of the piano, spec `2026-12-08-flute-piano-design.md`, "Writing it
     * (stage 2)"; the 🪈 | 🎹 toggle over the writing staff until 2026-12-11): the keys write [part] from now on. The chosen one again does nothing. Another ends a held key
     * with the length it made, silences a tapped note, lets a chosen step go and drops a waiting ♯♭ or ⌒ (reason `part`);
     * choosing the piano reads its sound's files. Nothing while the tune runs, which shows no tabs.
     */
    fun onPart(part: Part) {
        if (!loaded || _state.value.isRunning || _state.value.writing == part) return
        hushTap(silence = true)
        endHeld()
        dropWaiting(reason = "part")
        _state.update { it.copy(writing = part) }
        written() // the sign the keys show is the chosen part's
        preparePiano()
        logger.d(LogTags.FLUTE, "flute.part", "part" to part.name.lowercase())
    }

    /**
     * A tap on the step at [index] of the piano's part, with 🎹 chosen (since stage 2 of the piano): it sounds, a chord
     * whole, and, as a tap on the flute's step does since 2026-12-15 ([PianoWriter.tapStep]), the caret goes right after it
     * (`flute.piano_caret`), or, when it stands there already, the step is chosen for the keys to change; the chosen step is
     * let go (`flute.piano_select`). Nothing while the tune runs, or with the flute chosen.
     */
    fun onPianoStepTapped(index: Int) {
        if (!loaded || !pianoChosen || _state.value.isRunning) return
        soundPianoStep(index)
        tapStep(Part.PIANO, index, reason = "tap")
    }

    /**
     * A tapped piano step sounds: each of its notes for its own length at the knob's speed, as Play times them
     * ([Performance]); a silence is silence. Nothing while a key is held, which keeps the sound.
     */
    private fun soundPianoStep(index: Int) {
        if (piano.held != null) return
        hushTap(silence = true)
        val step = piano.part.steps.getOrNull(index) ?: return
        if (step.notes.isEmpty()) return
        val alone = PianoPart.of(step.notes.map { it.copy(start = PianoTime.ZERO) })
        val moments = Performance.of(emptyList(), alone, pulse(), Duration.ZERO).moments
        // Undispatched: the chord sounds before the tap returns.
        pianoTapJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            var at = 0L
            for ((atMs, _, _, _, _, asks) in moments) {
                if (atMs > at) delay((atMs - at).milliseconds)
                at = atMs
                tonePlayer.play(asks, TONE_VOLUME)
            }
        }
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
            delay(Playback.durationMs(note.duration, pulse()).milliseconds)
            tonePlayer.noteOff()
        }
    }

    /**
     * Ends a tapped note's sound before something else takes the voice: [silence] lets it go (the rest key, the breath
     * key and the sponge, which may take the note out of the tune, Play, Listen to me and leaving the stage); without it
     * a note key's own sound takes over with no note off. Either way its end can no longer cut what sounds next. A note
     * let go rings its room on for a second and more: Listen to me, whose microphone must not hear that, hushes the
     * voice besides ([startListening]).
     */
    private fun hushTap(silence: Boolean) {
        hushPianoTap()
        val job = tapSoundJob ?: return
        tapSoundJob = null
        if (!job.isActive) return
        job.cancel()
        if (silence) tonePlayer.noteOff()
    }

    /** [midi], the piano key let go of, stops after the rejoin window, unless a press goes on with it first ([takeRinging]). */
    private fun ringOut(midi: Int) {
        stopRinging()
        pianoRinging = midi
        pianoRingJob = viewModelScope.launch {
            delay(ScoreWriter.HOLD_REJOIN_MS.milliseconds)
            pianoRinging = null
            pianoRingJob = null
            pianoKeyOff(midi)
        }
    }

    /** The piano key [midi] that the keys sounded is let go. */
    private fun pianoKeyOff(midi: Int) = tonePlayer.play(listOf(PlayAsk.PianoOff(midi)), TONE_VOLUME)

    /** The key ringing out, its stop no longer waiting: the press that takes it stops it or goes on with it. */
    private fun takeRinging(): Int? {
        pianoRingJob?.cancel()
        pianoRingJob = null
        return pianoRinging.also { pianoRinging = null }
    }

    /** The key ringing out stops now. */
    private fun stopRinging() {
        takeRinging()?.let(::pianoKeyOff)
    }

    /** A tapped piano step's notes are let go at once, every piano key with them: whatever takes the sound comes first. */
    private fun hushPianoTap() {
        stopRinging()
        val job = pianoTapJob ?: return
        pianoTapJob = null
        if (!job.isActive) return
        job.cancel()
        tonePlayer.pianoOff()
    }

    /**
     * Drops a waiting join and a waiting sign, and lets a chosen step go, the flute's and the piano's, shown and logged
     * with what dropped them.
     */
    private fun dropWaiting(reason: String) {
        val dropped = writer.dropWaiting()
        val unselected = writer.unselect()
        val pianoDropped = piano.dropWaiting()
        val pianoUnselected = piano.unselect()
        if (dropped.any || unselected || pianoDropped.any || pianoUnselected) written()
        logDropped(dropped, reason)
        if (unselected) logSelect(Part.FLUTE, null, reason = reason)
        if (pianoDropped.sign) logger.d(LogTags.FLUTE, "flute.piano_sign_cancel", "reason" to reason)
        if (pianoUnselected) logSelect(Part.PIANO, index = null, reason = reason)
    }

    /**
     * What the writer dropped ([dropped]: which key or event drops what is the writer's rule), logged with what dropped
     * it: `flute.join_cancel`, then `flute.sign_cancel`, then the sticker face closed (`flute.stickers`, since 2026-12-09).
     */
    private fun logDropped(dropped: ScoreWriter.Dropped, reason: String) {
        if (dropped.join) logger.d(LogTags.FLUTE, "flute.join_cancel", "reason" to reason)
        if (dropped.sign) logger.d(LogTags.FLUTE, "flute.sign_cancel", "reason" to reason)
        if (dropped.stickers) logStickers(open = false, reason)
    }

    /** The sticker key's face opened, showed another group or closed ([reason]: what did it). */
    private fun logStickers(open: Boolean, reason: String) =
        logger.d(LogTags.FLUTE, "flute.stickers", "open" to open, "group" to writer.group.name.lowercase(), "reason" to reason)

    /**
     * The metronome tab's pulse: its tempo, in its ring's range (a stored one from an older build
     * may lie outside), counted in its time signature's beats as the metronome clicks them.
     */
    private fun pulse(): Pulse {
        // The tour's tune plays at its own speed whatever the metronome says, which is not told (since 2026-12-23).
        if (aside != null) return Pulse(FirstTune.BPM, FirstTune.score.time)
        val config = metronome.config.value
        return Pulse(TempoBand.clamp(config.bpm), config.timeSignature)
    }

    /**
     * Every change to the tune comes through here: it is saved to the open book, with the
     * metronome's speed and beat it is written at, and any marks of a "Your turn", keyed
     * by step, no longer fit it. Since 2026-12-11 none stand by then (they are shown on a run's screen alone, and every
     * change ends the run first, taking them with it): the clearing here stays so a change that did not end it first could
     * never leave marks on the wrong steps.
     */
    private fun save() {
        if (_state.value.marks.isNotEmpty()) _state.update { it.withoutMarks() }
        // A piano written away folds with it, so the next one written from the dashed 🎹 ＋ comes back folded (the plan's call
        // P4; the final review of stage 1). Read from the writer: the state may not hold the change yet.
        if (!writer.score.piano.hasNotes) foldQuietly()
        store()
    }

    /** Stores the open book as it stands ([scoreNow]); the marks are left as they are (none stand outside a run's screen, which [onBeat] ends). */
    private fun store() {
        if (aside?.inSlot != false) books.save(_state.value.openBook, scoreNow())
    }

    /** The tune as it stands, with the speed the metronome has now (its beat is the score's, [onBeat]). */
    private fun scoreNow(): Score = writer.score.copy(tempo = metronome.config.value.bpm)

    /** A pulse's two fields of a log line, `none` for both when there is none (an empty book). */
    private fun Pulse?.fields(): Array<Pair<String, Any?>> = arrayOf("bpm" to this?.bpm, "time" to this?.timeSignature?.label)

    override fun onCleared() {
        tapSoundJob?.cancel()
        pianoTapJob?.cancel()
        pianoRingJob?.cancel()
        playbackJob?.cancel()
        activationJob?.cancel()
        growJob?.cancel()
        // A run's tick never outlives its screen, nor does its recording (the review of 2026-11-28: a debug build's
        // session stayed open, and the next sound heard on another tab went into it).
        endListening()
        playTick?.let(::endPlayTick) // nor Play's: its stop may still have been due, after a short tune
        tonePlayer.close()
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000.0

        /**
         * How long after the last tick of Play's count-in is heard its session is stopped: past the tick's own length, so
         * closing the output (which drops what is queued) cuts nothing, and a click's time at the knob's top speed.
         */
        const val TICK_OUT_MS = 300L
    }
}
