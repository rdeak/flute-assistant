// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.audio.tuner.AudioTrackReferenceTonePlayer
import hr.bertlab.fluteassistant.core.log.Logger
import hr.bertlab.fluteassistant.di.AppModule
import hr.bertlab.fluteassistant.ui.common.needsDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs

/**
 * The flute's voice as the app gets it (`AppModule.provideFluteSamples`, the app's assets), where the JVM tests read
 * the files from the source folder: every note and its steady note are packaged and read, the soundfont's licence is
 * beside them, and the tuner's note plays from them.
 */
@RunWith(AndroidJUnit4::class)
class FluteSamplesPackagedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun everyNoteIsInTheAppAndReads() {
        val samples = AppModule.provideFluteSamples(context)
        samples.loadAll()
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val note = samples.note(midi)
            assertTrue("$midi plays from ${note.midi}, which plays ${note.plays}", midi in note.plays && abs(note.midi - midi) <= 1)
            // And its steady note, the tuner's: a file of its own beside the note's.
            val steady = samples.steadyNote(midi)
            assertTrue("$midi: its steady note is of ${steady.midi}", steady.isSteady && steady.midi == note.midi)
        }
    }

    /** MIT asks for its notice in every copy, and the soundfont for its acknowledgements: a WAV carries no text, so the app does. */
    @Test
    fun theSoundfontsLicenceIsInTheApp() {
        val text = context.assets.open("${FluteSamples.FOLDER}/LICENSE.txt").bufferedReader().use { it.readText() }
        for (words in listOf("Permission is hereby granted", "Frank Wen", "Michael Cowgill", "S. Christian Collins", "MuseScore_General")) {
            assertTrue("\"$words\" is in the licence text", words in text)
        }
    }

    /**
     * On a device only (a real output thread and track): a note opens the stream, plays from the app's files, is
     * hushed, and the stream closes itself, with no error on the way.
     */
    @Test
    fun theTunersNotePlaysFromThem() {
        needsDevice()
        val logged = Logged()
        val player = AudioTrackReferenceTonePlayer(logged, AppModule.provideFluteSamples(context))
        player.play(frequencyHz = 493.88, durationMs = 300, volume = 0.8f)
        Thread.sleep(600) // the note, and some of its room
        player.stop()
        val until = System.currentTimeMillis() + 10_000
        while ("reference.track_closed" !in logged.events && System.currentTimeMillis() < until) Thread.sleep(50)
        assertEquals(listOf("reference.track_open", "reference.track_closed"), logged.events.toList())
    }

    /** The events logged, in order, by whichever thread: the stream logs from its own. */
    private class Logged : Logger {
        val events = CopyOnWriteArrayList<String>()
        override fun isVerbose(tag: String) = false
        override fun v(tag: String, event: String, vararg fields: Pair<String, Any?>) = Unit
        override fun d(tag: String, event: String, vararg fields: Pair<String, Any?>) { events += event }
        override fun i(tag: String, event: String, vararg fields: Pair<String, Any?>) { events += event }
        override fun w(tag: String, event: String, vararg fields: Pair<String, Any?>, error: Throwable?) {
            events += "$event ${fields.joinToString(" ") { "${it.first}=${it.second}" }}"
        }
        override fun e(tag: String, event: String, vararg fields: Pair<String, Any?>, error: Throwable?) {
            events += "$event ${fields.joinToString(" ") { "${it.first}=${it.second}" }}"
        }
    }
}
