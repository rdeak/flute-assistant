// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.di

import android.content.Context
import android.os.SystemClock
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import hr.bertlab.fluteassistant.audio.flute.AudioTrackFluteTonePlayer
import hr.bertlab.fluteassistant.audio.flute.FluteSamples
import hr.bertlab.fluteassistant.audio.flute.FluteTonePlayer
import hr.bertlab.fluteassistant.audio.flute.PianoSamples
import hr.bertlab.fluteassistant.audio.AndroidOutputRoute
import hr.bertlab.fluteassistant.audio.OutputRoute
import hr.bertlab.fluteassistant.audio.metronome.AudioTrackMetronomePlayer
import hr.bertlab.fluteassistant.audio.metronome.MetronomePlayer
import hr.bertlab.fluteassistant.audio.tuner.AudioRecordTunerEngine
import hr.bertlab.fluteassistant.audio.tuner.AudioTrackReferenceTonePlayer
import hr.bertlab.fluteassistant.audio.tuner.ReferenceTonePlayer
import hr.bertlab.fluteassistant.audio.tuner.TunerEngine
import hr.bertlab.fluteassistant.core.MonotonicClock
import hr.bertlab.fluteassistant.data.books.FileBookStore
import hr.bertlab.fluteassistant.data.install.PackageInstallAge
import hr.bertlab.fluteassistant.data.settings.SharedPreferencesSettingsStore
import hr.bertlab.fluteassistant.domain.flute.BookStore
import hr.bertlab.fluteassistant.domain.flute.InstallAge
import hr.bertlab.fluteassistant.domain.flute.TuneInbox
import hr.bertlab.fluteassistant.domain.settings.MetronomeSettings
import hr.bertlab.fluteassistant.domain.settings.SettingsStore
import hr.bertlab.fluteassistant.playback.BackgroundPlayback
import hr.bertlab.fluteassistant.playback.ForegroundServiceBackgroundPlayback
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import javax.inject.Singleton
import kotlin.time.TimeSource

/**
 * Everything both build types bind the same way: the audio engines, the settings and the
 * background playback. The engines and the store are app-wide singletons, which each class says
 * itself (`@Singleton`). The logger and the session recorder differ by build type and are in
 * `SessionModule` (`src/debug` and `src/release`).
 */
@Suppress("unused") // Hilt calls the bindings
@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    abstract fun bindMetronomePlayer(impl: AudioTrackMetronomePlayer): MetronomePlayer

    @Binds
    abstract fun bindOutputRoute(impl: AndroidOutputRoute): OutputRoute

    @Binds
    abstract fun bindTunerEngine(impl: AudioRecordTunerEngine): TunerEngine

    @Binds
    abstract fun bindReferenceTonePlayer(impl: AudioTrackReferenceTonePlayer): ReferenceTonePlayer

    @Binds
    abstract fun bindFluteTonePlayer(impl: AudioTrackFluteTonePlayer): FluteTonePlayer

    @Binds
    abstract fun bindSettingsStore(impl: SharedPreferencesSettingsStore): SettingsStore

    @Binds
    abstract fun bindBookStore(impl: FileBookStore): BookStore

    @Binds
    abstract fun bindInstallAge(impl: PackageInstallAge): InstallAge

    @Binds
    abstract fun bindBackgroundPlayback(impl: ForegroundServiceBackgroundPlayback): BackgroundPlayback

    companion object {
        /** Where the shelf's books are kept: `files/books`, which the backup rules take whole. */
        @Provides
        @BooksDir
        fun provideBooksDir(@ApplicationContext context: Context): File = File(context.filesDir, "books")

        @Provides
        @IoDispatcher
        fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

        /** One for the whole app, never canceled: a save started there is finished whatever the screen does. */
        @Provides
        @Singleton
        @ApplicationScope
        fun provideApplicationScope(@IoDispatcher io: CoroutineDispatcher): CoroutineScope = CoroutineScope(SupervisorJob() + io)

        @Provides
        fun provideMonotonicClock(): MonotonicClock = MonotonicClock { SystemClock.elapsedRealtime() }

        /** Play's clock (since 2026-12-08): the system's monotonic time, a test's scheduler in the tests. */
        @Provides
        fun providePlayClock(): TimeSource.WithComparableMarks = TimeSource.Monotonic

        /** The flute's voice (`assets/flute`): one for the whole app, so each note is read once. */
        @Provides
        @Singleton
        fun provideFluteSamples(@ApplicationContext context: Context): FluteSamples =
            FluteSamples { name -> context.assets.open("${FluteSamples.FOLDER}/$name") }

        /** The piano's voice (`assets/piano`, since 2026-12-08): one for the whole app, read once, as a tune with one comes. */
        @Provides
        @Singleton
        fun providePianoSamples(@ApplicationContext context: Context): PianoSamples =
            PianoSamples { name -> context.assets.open("${PianoSamples.FOLDER}/$name") }

        /** One for the whole app: both tabs that use the tempo and the beat share it. */
        @Provides
        @Singleton
        fun provideMetronomeSettings(store: SettingsStore): MetronomeSettings = MetronomeSettings(store)

        /** What came in from outside, until the flute takes it into the open slot: one for the whole app (since stage 2). */
        @Provides
        @Singleton
        fun provideTuneInbox(): TuneInbox = TuneInbox()
    }
}
