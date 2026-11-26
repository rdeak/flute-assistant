// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.fakes

import hr.bertlab.fluteassistant.audio.flute.FluteTonePlayer
import hr.bertlab.fluteassistant.audio.metronome.BeatEvent
import hr.bertlab.fluteassistant.audio.metronome.MetronomePlayer
import hr.bertlab.fluteassistant.audio.metronome.PlaybackState
import hr.bertlab.fluteassistant.audio.tuner.ReferenceTonePlayer
import hr.bertlab.fluteassistant.audio.tuner.TunerEngine
import hr.bertlab.fluteassistant.core.MonotonicClock
import hr.bertlab.fluteassistant.core.log.Logger
import hr.bertlab.fluteassistant.domain.flute.BookStore
import hr.bertlab.fluteassistant.domain.flute.ListenFrame
import hr.bertlab.fluteassistant.domain.flute.ListenRecorder
import hr.bertlab.fluteassistant.domain.flute.ListenRun
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.settings.SettingsStore
import hr.bertlab.fluteassistant.domain.settings.StoredTunes
import hr.bertlab.fluteassistant.domain.settings.ThemeChoice
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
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

    var started: MetronomeConfig? = null
    val updates = mutableListOf<MetronomeConfig>()
    var stopCount = 0
    var refuseStart = false
    var lastSession = 0L

    override fun start(config: MetronomeConfig): Long {
        if (refuseStart) return MetronomePlayer.NO_SESSION
        started = config
        playing = true
        _playback.value = PlaybackState(++lastSession, config)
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

class FakeBackgroundPlayback : BackgroundPlayback {
    var startCount = 0
    override fun start() { startCount++ }
}

class FakeTunerEngine : TunerEngine {
    val frames = MutableSharedFlow<PitchFrame>(extraBufferCapacity = 64)
    var flowOverride: Flow<PitchFrame>? = null
    var subscriptions = 0

    override fun pitchFrames(): Flow<PitchFrame> {
        subscriptions++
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
    var openCount = 0
    var closeCount = 0
    var isOpen = false

    override fun open() {
        openCount++
        isOpen = true
    }

    override fun noteOn(frequencyHz: Double, volume: Float) {
        if (!isOpen) open()
        sounding = NoteOn(frequencyHz, volume).also { notesOn += it }
    }

    override fun glide(frequencyHz: Double, volume: Float) {
        if (!isOpen) open()
        sounding = NoteOn(frequencyHz, volume).also { glides += it }
    }

    override fun noteOff() {
        offCount++
        sounding = null
    }

    override fun close() {
        closeCount++
        isOpen = false
        sounding = null
    }
}

class FakeSettingsStore(
    var config: MetronomeConfig = MetronomeConfig(),
    var targetNote: Int = FluteRange.DEFAULT_TARGET,
    var tunerMode: TunerMode = TunerMode.IDENTIFY,
    var practiceNotes: Set<Int> = StaffNotes.DEFAULT_PRACTICE,
    var noteSound: Boolean = true,
    /** Which book is open; null: no shelf was ever stored. */
    var openBook: Int? = 0,
    var theme: ThemeChoice = ThemeChoice.SYSTEM,
    var notesGame: NotesGame = NotesGame.FIND,
    var noteProgress: NoteProgress = NoteProgress.EMPTY,
    var storedTunes: StoredTunes = StoredTunes(List(Songbook.SIZE) { null }, null),
) : SettingsStore {
    override fun loadMetronomeConfig() = config
    override fun saveMetronomeConfig(config: MetronomeConfig) { this.config = config }
    override fun loadTargetNote() = targetNote
    override fun saveTargetNote(midi: Int) { targetNote = midi }
    override fun loadTunerMode() = tunerMode
    override fun saveTunerMode(mode: TunerMode) { tunerMode = mode }
    override fun loadPracticeNotes() = practiceNotes
    override fun savePracticeNotes(notes: Set<Int>) { practiceNotes = notes }
    override fun loadNoteSound() = noteSound
    override fun saveNoteSound(enabled: Boolean) { noteSound = enabled }
    override fun loadNotesGame() = notesGame
    override fun saveNotesGame(game: NotesGame) { notesGame = game }
    override fun loadNoteProgress() = noteProgress
    override fun saveNoteProgress(progress: NoteProgress) { noteProgress = progress }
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
}

class FakeClock(var now: Long = 0L) : MonotonicClock {
    override fun nowMillis(): Long = now
}

/** Records every event with its raw field values; verbose events only while [verbose] is on. */
class FakeLogger(var verbose: Boolean = false) : Logger {
    data class Event(val level: Char, val tag: String, val event: String, val fields: Map<String, Any?>, val error: Throwable? = null) {
        operator fun get(key: String): Any? = fields[key]
    }

    val events = mutableListOf<Event>()

    fun events(name: String): List<Event> = events.filter { it.event == name }

    override fun isVerbose(tag: String): Boolean = verbose
    override fun v(tag: String, event: String, vararg fields: Pair<String, Any?>) {
        if (verbose) events += Event('v', tag, event, mapOf(*fields))
    }
    override fun d(tag: String, event: String, vararg fields: Pair<String, Any?>) { events += Event('d', tag, event, mapOf(*fields)) }
    override fun i(tag: String, event: String, vararg fields: Pair<String, Any?>) { events += Event('i', tag, event, mapOf(*fields)) }
    override fun w(tag: String, event: String, vararg fields: Pair<String, Any?>, error: Throwable?) {
        events += Event('w', tag, event, mapOf(*fields), error)
    }
    override fun e(tag: String, event: String, vararg fields: Pair<String, Any?>, error: Throwable?) {
        events += Event('e', tag, event, mapOf(*fields), error)
    }
}

/** Remembers every call of the flute's session recorder; [onStart] and [onEnd] run first, so a test can look around at that moment. */
class FakeListenRecorder : ListenRecorder {
    val started = mutableListOf<ListenRun.Setup>()
    val frames = mutableListOf<ListenFrame>()
    val ended = mutableListOf<Map<Int, StepMark>>()
    var onStart: () -> Unit = {}
    var onEnd: () -> Unit = {}

    override fun start(setup: ListenRun.Setup) {
        onStart()
        started += setup
    }

    override fun frame(frame: ListenFrame) {
        frames += frame
    }

    override fun end(marks: Map<Int, StepMark>) {
        onEnd()
        ended += marks
    }
}
