// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.audio.tuner.AudioTrackReferenceTonePlayer
import hr.bertlab.fluteassistant.di.AppModule
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.ui.common.needsDevice
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * The recorded flute as the app gets it (`AppModule.provideFluteSamples`, the app's assets), where the JVM tests read
 * the files from the source folder: every note is packaged and reads, and the tuner's note plays from it.
 */
@RunWith(AndroidJUnit4::class)
class FluteSamplesPackagedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun everyNoteIsInTheAppAndReads() {
        val samples = AppModule.provideFluteSamples(context)
        samples.loadAll()
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            assertTrue("$midi plays from ${samples.note(midi).midi}", abs(samples.note(midi).midi - midi) <= 3)
        }
    }

    /** On a device only: Robolectric's static track takes no data (`write_failed`), after the note has rendered. */
    @Test
    fun theTunersNotePlaysFromThem() {
        needsDevice()
        val logger = FakeLogger()
        val player = AudioTrackReferenceTonePlayer(logger, AppModule.provideFluteSamples(context))
        player.play(frequencyHz = 493.88, durationMs = 300, volume = 0.8f)
        player.stop()
        assertTrue(logger.lines.joinToString(), logger.events("reference.error").isEmpty())
    }
}
