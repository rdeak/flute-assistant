// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Where Android offers the app (stage 2, spec "The file's way in"): for MusicXML's two types, and for the general types
 * senders use when they do not know MusicXML only when the address ends in `.musicxml` or `.mxl`; never for an
 * arbitrary `.xml`, `.zip` or any other file.
 */
@RunWith(AndroidJUnit4::class)
class OpenWithTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun offered(address: String, type: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(address), type)
        return context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .any { it.activityInfo.packageName == context.packageName && it.activityInfo.name == MainActivity::class.java.name }
    }

    @Test
    fun the_app_is_offered_for_musicxml() {
        for (type in listOf("application/vnd.recordare.musicxml+xml", "application/vnd.recordare.musicxml")) {
            assertTrue(type, offered("content://a/b", type))
        }
        for (type in listOf("application/octet-stream", "application/xml", "text/xml", "application/zip", "application/x-zip-compressed")) {
            for (name in listOf("tune.musicxml", "tune.mxl", "c/ode.to.joy.mxl")) assertTrue("$name $type", offered("content://a/$name", type))
        }
    }

    @Test
    fun the_app_is_not_offered_for_other_files() {
        assertFalse(offered("content://a/notes.xml", "text/xml"))
        assertFalse(offered("content://a/photos.zip", "application/zip"))
        assertFalse(offered("content://a/b", "application/octet-stream"))
        assertFalse(offered("content://a/song.mid", "audio/midi"))
    }
}
