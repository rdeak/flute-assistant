// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.fakes

import hr.bertlab.fluteassistant.audio.OutputRoute
import hr.bertlab.fluteassistant.audio.flute.FluteTonePlayer
import hr.bertlab.fluteassistant.audio.metronome.BeatEvent
import hr.bertlab.fluteassistant.audio.metronome.ClickHold
import hr.bertlab.fluteassistant.audio.metronome.MetronomePlayer
import hr.bertlab.fluteassistant.audio.metronome.PlaybackState
import hr.bertlab.fluteassistant.audio.tuner.ReferenceTonePlayer
import hr.bertlab.fluteassistant.audio.tuner.TunerEngine
import hr.bertlab.fluteassistant.core.MonotonicClock
import hr.bertlab.fluteassistant.domain.flute.FirstTuneState
import hr.bertlab.fluteassistant.domain.flute.BeatFrame
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.BookStore
import hr.bertlab.fluteassistant.domain.flute.ListenRecorder
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.notes.HoldRecorder
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.RoundRecorder
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleRecorder
import hr.bertlab.fluteassistant.domain.notes.ScaleRules
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.perform.PlayAsk
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.settings.SettingsStore
import hr.bertlab.fluteassistant.domain.settings.StoredTunes
import hr.bertlab.fluteassistant.domain.settings.ThemeChoice
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import hr.bertlab.fluteassistant.domain.tuner.TunerMode
import hr.bertlab.fluteassistant.playback.BackgroundPlayback
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

class FakeMetronomePlayer : MetronomePlayer {
    val events = MutableSharedFlow<BeatEvent>(extraBufferCapacity = 64)
    override val beatEvents: Flow<BeatEvent> = events

    val endedSessions = MutableSharedFlow<Long>(extraBufferCapacity = 16)
    override val sessionEnded: Flow<Long> = endedSessions

    private val _playback = MutableStateFlow<PlaybackState?>(null)
    override val playback: StateFlow<PlaybackState?> = _playback
    var playing = false

    /** One start the player was asked for: its settings and whom it ticks for. */
    data class Started(
        val config: MetronomeConfig,
        val owner: MetronomePlayer.Owner,
        val audible: Boolean = true,
        val sounding: Int = Int.MAX_VALUE,
        val holds: List<ClickHold> = emptyList(),
    )

    /** Every start, in order. */
    val started = mutableListOf<Started>()
    val updates = mutableListOf<MetronomeConfig>()
    var stopCount = 0
    var refuseStart = false
    var lastSession = 0L

    /** Every start asked for, a refused one too. */
    var attempts = 0

    override fun start(config: MetronomeConfig, owner: MetronomePlayer.Owner, audible: Boolean, sounding: Int, holds: List<ClickHold>): Long {
        attempts++
        val running = _playback.value
        // As the engine: the tab's start while the tab ticks keeps its session; anything else ends a running one first,
        // and only then is the phone asked for the sound, so a refused start has still ended what ran ([refuseStart]).
        if (running != null && owner == MetronomePlayer.Owner.METRONOME && running.owner == MetronomePlayer.Owner.METRONOME) {
            started += Started(config, owner, audible, sounding, holds)
            update(config)
            return running.sessionId
        }
        if (running != null) stop()
        if (refuseStart) return MetronomePlayer.NO_SESSION
        started += Started(config, owner, audible, sounding, holds)
        playing = true
        _playback.value = PlaybackState(++lastSession, config, owner)
        return lastSession
    }

    override fun update(config: MetronomeConfig) {
        updates += config
        _playback.update { it?.copy(config = config) }
    }

    override fun stop() {
        stopCount++
        if (playing) endedSessions.tryEmit(lastSession)
        playing = false
        _playback.value = null
    }

    /** Simulates the engine stopping by itself (focus loss, headphones unplugged, failure). */
    fun simulateEngineStop() {
        playing = false
        _playback.value = null
        endedSessions.tryEmit(lastSession)
    }
}

/** Where the sound goes, as a test sets it: the phone's speaker unless [bluetooth]. */
class FakeOutputRoute(override var bluetooth: Boolean = false) : OutputRoute

class FakeBackgroundPlayback : BackgroundPlayback {
    var startCount = 0
    override fun start() { startCount++ }
}

class FakeTunerEngine : TunerEngine {
    val frames = MutableSharedFlow<PitchFrame>(extraBufferCapacity = 64)
    var flowOverride: Flow<PitchFrame>? = null
    var subscriptions = 0

    /** Whether each collection asked for the finer frames too, in order. */
    val finerAsked = mutableListOf<Boolean>()

    override fun pitchFrames(finer: Boolean): Flow<PitchFrame> {
        subscriptions++
        finerAsked += finer
        return flowOverride ?: frames
    }
}

class FakeReferenceTonePlayer : ReferenceTonePlayer {
    data class Played(val frequencyHz: Double, val durationMs: Int, val volume: Float)

    val played = mutableListOf<Played>()
    var stopCount = 0

    override fun play(frequencyHz: Double, durationMs: Int, volume: Float) {
        played += Played(frequencyHz, durationMs, volume)
    }

    override fun stop() { stopCount++ }
}

/** Counts every call; [sounding] is the note a real player would be holding right now. */
class FakeFluteTonePlayer : FluteTonePlayer {
    data class NoteOn(val frequencyHz: Double, val volume: Float)

    val notesOn = mutableListOf<NoteOn>()
    /** The joined notes Play moved the voice to, with no new attack. */
    val glides = mutableListOf<NoteOn>()
    var sounding: NoteOn? = null
    var offCount = 0
    var hushCount = 0
    var openCount = 0
    var closeCount = 0
    var isOpen = false

    /** What was asked of the voice, in order: `on`, `glide`, `off`, `hush`. */
    val asked = mutableListOf<String>()

    /** Runs at each hush, before it is counted: for a test that needs to know what had happened by then. */
    var onHush: () -> Unit = {}

    /** The piano's asks Play sent, in order, one list a moment that had any (since 2026-12-08). */
    val pianoAsked = mutableListOf<List<PlayAsk>>()
    var pianoOffCount = 0
    var preparePianoCount = 0

    /** The piano keys sounding now: struck and not let go, by Play, a held key or a tapped step (since stage 2 of the piano). */
    val pianoSounding = mutableSetOf<Int>()

    /** Every moment Play sent ([play]), as sent. */
    val moments = mutableListOf<List<PlayAsk>>()

    override fun open() {
        openCount++
        isOpen = true
    }

    override fun hush() {
        onHush()
        hushCount++
        asked += "hush"
        sounding = null
        pianoSounding.clear()
    }

    override fun noteOn(frequencyHz: Double, volume: Float) {
        if (!isOpen) open()
        asked += "on"
        sounding = NoteOn(frequencyHz, volume).also { notesOn += it }
    }

    override fun glide(frequencyHz: Double, volume: Float) {
        if (!isOpen) open()
        asked += "glide"
        sounding = NoteOn(frequencyHz, volume).also { glides += it }
    }

    override fun noteOff() {
        offCount++
        asked += "off"
        sounding = null
    }

    override fun close() {
        closeCount++
        isOpen = false
        sounding = null
        pianoSounding.clear()
    }

    /** The flute's asks go to [noteOn], [glide] and [noteOff], so a test of the flute alone reads as before. */
    override fun play(asks: List<PlayAsk>, volume: Float) {
        moments += asks
        for (ask in asks) {
            when (ask) {
                is PlayAsk.FluteOn -> noteOn(NoteMath.midiToFrequency(ask.midi), volume)
                is PlayAsk.FluteGlide -> glide(NoteMath.midiToFrequency(ask.midi), volume)
                PlayAsk.FluteOff -> noteOff()
                is PlayAsk.PianoOn -> pianoSounding += ask.midi
                is PlayAsk.PianoOff -> pianoSounding -= ask.midi
            }
        }
        asks.filter { it is PlayAsk.PianoOn || it is PlayAsk.PianoOff }.takeIf { it.isNotEmpty() }?.let { pianoAsked += it }
    }

    override fun pianoOff() {
        pianoOffCount++
        pianoSounding.clear()
    }

    override fun preparePiano() {
        preparePianoCount++
    }
}

class FakeSettingsStore(
    var config: MetronomeConfig = MetronomeConfig(),
    var targetNote: Int = FluteRange.DEFAULT_TARGET,
    var tunerMode: TunerMode = TunerMode.IDENTIFY,
    var practiceNotes: Set<Int> = StaffNotes.DEFAULT_PRACTICE,
    var noteSound: Boolean = true,
    /** Whether Listen to me ticks: the bell's switch. */
    var listenTick: Boolean = true,
    /** How late this phone hears its own tick, as a run measured it; null: none has. */
    var tickLag: Double? = null,
    /** Which book is open; null: no shelf was ever stored. */
    var openBook: Int? = 0,
    var theme: ThemeChoice = ThemeChoice.SYSTEM,
    var noteProgress: NoteProgress = NoteProgress.EMPTY,
    /** The scales game's choice and each thing's sticker (since 2026-12-03; things, not keys, since 2026-12-04). */
    var scaleChoice: ScaleChoice = ScaleChoice.DEFAULT,
    var scaleProgress: ScaleProgress = ScaleProgress.EMPTY,
    /** Hold's length and the notes that keep their balloon (since 2026-11-28). */
    var holdFlown: Set<Int> = emptySet(),
    var storedTunes: StoredTunes = StoredTunes(List(Songbook.SIZE) { null }, null),
    /** A phone in use, whose first tune and tour are behind it; a test of a new install says so. */
    var empty: Boolean = false,
    var firstTune: FirstTuneState = FirstTuneState.SETTLED,
    var tourSeen: Boolean = true,
) : SettingsStore {
    override fun isEmpty() = empty
    override fun loadFirstTune() = firstTune
    override fun saveFirstTune(state: FirstTuneState) { firstTune = state }
    override fun loadTourSeen() = tourSeen
    override fun saveTourSeen() { tourSeen = true }
    override fun loadMetronomeConfig() = config
    override fun saveMetronomeConfig(config: MetronomeConfig) { this.config = config }
    override fun loadTargetNote() = targetNote
    override fun saveTargetNote(midi: Int) { targetNote = midi }
    override fun loadTunerMode() = tunerMode
    override fun saveTunerMode(mode: TunerMode) { tunerMode = mode }
    override fun loadPracticeNotes() = practiceNotes
    override fun savePracticeNotes(notes: Set<Int>) { practiceNotes = notes }
    override fun loadListenTick() = listenTick
    override fun saveListenTick(on: Boolean) { listenTick = on }
    override fun loadTickLag() = tickLag
    override fun saveTickLag(ms: Double) { tickLag = ms }
    override fun loadNoteSound() = noteSound
    override fun saveNoteSound(enabled: Boolean) { noteSound = enabled }
    override fun loadNoteProgress() = noteProgress
    override fun saveNoteProgress(progress: NoteProgress) { noteProgress = progress }
    override fun loadScaleChoice() = scaleChoice
    override fun saveScaleChoice(choice: ScaleChoice) { scaleChoice = choice }
    override fun loadScaleProgress() = scaleProgress
    override fun saveScaleProgress(progress: ScaleProgress) { scaleProgress = progress }
    override fun loadHoldFlown() = holdFlown
    override fun saveHoldFlown(notes: Set<Int>) { holdFlown = notes }
    override fun saveOpenBook(index: Int) { openBook = index }
    override fun loadOpenBook() = openBook
    override fun loadStoredTunes() = storedTunes
    override fun clearStoredTunes(books: Set<Int>, tune: Boolean, openBook: Int?) {
        storedTunes = StoredTunes(storedTunes.books.mapIndexed { i, book -> book.takeUnless { i in books } }, storedTunes.tune.takeUnless { tune })
        if (openBook != null) this.openBook = openBook
    }
    override fun loadTheme() = theme
    override fun saveTheme(choice: ThemeChoice) { theme = choice }
}

/** The shelf's books in memory: [loadScores] returns without suspending, [save] stores at once. */
class FakeBookStore(val scores: MutableList<Score> = MutableList(Songbook.SIZE) { Score() }) : BookStore {
    override suspend fun loadScores(): List<Score> = scores.toList()
    override fun save(index: Int, score: Score) { scores[index] = score }

    /** The disk is full: [saveNow] writes nothing and says so. */
    var failsNow = false
    override suspend fun saveNow(index: Int, score: Score): Boolean = !failsNow.also { if (!it) scores[index] = score }
}

class FakeClock(var now: Long = 0L) : MonotonicClock {
    override fun nowMillis(): Long = now
}

/** Remembers every call of the flute's session recorder; [onStart] and [onEnd] run first, so a test can look around at that moment. */
class FakeListenRecorder : ListenRecorder {
    val ended = mutableListOf<Map<Int, StepMark>>()
    var onStart: () -> Unit = {}
    var onEnd: () -> Unit = {}

    override fun end(marks: Map<Int, StepMark>) {
        onEnd()
        ended += marks
    }

    /** The beat run's (since 2026-11-27): its setups, the clicks told, its rows and its timing, in order. */
    val beatStarted = mutableListOf<BeatRun.Setup>()
    val clicks = mutableListOf<Pair<Int, Double?>>()
    val beatFrames = mutableListOf<BeatFrame>()
    val timings = mutableListOf<BeatRun.Timing>()
    val lags = mutableListOf<Double?>()

    override fun start(setup: BeatRun.Setup) {
        onStart()
        beatStarted += setup
    }

    override fun click(click: Int, clockMs: Double?) {
        clicks += click to clockMs
    }

    override fun frame(frame: BeatFrame) {
        beatFrames += frame
    }

    override fun timing(timing: BeatRun.Timing, lagMs: Double?) {
        timings += timing
        lags += lagMs
    }
}

/**
 * What a listening round told the recorder: each start's round (Hold's notes, a scale), the rules and the tracker's rules it
 * ran under, its seed and what was before it; every frame's state; each end.
 */
open class FakeRoundRecorder<Round, Before, Rules, State> : RoundRecorder<Round, Before, Rules, State> {
    data class Started<Round, Before, Rules>(val round: Round, val rules: Rules, val trackerRules: NoteOnsetTracker.Rules, val seed: Long?, val previous: Before?)

    val started = mutableListOf<Started<Round, Before, Rules>>()
    val frames = mutableListOf<State>()
    val ended = mutableListOf<State>()

    override fun start(round: Round, rules: Rules, trackerRules: NoteOnsetTracker.Rules, floor: Float?, seed: Long?, previous: Before?) {
        started += Started(round, rules, trackerRules, seed, previous)
    }

    override fun frame(frame: PitchFrame, result: NoteOnsetTracker.Result, sounding: Int?, floor: Float?, state: State) {
        frames += state
    }

    override fun end(state: State) {
        ended += state
    }
}

/** What a Hold round told the recorder. */
class FakeHoldRecorder : FakeRoundRecorder<Set<Int>, Int, HoldRules, HoldState>(), HoldRecorder

/** What a scales round told the recorder (since 2026-12-03). */
class FakeScaleRecorder : FakeRoundRecorder<Scale, Scale, ScaleRules, ScaleState>(), ScaleRecorder
