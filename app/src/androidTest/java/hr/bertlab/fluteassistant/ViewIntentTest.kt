// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Which start of [MainActivity] reads a file (stage 2, spec "The file's way in"; the final review, C1): a "view" of a
 * file, once. An activity brought back with its state (the language switch), or a task picked from Recents after the
 * activity was gone (Android starts the task's first intent again, marked as from history: after a reboot, an update,
 * or Back on Android 7 to 11), reads nothing again, so no tune comes back the next day.
 */
@RunWith(AndroidJUnit4::class)
class ViewIntentTest {
    private val address = Uri.parse("content://downloads/tune.musicxml")
    private fun view() = Intent(Intent.ACTION_VIEW).setDataAndType(address, "application/vnd.recordare.musicxml+xml")

    @Test
    fun a_view_of_a_file_is_read() =
        assertEquals(ViewIntent.File(address, "application/vnd.recordare.musicxml+xml"), ViewIntent.fileOf(view(), restored = false))

    @Test
    fun an_activity_brought_back_with_its_state_reads_nothing() = assertNull(ViewIntent.fileOf(view(), restored = true))

    @Test
    fun a_task_picked_from_recents_reads_nothing() =
        assertNull(ViewIntent.fileOf(view().addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY), restored = false))

    @Test
    fun anything_but_a_view_of_an_address_reads_nothing() {
        assertNull(ViewIntent.fileOf(Intent(Intent.ACTION_MAIN), restored = false))
        assertNull(ViewIntent.fileOf(Intent(Intent.ACTION_VIEW), restored = false))
        assertNull(ViewIntent.fileOf(null, restored = false))
    }
}
