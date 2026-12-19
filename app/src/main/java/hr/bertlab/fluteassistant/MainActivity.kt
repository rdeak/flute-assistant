// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant

import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableIntStateOf
import dagger.hilt.android.AndroidEntryPoint
import hr.bertlab.fluteassistant.data.musicxml.FileOpener
import hr.bertlab.fluteassistant.ui.MainScreen
import hr.bertlab.fluteassistant.ui.common.pickAnyFile
import javax.inject.Inject

/**
 * Single-activity host. All navigation and state live in Compose and the ViewModels.
 *
 * An [AppCompatActivity] only so that the in-app language switch
 * ([androidx.appcompat.app.AppCompatDelegate.setApplicationLocales]) works below Android 13;
 * the activity is re-created when the language changes and the ViewModels survive that.
 *
 * A turn does not re-create it (`configChanges` in the manifest), so a playing tune keeps going.
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    /** Goes up on every touch, key and return to the front: the screen stays on for five minutes after the last (`KeepScreenAwake`). */
    private val interactions = mutableIntStateOf(0)

    /** Reads a file Android hands the app and offers it to the flute, which puts it into the open slot (since stage 2; the shelf until 2026-12-10). */
    @Inject
    lateinit var fileOpener: FileOpener

    /**
     * Android's own file picker, for the flute's Load drawer's 📂 (since 2026-12-11; the credits' Open a tune file from stage
     * 2's last gate until then, so it is handed to the flute through `MainScreen`): every type is offered, as
     * a phone may label a MusicXML file anything, and the check says what is not a tune. The chosen file goes the way a
     * file opened with the app goes; its label is asked of its provider there, off this thread ([FileOpener.openPicked]).
     * Opened through [pickAnyFile]: on a phone with no picker the tile does nothing.
     */
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let(fileOpener::openPicked)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A file opened with the app starts it with a "view" (`singleTask`: or reaches it in onNewIntent). Read once: an
        // activity re-created (the language switch, a process brought back) or a task picked from Recents opens nothing
        // again (`ViewIntent`).
        open(ViewIntent.fileOf(intent, restored = savedInstanceState != null))
        // Everything the app plays (clicks, the reference note, the game's note) is media, so
        // the volume keys must adjust the media stream even while nothing is sounding; without
        // this they adjust the ringer and seem to do nothing to the app.
        volumeControlStream = AudioManager.STREAM_MUSIC
        // The bars' icons are set again from the app's own theme once it is known (`SystemBarsFollowTheme`).
        enableEdgeToEdge()
        setContent {
            MainScreen(interactions = interactions, onOpenFile = { picker.pickAnyFile() })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        open(ViewIntent.fileOf(intent, restored = false))
    }

    /** Hands a "view"'s address over to be read; the activity itself reads nothing. */
    private fun open(file: ViewIntent.File?) {
        file?.let { fileOpener.open(it.uri, it.type) }
    }

    /**
     * Put away (Home, another app, a re-creation): a file still being read offers nothing and a tune the flute has not yet
     * taken is let go, so no tune comes in for the next person to open the app (the final review, M1).
     */
    override fun onStop() {
        super.onStop()
        fileOpener.forget()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        interactions.intValue++
    }

    override fun onResume() {
        super.onResume()
        interactions.intValue++
    }
}
