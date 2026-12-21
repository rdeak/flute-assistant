// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Sticker
import hr.bertlab.fluteassistant.domain.edit.StickerGroup
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.isNear
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.theme.Sun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.abs

/**
 * The sticker key and its second face on the flute's keys (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The
 * keys"; plan Task 7): where it stands, what each key says, an off sticker, sizes at twice the text and the down look.
 */
@RunWith(AndroidJUnit4::class)
class StickerKeysTest {
    @get:Rule
    val compose = createComposeRule()

    private val open = mutableStateOf(false)
    private val group = mutableStateOf(StickerGroup.NOTE)
    private val off = mutableStateOf(emptySet<Sticker>())
    private val signWaiting = mutableStateOf(false)
    private val fontScale = mutableFloatStateOf(1f)
    private val events = mutableListOf<String>()
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    /** The keys at their least upright on a 412 dp row, as the writing screen sizes them where it scrolls. */
    private val upright = WritingKeysGeometry.of(WritingKeysGeometry.leastHeight, 412f, zoom = 1f)

    private fun show(locale: Locale = Locale.ENGLISH, piano: Boolean = false, sizes: WritingKeysGeometry.Sizes = upright) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale.floatValue)) {
                LocaleProvider(locale) {
                    Box(Modifier.requiredSize(412.dp, 420.dp)) {
                        FluteKeys(
                            octave = 1,
                            signWaiting = signWaiting.value,
                            litLetter = null,
                            restLit = false,
                            eraseEnabled = true,
                            eraseChosen = false,
                            eraseBeforeCaret = false,
                            joinWaiting = false,
                            joinEnabled = true,
                            actions = FluteActions(
                                onStickers = { events += "key" },
                                onStickerGroup = { events += "group ${it.name}" },
                                onSticker = { events += "sticker ${it.name}" },
                            ),
                            sizes = sizes,
                            piano = piano,
                            stickersOpen = open.value,
                            stickerGroup = group.value,
                            stickerKeyOn = true,
                            stickersOff = off.value,
                        )
                    }
                }
            }
        }
    }

    private fun bounds(label: String): DpRect = compose.onNodeWithContentDescription(label).getUnclippedBoundsInRoot()

    private fun string(id: Int, vararg args: Any): String = context.getString(id, *args)

    private val letters = listOf("C4", "D4", "E4", "F4", "G4", "A4", "B4")
    private val pills get() = listOf("4", "5", "6", "7").map { string(R.string.flute_octave, it) }
    private val tools get() = listOf(R.string.flute_sign, R.string.flute_join, R.string.flute_stickers, R.string.flute_rest, R.string.flute_breath, R.string.flute_erase).map { string(it) }

    /**
     * Since stage 4 of the redesign (2026-12-11) the sticker key ends the first group of tools, ♯♭ ⌒ and it, a key's gap after
     * ⌒ and a group's gap (at least 16) before 💤; it stood in the letters' third column, under E, until then.
     */
    private fun assertStickerKeyEndsTheFirstGroup(closed: Map<String, DpRect>) {
        val key = closed.getValue(string(R.string.flute_stickers))
        assertTrue("a key's gap after ⌒", abs((key.left - closed.getValue(string(R.string.flute_join)).right - 6.dp).value) <= 0.5f)
        val toRest = closed.getValue(string(R.string.flute_rest)).left - key.right
        assertTrue("a group's gap before 💤, was $toRest", toRest >= 15.5.dp)
    }

    @Test
    fun the_sticker_key_ends_the_first_group_and_the_second_face_moves_no_key() = assertTheSecondFaceMovesNoKey(upright)

    /** The same on the keys an A55 gives them (its 651 dp tab: letters about 127), where the letters are not the tools' 58. */
    @Test
    fun on_an_a55s_keys_the_second_face_moves_no_key() =
        assertTheSecondFaceMovesNoKey(WritingKeysGeometry.of(WritingKeysGeometry.keysRoom(651f), 372f, zoom = 1f))

    private fun assertTheSecondFaceMovesNoKey(sizes: WritingKeysGeometry.Sizes) {
        show(sizes = sizes)
        val closed = (letters + pills + tools).associateWith(::bounds)
        assertStickerKeyEndsTheFirstGroup(closed)
        open.value = true
        compose.waitForIdle()
        for (tool in tools) assertEquals(tool, closed.getValue(tool), bounds(tool))
        val note = listOf(R.string.flute_sticker_staccato, R.string.flute_sticker_accent, R.string.flute_sticker_tenuto, R.string.flute_sticker_fermata)
        note.forEachIndexed { at, id -> assertEquals(string(id), closed.getValue(letters[at]), bounds(string(id))) }
        assertEquals(closed.getValue(pills[0]), bounds(string(R.string.flute_stickers_on_note)))
        assertEquals(closed.getValue(pills[1]), bounds(string(R.string.flute_stickers_loud)))
        group.value = StickerGroup.LOUD
        compose.waitForIdle()
        val loud = listOf(
            R.string.flute_sticker_pp, R.string.flute_sticker_p, R.string.flute_sticker_mp, R.string.flute_sticker_mf,
            R.string.flute_sticker_f, R.string.flute_sticker_ff, R.string.flute_sticker_hairpin,
        )
        loud.forEachIndexed { at, id -> assertEquals(string(id), closed.getValue(letters[at]), bounds(string(id))) }
    }

    @Test
    fun on_its_side_the_sticker_key_ends_the_first_group_and_the_second_face_moves_no_key() {
        // The keys beside the writing card at 360 tall since stage 5: the column 277, the letters 138, the pills and tools as upright.
        show(sizes = WritingKeysGeometry.of(277f, 412f, zoom = 1f))
        val closed = (letters + tools).associateWith(::bounds)
        assertStickerKeyEndsTheFirstGroup(closed)
        open.value = true
        compose.waitForIdle()
        for (tool in tools) assertEquals(tool, closed.getValue(tool), bounds(tool))
        assertEquals(closed.getValue(letters[3]), bounds(string(R.string.flute_sticker_fermata)))
    }

    @Test
    fun with_the_piano_chosen_there_is_no_sticker_key() {
        show(piano = true)
        compose.onNodeWithContentDescription(string(R.string.flute_stickers)).assertDoesNotExist()
    }

    @Test
    fun the_faces_keys_say_their_stickers() {
        open.value = true
        show()
        for (word in listOf("Marks, loud and soft", "On a note", "Loud and soft", "staccato", "accent", "tenuto", "pause")) {
            compose.onNodeWithContentDescription(word).assertExists()
        }
        group.value = StickerGroup.LOUD
        compose.waitForIdle()
        for (word in listOf("pianissimo", "piano", "mezzo-piano", "mezzo-forte", "forte", "fortissimo", "Hairpin")) {
            compose.onNodeWithContentDescription(word).assertExists()
        }
    }

    @Test
    fun the_faces_keys_say_their_stickers_in_croatian() {
        open.value = true
        show(Locale.forLanguageTag("hr"))
        for (word in listOf("Oznake, glasno i tiho", "Na noti", "Glasno i tiho", "staccato", "naglasak", "tenuto", "korona")) {
            compose.onNodeWithContentDescription(word).assertExists()
        }
        group.value = StickerGroup.LOUD
        compose.waitForIdle()
        for (word in listOf("pianissimo", "piano", "mezzopiano", "mezzoforte", "forte", "fortissimo", "Crescendo ili decrescendo")) {
            compose.onNodeWithContentDescription(word).assertExists()
        }
    }

    @Test
    fun taps_reach_the_actions() {
        show()
        compose.onNodeWithContentDescription("Marks, loud and soft").performClick()
        open.value = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Loud and soft").performClick()
        compose.onNodeWithContentDescription("tenuto").performClick()
        assertEquals(listOf("key", "group LOUD", "sticker TENUTO"), events)
    }

    @Test
    fun a_sticker_off_on_a_rest_is_a_gray_key() {
        open.value = true
        off.value = setOf(Sticker.STACCATO, Sticker.ACCENT, Sticker.TENUTO)
        show()
        for (word in listOf("staccato", "accent", "tenuto")) compose.onNodeWithContentDescription(word).assertIsNotEnabled()
        compose.onNodeWithContentDescription("pause").assertIsEnabled()
        compose.onNodeWithContentDescription("tenuto").performClick()
        assertTrue("an off sticker does nothing", events.isEmpty())
    }

    @Test
    fun stickers_keep_their_size_at_twice_the_text() {
        open.value = true
        show()
        fun sizes(): List<Pair<Dp, Dp>> = compose.onAllNodesWithTag(STICKER_PICTURE_TAG, useUnmergedTree = true)
            .fetchSemanticsNodes().indices.map { at ->
                compose.onAllNodesWithTag(STICKER_PICTURE_TAG, useUnmergedTree = true)[at].getUnclippedBoundsInRoot().let { (it.right - it.left) to (it.bottom - it.top) }
            }
        val normal = sizes()
        assertEquals("the key's picture, two groups and four stickers", 7, normal.size)
        fontScale.floatValue = 2f
        compose.waitForIdle()
        assertEquals(normal, sizes())
    }

    @Test
    fun the_down_key_looks_as_the_waiting_sign() {
        needsDevice()
        show()
        assertEquals("no ring while it is up", 0, yellowAround(string(R.string.flute_stickers)))
        signWaiting.value = true
        compose.waitForIdle()
        val sign = yellowAround(string(R.string.flute_sign))
        signWaiting.value = false
        open.value = true
        compose.waitForIdle()
        val stickers = yellowAround(string(R.string.flute_stickers))
        assertTrue("the ring is drawn: $sign", sign > 100)
        assertTrue("the same ring: $stickers against $sign", abs(stickers - sign) <= sign / 10)
    }

    /**
     * Pixels of [Sun] within 8 dp around the key called [name], right of its middle: the ♯♭ key stands at the screen's left
     * edge, which cuts its ring's left side off (the emulator, 2026-12-09: the two rings the same shape, the ♯♭ one 4958
     * pixels whole and the sticker key's 6351), so the halves both keys show whole are compared.
     */
    private fun yellowAround(name: String): Int {
        val key = bounds(name)
        val screen = compose.onRoot().captureToImage().toPixelMap()
        val density = compose.density.density
        val around = Rect(((key.left + key.right) / 2).value, (key.top - 8.dp).value, (key.right + 8.dp).value, (key.bottom + 8.dp).value)
        var count = 0
        for (x in (around.left * density).toInt() until (around.right * density).toInt()) {
            for (y in (around.top * density).toInt() until (around.bottom * density).toInt()) {
                if (x in 0 until screen.width && y in 0 until screen.height && screen[x, y].isNear(Sun, 0.06f)) count++
            }
        }
        return count
    }
}
