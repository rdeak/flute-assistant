// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.Held
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.PianoHeld
import hr.bertlab.fluteassistant.domain.edit.PianoKeys
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.edit.Sticker
import hr.bertlab.fluteassistant.domain.edit.StickerGroup
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.flute.FluteNotes
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling

/**
 * Play in progress: the step of the tune playing ([index]) and how far into it the metronome's last click fell ([at],
 * nothing from the step's start until a click inside it), which is the beat the animal stands over. Before the tune
 * Play counts in as a run does (since 2026-11-28): the animal is then on [stone] of the lead-in (the first is 0),
 * [index] is the first note's or rest's and nothing sounds yet; null once the tune plays.
 */
data class Playing(val index: Int, val at: Duration = Duration.ZERO, val stone: Int? = null)

/**
 * The screen the flute tab shows upright (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`; plan, call 1):
 * the first screen, to read the tune and start it; writing, opened by a tap on the lines; the speed panel, opened by the
 * knob. Kept in the view model so OK, a file's arrival and a tab switch can each close a screen, and so it survives a turn.
 */
enum class FluteView { FIRST, WRITING, SPEED }

/**
 * A drawer over the flute tab's screen (since 2026-12-10, plan call 1): the slot drawer, the six books' tiles, opened by the
 * tune's tab's number, since 2026-12-11 (stage 6) the Load drawer, opened by its 📂, and since 2026-12-17 the two that ask
 * before a 🗑️ erases ([ClearWhat]): the whole tune, or the piano.
 */
enum class FluteDrawer { SLOTS, LOAD, CLEAR_ALL, CLEAR_PIANO }

/**
 * What a 🗑️ of the first screen erases (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`, "Clearing"):
 * the whole tune, the flute's 🗑️ ("I want to clear everything"), or the piano, the open piano's ("I want to remove piano");
 * each asks first in its [drawer].
 */
enum class ClearWhat(val drawer: FluteDrawer) {
    ALL(FluteDrawer.CLEAR_ALL),
    PIANO(FluteDrawer.CLEAR_PIANO),
    ;

    companion object {
        /** What [drawer] asks about; null for a drawer that asks about no clear, and for none. */
        fun of(drawer: FluteDrawer?): ClearWhat? = entries.firstOrNull { it.drawer == drawer }
    }
}

/** What the Load drawer's tile picked (since 2026-12-11): the website's tunes page, or a file on the phone. */
enum class LoadPick { WEB, FILE }

/** How writing was left: ✓ OK, or the phone's Back. */
enum class WriteDone { OK, BACK }

/**
 * Immutable snapshot of everything the flute tab renders. The tab is in one of four ways at a
 * time, and each has its own part of the state: a key under a finger ([held]), the tune playing
 * back ([playing]), "Your turn" listening ([listening]), or none of them, the tune at rest.
 */
data class FluteUiState(
    /** The child's tune as the page prints it (since 2026-11-26, MusicXML's structure); saved on every change. */
    val score: Score = Score(),
    /** The key under a finger right now, a note key sounding or the rest key, its step growing; null when none. */
    val held: Held? = null,
    /** Whose notes the keys write, chosen with the instrument tabs (since stage 2 of the piano; the 🪈 | 🎹 toggle until 2026-12-11); the flute as the app starts, never stored. */
    val writing: Part = Part.FLUTE,
    /** The step playing back; null when the tune does not play. */
    val playing: Playing? = null,
    /** What "Your turn" shows while the microphone is open and the child plays the tune; null otherwise. */
    val listening: Listening? = null,
    /**
     * Goes up by one on every click while the tune plays back, and on every click of the run's tick as it is heard while
     * the flute listens on the beat (since 2026-11-27: the hop and the tick are one moment, as in Play); never reset,
     * only its changes key the animal's hop (like `MetronomeUiState.beatPulse`).
     */
    val beatPulse: Long = 0L,
    /**
     * What each step earned in the "Your turn" whose screen stands, by its index in [tune]: while it runs and on its ended
     * screen, cleared when that screen closes (since 2026-12-11: never shown at rest, in Play or in writing), by a new run
     * and by any change to the tune.
     */
    val marks: Map<Int, StepMark> = emptyMap(),
    /** The note heard in place of each step marked [StepMark.OTHER] in the last "Your turn" (`BeatRun.heardInstead`), kept with the [marks]. */
    val heardInstead: Map<Int, Int> = emptyMap(),
    /**
     * Where the animal stands in a run on the beat: the place of the last click of its tick heard (`Timetable.placeAt`),
     * never where the microphone's frames have got to; from the run's start the first stone of the lead-in, and a stone
     * on with each click of the count-in (since 2026-11-28; it hopped on the spot at the first step's head before, and
     * until that day's morning the run's own walk stood in until the first click).
     */
    val beatPlace: Place? = null,
    /**
     * The clicks before the tune's first note or rest (`Timetable.leadIn`) in the run on the beat or the Play last begun,
     * a chosen part's first step's with a part (since 2026-12-16), set as it begins and never cleared: the screens read
     * [stones], which is this only while the tune runs.
     */
    val beatLead: Int = 0,
    /**
     * Whether the tick sounds, Listen to me's and, since 2026-11-28, the count-in's before Play: the switch beside OK in
     * the speed panel (`SettingsStore.loadListenTick`).
     */
    val tick: Boolean = true,
    /**
     * The phone would not give Listen to me its tick (a call, another app holding the sound): the screen says so once, in
     * the metronome tab's own words (`MainScreen`'s snackbar, Gate 4 of 2026-11-27), then [FluteViewModel.dismissSoundBusy].
     */
    val soundBusy: Boolean = false,
    /** True after the phone said no to the microphone on this tab, while the microphone card is shown. */
    val micDenied: Boolean = false,
    /** True when that no was one the phone will not ask about again: only then does the card offer Settings. */
    val micBlocked: Boolean = false,
    /** Which of the [Songbook.SIZE] books of the shelf is open: the one [score] belongs to and every change is saved to. */
    val openBook: Int = 0,
    /** The shelf as last stored; the open entry may lag behind [score], so the shelf draws [shelf]. */
    val books: List<Book> = List(Songbook.SIZE) { Book() },
    /**
     * The ⌒ key was tapped: the next note pressed will be joined to the step before the caret (since 2026-11-16; the last
     * one until 2026-12-12).
     */
    val joinWaiting: Boolean = false,
    /** The ♯♭ key was tapped: the next note key pressed writes its letter's sharp or flat (since 2026-11-17). */
    val signWaiting: Boolean = false,
    /** The octave the letter keys write in, 1 to 4: the chosen pill (since 2026-11-18). */
    val octave: Int = 1,
    /** The step chosen on the staff for the keys to change (since 2026-11-24); null when none. Never saved. */
    val selected: Int? = null,
    /**
     * Where the flute's keys write (since 2026-12-12, `ScoreWriter.caret`), a place between steps; null at the end, so a
     * state built with only a score has its caret there ([caretAt]). Never saved.
     */
    val caret: Int? = null,
    /** The octave the letter keys write the piano in, 2 to 5 (C2–B2 to C5–B5), C3–B3 first; kept apart from the flute's [octave]. Not stored. */
    val pianoOctave: Int = PianoKeys.FIRST_OCTAVE,
    /** The piano's key under a finger, its note sounding (since stage 2 of the piano); null when none. */
    val pianoHeld: PianoHeld? = null,
    /** The piano's step chosen for the keys to change, an index into its steps; null when none. Never saved. */
    val pianoSelected: Int? = null,
    /**
     * Where the piano's keys write (since 2026-12-15, `PianoWriter.caret`, spec `2026-12-15-piano-caret-design.md`), a place
     * between its steps; null at the end, so a state built with only a score has its caret there ([pianoCaretAt]). Never saved.
     */
    val pianoCaret: Int? = null,
    /**
     * The sticker key's second face is open (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The
     * keys"): the pills show the two groups and the letter keys the group's stickers. The writer's state; never saved.
     */
    val stickersOpen: Boolean = false,
    /** The group the face shows: the one used last, kept until the app ends and never stored. */
    val stickerGroup: StickerGroup = StickerGroup.NOTE,
    /**
     * Why the last file opened with the app was not taken (since 2026-12-10; a tune from a file goes into the open slot at
     * once): its words stand where the run's do, upright in the row over the page in place of the knob and the tab (since
     * 2026-12-11), until the next tap anywhere ([FluteViewModel.dismissRefused]), another
     * tune comes or another tab is chosen. Null for none. Never saved.
     */
    val refused: Refusal? = null,
    /**
     * A file opened with the app was dealt with (placed or refused) and the frame has not shown the flute tab for it yet
     * (`MainScreen`, then [FluteViewModel.fileSeen]). Never saved.
     */
    val fileCame: Boolean = false,
    /**
     * The tune as Play plays it, while it plays one whose piano goes on past the flute's line: the flute's line with a
     * rest to the piano's end (`Performance.scoreToPlay`, since 2026-12-08); null otherwise. Never saved. The first screen's
     * page draws the same line at rest too, since 2026-12-16 ([pageScore]).
     */
    val playScore: Score? = null,
    /** The piano's step sounding in Play now (an index into its `steps`); null when Play is not in one. */
    val pianoStep: Int? = null,
    /**
     * The parts whose picture in Play was tapped asleep: Play leaves their notes out (since 2026-12-08). Until that Play ends
     * (since 2026-12-12; until another tune came before): never at rest.
     */
    val asleep: Set<Part> = emptySet(),
    /**
     * The screen shown (since 2026-12-10): the first screen as the tab opens and after OK, Play, Listen to me, a file's
     * arrival or another tab chosen; writing after a tap on the lines; the speed panel after the knob. Never stored.
     */
    val view: FluteView = FluteView.FIRST,
    /** The drawer open over the screen (since 2026-12-10): the slot drawer, or none. Never stored. */
    val drawer: FluteDrawer? = null,
    /**
     * The part of the tune the child chose on the first screen (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`),
     * a run of the flute line's steps; null for none. Play plays only it, and Listen to me listens to it alone (since
     * 2026-12-16, the spec's stage 2). Never stored: the view model moves it with the notes as writing changes the line,
     * and clears it with another slot, a file or another tab.
     */
    val chosenPart: ChosenPart? = null,
    /**
     * Whether the first screen shows the tune's piano open, its lines under the flute's (since 2026-12-17, spec
     * `2026-12-17-flute-first-screen-focus-design.md`, "The piano folded"): false, folded into the strip at the page's foot,
     * every time the screen opens (the app's start, another slot, a file, another tab); opened by the strip, folded by ▴, kept
     * through Play, Listen to me, writing and the speed panel. Never stored. It matters only while the tune has a piano.
     */
    val pianoOpen: Boolean = false,
    /**
     * The first tour may start by itself (since 2026-12-22, spec `2026-12-22-onboarding-tour-design.md`): the books are read,
     * this phone has not seen it, and no file started the app. Never stored; `SettingsStore.loadTourSeen` is.
     */
    val tourReady: Boolean = false,
) {
    /**
     * The score the flags here read and writing draws: Play's while it plays one ([playScore]), else the child's [score]. The
     * first screen's page draws [pageScore], which at rest goes on with Play's rest to the piano's end.
     */
    val shownScore: Score get() = playScore ?: score

    /**
     * The score the first screen's page draws (since 2026-12-16): Play's line while it plays one ([playScore]), and at rest,
     * with a piano ([pageHasPiano], open or folded since 2026-12-17), the line Play will play, the flute's with a rest to
     * the piano's end where the piano goes on past it (`Performance.scoreToPlay`), as the page lays the piano's lines along
     * the flute's row: until then a tune of only a piano drew them empty at rest, and an outro's notes stood at the flute's
     * end. Else the child's [score], the very instance, Listen to me's page too. The rest is never saved and the page's
     * alone: writing, the keys and every flag here read the child's line ([shownScore], [tune]). Worked out at each call:
     * the page remembers it a score ([rememberPageScore]).
     */
    fun pageScore(): Score = playScore ?: if (pageHasPiano) Performance.scoreToPlay(score) else score

    /** What sounds, in order: the shown score's line, read once per score. A step is an index into it. */
    val tune: List<LineItem> get() = shownScore.line.items

    /** The octave the keys show and write in: the chosen part's ([pianoOctave] with 🎹, else [octave]). */
    val keysOctave: Int get() = if (writing == Part.PIANO) pianoOctave else octave

    /** Where the flute's keys write: [caret], or the end of the line. */
    val caretAt: Int get() = caret?.coerceIn(0, score.line.items.size) ?: score.line.items.size

    /** Where the piano's keys write: [pianoCaret], or the end of its steps. */
    val pianoCaretAt: Int get() = pianoCaret?.coerceIn(0, score.piano.steps.size) ?: score.piano.steps.size

    /** How many steps the chosen part has: the sponge's reach. */
    internal val chosenSteps: Int get() = if (writing == Part.PIANO) score.piano.steps.size else score.line.items.size

    /** Where the chosen part's keys write: its caret, a place between its steps. */
    private val chosenCaret: Int get() = if (writing == Part.PIANO) pianoCaretAt else caretAt

    /** The step chosen on the chosen part's staff for the keys to change; null when none. */
    private val chosenStep: Int? get() = if (writing == Part.PIANO) pianoSelected else selected

    /**
     * Whether the sponge has something to take, one rule over both parts (since 2026-12-15, the piano's caret): the chosen
     * part's chosen step, the step before its caret (since 2026-12-12; off with the caret before the first step) or a ♯♭
     * waiting, which it drops (at the start too, the stage gate's review of 2026-12-13). Nothing in the part: off.
     */
    val eraseEnabled: Boolean
        get() = chosenSteps > 0 && (chosenStep != null || chosenCaret > 0 || signWaiting)

    /** Whether a step is chosen for the sponge to erase: the chosen part's. */
    val eraseChosen: Boolean get() = chosenStep != null

    /**
     * Whether the sponge erases the step before a caret that stands before the end of the chosen part (since the stage gate's
     * review of 2026-12-13, and the piano's since 2026-12-15): it then says so, and not "the last note".
     */
    val eraseBeforeCaret: Boolean get() = chosenStep == null && chosenCaret < chosenSteps

    /** Whether the tune has a piano with a note in it (since 2026-12-08). */
    val hasPiano: Boolean get() = score.piano.hasNotes

    /** Whether Play has something to play: a step of the flute's, or a piano note. */
    val canPlay: Boolean get() = !isEmpty || hasPiano

    /**
     * Whether the flute's 🗑️ stands on the first screen (since 2026-12-17): the slot holds something to erase, nothing runs
     * and no part is chosen (the part's ✕ is the clear key then, the spec's calls 6 and 13).
     */
    val showsClearAll: Boolean get() = canPlay && !isRunning && chosenPart == null

    /** Whether the piano's 🗑️ stands on the open piano's band (since 2026-12-17): as [showsClearAll], the piano open. */
    val showsClearPiano: Boolean get() = showsPiano && !isRunning && chosenPart == null

    /**
     * Whether the words that say how to choose a part ("Tap to change, hold to pick a part") stand on the first screen (since
     * 2026-12-15): the flute's line has a note, no part is chosen and nothing runs. A tune of only a piano, or of rests
     * alone, has no part to choose.
     */
    val showsPartWords: Boolean get() = chosenPart == null && !isRunning && hasNote

    /**
     * Whether the flute's line has a note (since 2026-12-16, the one owner of it): the empty slot, and rests and breaths
     * alone, have none, so no part to choose, no words that say how, and nothing for "Your turn" to check. Read on the shown
     * line, which while Play plays past the flute's end is the child's line with a rest after it ([playScore]): the same notes.
     */
    val hasNote: Boolean get() = tune.any { it is Sounding }

    /**
     * Whether the first screen's page belongs to a tune with a piano: at rest and in Play, never in Listen to me, which plays
     * the flute alone (since 2026-12-11; the user: "listen to me does not have piano, only flute is on that view", "piano would
     * make listen checks very hard"), so its screen is a flute-only tune's. The page then draws Play's line ([pageScore]),
     * the piano open ([showsPiano]) or folded ([pianoFolded]).
     */
    val pageHasPiano: Boolean get() = hasPiano && !isListening

    /**
     * Whether the page shows the piano's lines under the flute's: a tune with a piano ([pageHasPiano]) whose piano is open
     * ([pianoOpen], since 2026-12-17; before, whenever the tune had one).
     */
    val showsPiano: Boolean get() = pageHasPiano && pianoOpen

    /**
     * Whether the piano stands folded into the strip at the page's foot (since 2026-12-17): its picture, a glimpse of its
     * lines and ▾, at rest; in Play its picture is its nap key.
     */
    val pianoFolded: Boolean get() = pageHasPiano && !pianoOpen

    /**
     * Whether the ⌒ key has a note to join the next one to: the step before the caret is a note and the tune is not full,
     * or, with a step [selected], the step before it is a note; never while the key [held] is changing the chosen step
     * ([ScoreWriter.canJoin]).
     */
    val canJoin: Boolean get() = ScoreWriter.canJoin(tune, selected, caretAt, held)

    /**
     * The sticker key is on: the child's tune has a step to put a sticker on ([ScoreWriter.stickerTarget], the writer's
     * own rule, read from the score so that no way the score comes leaves it stale).
     */
    val stickerKeyOn: Boolean get() = ScoreWriter.stickerTarget(score.line.items, selected, caretAt) != null

    /** The stickers that would write nothing on the face now, gray keys: staccato, accent and tenuto on a rest. */
    val stickersOff: Set<Sticker>
        get() = if (!stickersOpen) emptySet() else Sticker.entries.filterNotTo(mutableSetOf()) { ScoreWriter.canStick(score.line.items, selected, caretAt, it) }

    /** [books] with the open entry's score replaced by [score], the tune as the child sees it now. */
    val shelf: List<Book>
        get() = books.mapIndexed { index, book -> if (index == openBook) Book(score) else book }

    /**
     * The note the run's words name, "Get ready: B4" (since 2026-11-28; "Play B4" before, which said play while
     * a note played then counted for nothing): in "Your turn" on the beat (since 2026-11-27) the first note the run listens
     * for (the part's first, with a part, since 2026-12-16: its timetable is the part's), through the count-in, while nothing
     * else has the line; in Play the first note of the part chosen (since 2026-12-15), else of the tune. (The run that
     * waited for each note asked for it until its first note was judged; that branch went with it, Task 12 of
     * 2026-11-27.) The note as written (since 2026-12-02: "Get ready: D♯5" for a file's D♯, never E♭).
     */
    val promptPitch: WrittenPitch?
        get() = if (playing != null) {
            // Play's count-in names the tune's first note too (since 2026-11-28), whatever the tune opens with; with a part
            // chosen (since 2026-12-15) its first note, never one before it, so none for a part of rests. The part is read
            // live and is the one Play began with: choosing is blocked while a tune runs, and whatever clears or moves it
            // (another slot, a file, another tab, writing) ends the run first.
            playing.stone?.let {
                val named = chosenPart?.items(tune) ?: tune
                named.firstNotNullOfOrNull { item -> (item as? Sounding)?.pitch }
            }
        } else {
            listening?.let { run -> run.index?.takeIf { run.countIn && run.advice == TunerAdvice.NONE }?.let(::pitchAt) }
        }

    private fun pitchAt(index: Int): WrittenPitch? = (tune.getOrNull(index) as? Sounding)?.pitch

    val isPlaying: Boolean get() = playing != null
    val isListening: Boolean get() = listening != null
    val isEmpty: Boolean get() = tune.isEmpty()

    /**
     * Whether the tune is running, by the phone (Play) or by the child (Your turn, its ended screen too until Stop): the keys
     * hide and the staff grows.
     */
    val isRunning: Boolean get() = isPlaying || isListening

    /** The flute, or the piano, is asleep in Play ([asleep]). */
    val fluteAsleep: Boolean get() = Part.FLUTE in asleep
    val pianoAsleep: Boolean get() = Part.PIANO in asleep

    /**
     * Whether there is a note to check: rests and breaths alone give "Your turn" nothing to do ([hasNote]), and so does a
     * [chosenPart] of rests alone (since 2026-12-16, the review of Task 9), as Listen to me listens to the part alone: its
     * button is then off, while Play still counts in to such a part and plays its silence.
     */
    val canListen: Boolean
        get() = chosenPart?.items(tune)?.any { it is Sounding } ?: hasNote

    /**
     * The letter key drawn pressed: the playing note's letter while the keys show its octave (E's for an E♭; none while
     * the pills are elsewhere), else the held key, which stays down under its finger when the octave changes. With 🎹
     * chosen at rest, the piano's held key.
     */
    val litLetter: Int?
        get() = if (pianoKeys) {
            pianoHeld?.key
        } else {
            sounding?.let { pitchAt(it.index)?.midi } // the key that writes that sound: a sound, not a spelling
                ?.let { midi -> NoteSpelling.letterOf(midi).takeIf { FluteNotes.octaveOf(midi) == octave } }
                ?: held?.key
        }

    /** Whether the rest key is drawn pressed: held, or its rest playing; with 🎹 chosen at rest, the piano's held. */
    val restLit: Boolean
        get() = if (pianoKeys) {
            pianoHeld?.isRest == true
        } else {
            held?.isRest == true || sounding?.let { tune.getOrNull(it.index) is Silence } == true
        }

    /** The keys write the piano and nothing runs: they show the piano's key under a finger. */
    private val pianoKeys: Boolean get() = writing == Part.PIANO && !isRunning

    /** Play once its tune sounds: null through its count-in, on a stone, where no step is lit and no key is down. */
    private val sounding: Playing? get() = playing?.takeIf { it.stone == null }

    /** This state with the last "Your turn"'s [marks] taken away, and the notes heard instead ([heardInstead]) with them. */
    fun withoutMarks(): FluteUiState = copy(marks = emptyMap(), heardInstead = emptyMap())

    /** Where the held key's note or rest sits in [tune]: the step with the yellow band; null at the cap, where a press is not added. */
    val heldIndex: Int? get() = held?.index

    /**
     * The step of the staff ringed in yellow: the playing step, else, while listening, the one the animal is on (since
     * Gate 2 of 2026-11-27 where the tick put it, as in Play; none while it is on a stone of the lead-in, since
     * 2026-11-28: nothing says "play" before beat one; none while the last note's sound ends or on the ended run's
     * screen), else the held key's.
     */
    val litIndex: Int? get() =
        if (playing != null) {
            sounding?.index
        } else {
            listening?.takeUnless { it.finishing || it.ended }?.let { tickPlace?.takeIf { place -> place.stone == null }?.index }
                ?: heldIndex
        }

    /**
     * The step the knob's animal stands over while the tune runs: the playing step, else, listening, where the run's tick
     * last put it ([beatPlace], the tick's place alone: the frames move no animal); null at rest.
     */
    val animalIndex: Int? get() = playing?.index ?: tickPlace?.index

    /** Whether the tab sounds or hears a note right now: the phone stays awake while it does (`KeepScreenAwake`). */
    val isBusy: Boolean get() = isPlaying || listening?.heardNow != null

    /** How far into [animalIndex]'s step the animal stands: the last click's, in Play and in Your turn; else the step's start. */
    val animalAt: Duration get() = playing?.at ?: tickPlace?.at ?: Duration.ZERO

    /** While listening (a run on the beat), the tick's place ([beatPlace]); null otherwise. */
    private val tickPlace: Place? get() = beatPlace?.takeIf { listening != null }

    /**
     * The stone of the lead-in the animal stands on (the first is 0) through the count-in, a run's or, since 2026-11-28,
     * Play's; null on the tune and while the child writes.
     */
    /** The piano's step that holds the held key's start, as [heldIndex] is the flute's (a chosen step too); null with no key held. */
    val pianoHeldIndex: Int?
        get() = pianoHeld?.start?.let { at -> score.piano.steps.indexOfFirst { it.start <= at && at < it.end }.takeIf { it >= 0 } }

    /**
     * The piano's step on the lit rectangle of its writing stage: the chosen one, else the one a held key grows (not one it writes
     * over, which is the chosen one).
     */
    val pianoLitIndex: Int? get() = pianoSelected ?: pianoHeldIndex?.takeIf { pianoHeld?.replaces == false }

    val animalStone: Int? get() = if (playing != null) playing.stone else tickPlace?.stone

    /**
     * How many stones the staff's lead-in has: [beatLead] while a run's screen stands or the tune plays (Play counts in
     * too, since 2026-11-28), so the room stays in the row after the count-in and nothing jumps; none while the child writes.
     */
    val stones: Int get() = if (listening != null || playing != null) beatLead else 0

    /** What went wrong often in the run on the beat that ended, its screen's one line ([Listening.often]); null otherwise. */
    val often: Often? get() = listening?.often

    /**
     * The run's one line while listening ([Listening.advice]; upright over the page since 2026-12-11); nothing otherwise, nor
     * on an ended run's screen, which keeps only its own one line ([often]): it stands until Stop, with no line too since
     * 2026-12-11, and the last note's words would stand there stale.
     */
    val advice: TunerAdvice get() = listening?.takeUnless { it.ended }?.advice ?: TunerAdvice.NONE
}
