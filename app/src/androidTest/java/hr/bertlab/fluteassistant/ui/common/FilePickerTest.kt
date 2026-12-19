// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.content.ActivityNotFoundException
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The flute's Load drawer's 📂 (since 2026-12-11; the credits' Open a tune file from stage 2 until then) asks Android's own
 * picker for a file of any type; on a phone with no picker (the Files
 * app switched off) it does nothing, where it once closed the app (the review of 2026-11-27). A launcher that records
 * what it is asked stands in for the phone, so no picker opens during a test.
 */
@RunWith(AndroidJUnit4::class)
class FilePickerTest {

    /** The phone's picker: it takes what it is asked for, or the phone has [none]. */
    private class Picker(private val none: Boolean = false) : ActivityResultLauncher<Array<String>>() {
        val asked = mutableListOf<List<String>>()

        override val contract: ActivityResultContract<Array<String>, *> = ActivityResultContracts.OpenDocument()

        override fun launch(input: Array<String>, options: ActivityOptionsCompat?) {
            if (none) throw ActivityNotFoundException("no picker")
            asked += input.toList()
        }

        override fun unregister() = Unit
    }

    @Test
    fun it_asks_for_a_file_of_any_type() {
        val picker = Picker()
        assertTrue(picker.pickAnyFile())
        assertEquals(listOf(listOf("*/*")), picker.asked)
    }

    @Test
    fun with_no_picker_it_says_so_and_does_nothing() {
        assertFalse(Picker(none = true).pickAnyFile())
    }
}
