// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.audio.flute.AudioTrackFluteTonePlayer
import hr.bertlab.fluteassistant.audio.flute.FluteSamples
import hr.bertlab.fluteassistant.core.log.AndroidLogger
import hr.bertlab.fluteassistant.di.AppModule
import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.ReadingTracker
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.tuner.TunerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * The app's tones against the app's own tuner, on one phone: every note of the flute played through the speaker by the
 * player the tuner and the notes game are given, while the tuner's engine listens on the microphone and its reading
 * tracker says which note it would show. A phone's speaker carries little of a low note's lowest tone, so there the
 * tuner knows the note by its overtones: this is the check that it still knows every one, and that a note's room,
 * ringing on after it, is not read as another note while the tuner may listen (the user's phone, 2026-12-01: "when I
 * played e1 tuner complaines it e2": the tuner had begun to listen again while e1's room still rang, and read the tail
 * an octave up).
 *
 * On a phone only, in a quiet room with its media volume up, and only when asked for: its three tests play for
 * eight minutes in all (name one with `#` after the class).
 * Gradle's connected test task uninstalls the app when it finishes, and with it a child's tunes: on a phone that is
 * used, install the two APKs and run it by hand instead:
 *
 * ```sh
 * ./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
 * adb -s <phone> install -r app/build/outputs/apk/debug/app-debug.apk
 * adb -s <phone> install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
 * adb -s <phone> shell am instrument -w -e tonesAgainstTuner true \
 *     -e class hr.bertlab.fluteassistant.audio.tuner.TonesAgainstTunerTest \
 *     hr.bertlab.fluteassistant.test/androidx.test.runner.AndroidJUnitRunner
 * ```
 *
 * Each note's line is printed as it is heard (`am instrument` shows them) and logged as `check.tone` under `FA.Tuner`.
 */
@RunWith(AndroidJUnit4::class)
class TonesAgainstTunerTest {

    /** What the tuner made of one stretch of frames: how many it would show, and as which notes. */
    private class Heard(frames: List<PitchFrame>) {
        val shown: Map<Int, Int>
        val frames = frames.size
        val level = if (frames.isEmpty()) 0.0 else frames.map { it.level.toDouble() }.average()

        init {
            val tracker = ReadingTracker()
            val notes = sortedMapOf<Int, Int>()
            for (frame in frames) {
                if (tracker.onFrame(frame) == FrameDecision.SHOWN) tracker.reading?.let { notes[it.midi] = (notes[it.midi] ?: 0) + 1 }
            }
            shown = notes
        }

        override fun toString() = "shown=${shown.values.sum()}/$frames as=${shown.entries.joinToString(",") { "${it.key}x${it.value}" }.ifEmpty { "none" }} " +
            "level=%.3f".format(Locale.ROOT, level)
    }

    /** The last frame of [frames] (each with its ms since the note was asked for) that the tuner would show, listening from [fromMs] on; null for none. */
    private fun lastShownMs(frames: List<Pair<Long, PitchFrame>>, fromMs: Long): Long? {
        val tracker = ReadingTracker()
        var last: Long? = null
        for ((ms, frame) in frames) if (ms >= fromMs && tracker.onFrame(frame) == FrameDecision.SHOWN) last = ms
        return last
    }

    /**
     * Runs [check] in front (as the tuner's tab is: a phone gives the microphone only to the app that shows) with the
     * tuner's engine listening: [check] gets the frames as they come, each with when it came, and says what was wrong.
     */
    private fun listening(check: suspend (frames: ConcurrentLinkedQueue<Pair<Long, PitchFrame>>, say: (String) -> Unit) -> List<String>) = runBlocking {
        needsDevice()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue("asked for with -e tonesAgainstTuner true", InstrumentationRegistry.getArguments().getString("tonesAgainstTuner") == "true")
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        val wrong = ActivityScenario.launch(ComponentActivity::class.java).use {
            val frames = ConcurrentLinkedQueue<Pair<Long, PitchFrame>>()
            val engine = AudioRecordTunerEngine(context, logger, AudioTap.None)
            val listening = launch(Dispatchers.Default) { engine.pitchFrames().collect { frames += System.nanoTime() to it } }
            withTimeout(10.seconds) { while (frames.size < 20) delay(20.milliseconds) } // the microphone is open and its first second is past
            val found = check(frames) { line ->
                logger.i("FA.Tuner", "check.tone", "line" to line)
                instrumentation.sendStatus(0, Bundle().apply { putString("stream", "\n$line") })
            }
            listening.cancel()
            found
        }
        assertTrue("on this phone:\n" + wrong.joinToString("\n"), wrong.isEmpty())
    }

    private val logger = AndroidLogger(debuggable = true)
    private val samples by lazy { AppModule.provideFluteSamples(InstrumentationRegistry.getInstrumentation().targetContext) }

    /** The frames since [since], each with its ms since then. */
    private fun ConcurrentLinkedQueue<Pair<Long, PitchFrame>>.since(since: Long) = map { (it.first - since) / 1_000_000 to it.second }

    /** The tuner's notes and the notes game's, as their player plays them: while one sounds, the tuner shows that note and no other. */
    @Test
    fun theTunerHearsEveryToneAsItsOwnNote() = listening { frames, say ->
        val player = AudioTrackReferenceTonePlayer(logger, samples)
        val wrong = mutableListOf<String>()
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            frames.clear()
            val played = System.nanoTime()
            player.play(NoteMath.midiToFrequency(midi), NOTE_MS, TONE_VOLUME)
            delay((NOTE_MS + ROOM_MS.last).milliseconds)
            val heard = frames.since(played)
            val during = Heard(heard.filter { it.first in DURING_MS }.map { it.second })
            val room = Heard(heard.filter { it.first in ROOM_MS }.map { it.second })
            val line = "midi=$midi during: $during | its room, were it listened to: $room"
            say(line)
            if (during.shown.keys != setOf(midi) || during.shown.values.sum() < LEAST_SHOWN) wrong += line
            player.stop()
            delay(QUIET_MS.milliseconds)
        }
        wrong
    }

    /**
     * What the tuner does with its own note (`TunerViewModel.playTargetNote`): the note for its length, a hush, and
     * the microphone listened to again `REFERENCE_QUIET_MS` later. From then on the tuner must show nothing: what it
     * showed would be the speaker, taken for the child.
     */
    @Test
    fun theTunerHearsNothingOfItsOwnNoteOnceItListensAgain() = listening { frames, say ->
        val player = AudioTrackReferenceTonePlayer(logger, samples)
        val wrong = mutableListOf<String>()
        val toneMs = TunerViewModel.REFERENCE_TONE_MS.toLong()
        val listensAt = toneMs + TunerViewModel.REFERENCE_QUIET_MS
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            frames.clear()
            val played = System.nanoTime()
            player.play(NoteMath.midiToFrequency(midi), TunerViewModel.REFERENCE_TONE_MS, TONE_VOLUME)
            delay(toneMs.milliseconds)
            player.stop()
            delay((TunerViewModel.REFERENCE_QUIET_MS + LISTENS_MS).milliseconds)
            val heard = frames.since(played)
            val once = Heard(heard.filter { it.first >= listensAt }.map { it.second })
            // Had the tuner listened all along: how long after the hush it would still have shown the note.
            val still = lastShownMs(heard, toneMs - 500)?.let { it - toneMs }
            val line = "midi=$midi once it listens again: $once | listened to throughout, shown until ${still ?: "never"} ms after the hush"
            say(line)
            if (once.shown.isNotEmpty()) wrong += line
        }
        wrong
    }

    /** The flute's own notes, as its keys play them, wavering as its flutist played them: while one sounds, the tuner shows no other note. */
    @Test
    fun theTunerHearsEveryKeyOfTheFluteAsItsOwnNote() = listening { frames, say ->
        val player = AudioTrackFluteTonePlayer(logger, samples, AppModule.providePianoSamples(InstrumentationRegistry.getInstrumentation().targetContext))
        player.open()
        val wrong = mutableListOf<String>()
        try {
            delay(QUIET_MS.milliseconds)
            for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
                frames.clear()
                val played = System.nanoTime()
                player.noteOn(NoteMath.midiToFrequency(midi), TONE_VOLUME)
                delay(NOTE_MS.milliseconds)
                val during = Heard(frames.since(played).filter { it.first in DURING_MS }.map { it.second })
                val line = "key midi=$midi during: $during"
                say(line)
                if (during.shown.keys != setOf(midi) || during.shown.values.sum() < LEAST_SHOWN_OF_A_KEY) wrong += line
                player.hush()
                delay(QUIET_MS.milliseconds)
            }
        } finally {
            player.close()
        }
        wrong
    }

    private companion object {
        /** Each note's length: past where a steady note has crossed into its steady part, and long enough for twenty frames of it. */
        const val NOTE_MS = 1500

        /** The frames taken as the note itself, in ms from when it was asked for: the sound is some 0.2 s behind, and a frame is 85 ms of it. */
        val DURING_MS = 600L..1500L

        /** The frames taken as its room, after the note has gone down its release. */
        val ROOM_MS = 2000L..3200L

        /** How long the tuner is listened to after it listens again. */
        const val LISTENS_MS = 1500L

        /** A key's note wavers, and the tuner shows a note only while it is steady: fewer of its frames. */
        const val LEAST_SHOWN_OF_A_KEY = 5

        /** Of the 21 frames of a note, the fewest the tuner must show (its smoothing takes the first few). */
        const val LEAST_SHOWN = 12

        /** After a hush, before the next note: the fade, the output's delay and the microphone's window. */
        const val QUIET_MS = 600L
    }
}
