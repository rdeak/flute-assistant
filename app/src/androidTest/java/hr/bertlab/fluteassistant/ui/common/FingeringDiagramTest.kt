// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.tuner.FluteKey
import hr.bertlab.fluteassistant.ui.theme.DarkFluteColors
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
import hr.bertlab.fluteassistant.ui.theme.NoteLetterColors
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The fingering chart, the teacher's way (spec `2026-11-25-fingering-chart-teachers-way-design.md`). */
@RunWith(AndroidJUnit4::class)
class FingeringDiagramTest {

    @get:Rule
    val compose = createComposeRule()

    /** The picture for [midi], 340 dp wide, in the note's own colour as every caller but the tuner draws it, by day or [dark]. */
    private fun show(midi: Int?, dark: Boolean = false) {
        compose.setContent {
            // Inside LocaleProvider, which wraps its content in the app's theme as the system has it.
            LocaleProvider(Locale.ENGLISH) {
                FluteAssistantTheme(darkTheme = dark) {
                    FingeringDiagram(midi, Modifier.width(340.dp).testTag("diagram"))
                }
            }
        }
    }

    /** The colour at the centre of [key]'s box, read off a capture of the 340 dp wide picture. */
    private fun colourAt(key: FluteKey): Color = FingeringGeometry.KEYS.getValue(key).let { colourAt(it.x, it.y) }

    /** The colour at ([x], [y]) in the picture's design units. */
    private fun colourAt(x: Float, y: Float): Color {
        val pixels = compose.onNodeWithTag("diagram").captureToImage().toPixelMap()
        val scale = pixels.width / FingeringGeometry.WIDTH
        return pixels[(x * scale).toInt(), (y * scale).toInt()]
    }

    private fun assertColour(expected: Color, actual: Color) = assertTrue("expected $expected, was $actual", actual.isNear(expected))

    @Test
    fun a_note_is_named_for_a_screen_reader() {
        show(69)
        compose.onNodeWithContentDescription("Fingering for A4").assertExists()
    }

    @Test
    fun with_no_note_every_key_is_open_and_nothing_is_said() {
        show(null)
        compose.onNodeWithContentDescription("Fingering", substring = true).assertDoesNotExist()
    }

    @Test
    fun the_picture_is_56_tall_at_340_wide() {
        show(69)
        val bounds = compose.onNodeWithTag("diagram").getUnclippedBoundsInRoot()
        assertEquals(340f, bounds.width.value, 0.5f)
        assertEquals(56f, bounds.height.value, 0.5f)
    }

    @Test
    fun a_pressed_key_is_in_the_notes_colour_and_an_open_one_is_not() {
        needsDevice()
        show(69)
        assertColour(NoteLetterColors[5], colourAt(FluteKey.L1))
        assertColour(LightFluteColors.raised, colourAt(FluteKey.R1))
        assertColour(LightFluteColors.raised, colourAt(FluteKey.D_TRILL))
    }

    @Test
    fun the_trill_key_is_pressed_for_b_flat_6() {
        needsDevice()
        show(94)
        assertColour(NoteLetterColors[6], colourAt(FluteKey.D_TRILL))
        assertColour(LightFluteColors.raised, colourAt(FluteKey.L1))
    }

    /** B4 presses the thumb's B half; the B flat half, never pressed, stays open beside it. */
    @Test
    fun the_thumb_key_is_one_oval_cut_in_two() {
        needsDevice()
        show(71)
        assertColour(NoteLetterColors[6], colourAt(FluteKey.THUMB))
        assertColour(LightFluteColors.raised, colourAt(FluteKey.THUMB_B_FLAT))
        // The edge the halves share is the pressed B's ink: B is drawn after B flat.
        assertColour(LightFluteColors.outline, colourAt(30f, 46f))
    }

    /** B flat 6 (thumb, R1, the D trill key) at night: the pressed tick and half in the note's colour, the open keys raised. */
    @Test
    fun at_night_the_keys_keep_their_colours() {
        needsDevice()
        show(94, dark = true)
        assertColour(NoteLetterColors[6], colourAt(FluteKey.D_TRILL))
        assertColour(NoteLetterColors[6], colourAt(FluteKey.THUMB))
        assertColour(DarkFluteColors.raised, colourAt(FluteKey.L1))
        assertColour(DarkFluteColors.raised, colourAt(FluteKey.THUMB_B_FLAT))
    }

    /** As on the teacher's sheet: nothing between the first two finger keys on their row. */
    @Test
    fun there_is_no_tube_between_the_keys() {
        needsDevice()
        show(69)
        val between = colourAt(52f, FingeringGeometry.ROW_Y)
        assertTrue("the tube's colour at $between", !between.isNear(LightFluteColors.track))
    }
}
