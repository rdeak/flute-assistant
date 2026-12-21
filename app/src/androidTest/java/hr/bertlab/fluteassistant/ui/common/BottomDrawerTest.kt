// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The bottom drawer (`BottomDrawer`, plan `2026-12-10-flute-tab-redesign.md`, Task 5): what it shows, the three ways it
 * closes (Back, a tap outside, a swipe down), and that it is laid out where the tab is: sideways, zoomed on a tablet and at
 * twice the text. The probes compare a box and a word of a size in dp inside the drawer with the same outside it, so a
 * drawer that misses the tab's zoom or text size (a window of its own does) cannot pass by the hosts' blind spot.
 */
@RunWith(AndroidJUnit4::class)
class BottomDrawerTest {

    @get:Rule
    val compose = createComposeRule()

    private val back = BackKey()
    private var dismissed = 0
    private var underBack = 0
    private var underTaps = 0

    /** The drawer over a screen of its own: a box of a known size, a word, a Back of its own and a tap that counts. */
    @Composable
    private fun DrawerOverAScreen() {
        Box(Modifier.fillMaxSize().testTag(UNDER).clickable { underTaps++ }) {
            BackHandler { underBack++ }
            Box(Modifier.size(PROBE_SIZE).testTag(PROBE_OUT))
            Text(PROBE_WORD, fontSize = 20.sp, modifier = Modifier.testTag(WORD_OUT))
        }
        BottomDrawer(title = TITLE, onDismiss = { dismissed++ }, modifier = Modifier.testTag(DRAWER)) {
            back.Watch()
            Box(Modifier.size(PROBE_SIZE).testTag(PROBE_IN))
            Text(PROBE_WORD, fontSize = 20.sp, modifier = Modifier.testTag(WORD_IN))
            Text(LONG_WORDS, modifier = Modifier.fillMaxWidth().testTag(WORDS))
            Box(Modifier.fillMaxWidth().height(120.dp).testTag(TILES))
        }
    }

    private fun show(host: @Composable (@Composable () -> Unit) -> Unit = { it() }) {
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                host { DrawerOverAScreen() }
            }
        }
        compose.waitForIdle()
    }

    private fun pxSize(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().size

    /** The drawer's box and word are drawn as the screen's: the same zoom and the same text size. */
    private fun assertLaidOutAsTheScreenUnderIt(case: String) {
        assertEquals("$case: a box in the drawer", pxSize(PROBE_OUT), pxSize(PROBE_IN))
        assertEquals("$case: a word in the drawer", pxSize(WORD_OUT), pxSize(WORD_IN))
    }

    /** The drawer stands inside the room it is given, its foot on the room's foot. */
    private fun assertInsideTheRoom(case: String) {
        val room = compose.onNodeWithTag(UNDER).getUnclippedBoundsInRoot()
        val drawer = compose.onNodeWithTag(DRAWER).getUnclippedBoundsInRoot()
        assertTrue("$case: the drawer $drawer is inside the room $room", drawer.left >= room.left && drawer.right <= room.right && drawer.top >= room.top)
        assertEquals("$case: the drawer's foot", room.bottom.value, drawer.bottom.value, 1f)
        val tiles = compose.onNodeWithTag(TILES).getUnclippedBoundsInRoot()
        assertTrue("$case: what it holds $tiles is inside the room", tiles.bottom <= room.bottom && tiles.top >= room.top)
    }

    @Test
    fun the_drawer_shows_its_content() {
        show()
        compose.onNodeWithText(LONG_WORDS).assertExists()
        compose.onNodeWithTag(TILES).assertExists()
        assertInsideTheRoom("upright")
    }

    /**
     * What it holds may change its height while it comes up (the slot drawer's tiles are measured in a second pass): it still
     * comes up whole. The rise was keyed on the height until the final checks of Task 7, and a new height canceled it with
     * the card still below the room.
     */
    @Test
    fun it_comes_up_whole_when_its_height_changes_while_it_rises() {
        var tall by mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                Box(Modifier.fillMaxSize().testTag(UNDER))
                BottomDrawer(title = TITLE, onDismiss = { dismissed++ }, modifier = Modifier.testTag(DRAWER)) {
                    Box(Modifier.fillMaxWidth().height(if (tall) 200.dp else 120.dp).testTag(TILES))
                }
            }
        }
        // A few frames into the rise, the content grows.
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        tall = true
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1000)
        assertInsideTheRoom("after a new height")
    }

    @Test
    fun back_closes_it_once_and_before_the_screen_under_it() {
        show()
        back.press(compose)
        assertEquals("the drawer is told once", 1, dismissed)
        assertEquals("the screen under it hears nothing", 0, underBack)
    }

    /**
     * A screen reader's user has a way to close it besides Back: the sheet carries a dismiss action, as Material's sheet
     * does (the final review of stage 2, m6), with no word of its own.
     */
    /**
     * A screen reader hears the drawer's title as it opens, its pane title (`BottomDrawerEventsTest` reads the event): the
     * control that opened it leaves the tree, and with no title the drawer said nothing until a swipe (the final review of
     * stage 2, m6; the user's yes to a spoken name, 2026-12-10). The title is spoken only: no word of it is drawn.
     */
    @Test
    fun a_screen_reader_hears_its_title_and_no_word_of_it_is_drawn() {
        show()
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, TITLE)).assertExists()
        compose.onNodeWithText(TITLE).assertDoesNotExist()
    }

    @Test
    fun a_screen_reader_can_dismiss_it() {
        show()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)).performSemanticsAction(SemanticsActions.Dismiss)
        assertEquals(1, dismissed)
        assertEquals("nothing under it hears it", 0, underBack + underTaps)
    }

    @Test
    fun a_tap_on_the_scrim_closes_it_and_reaches_nothing_under_it() {
        show()
        // Above the drawer, on the scrim.
        compose.onNodeWithTag(DRAWER).performTouchInput { click(Offset(centerX, -80f)) }
        compose.waitForIdle()
        assertEquals(1, dismissed)
        assertEquals("the tap does not reach the screen under the scrim", 0, underTaps)
    }

    @Test
    fun a_swipe_down_closes_it() {
        show()
        compose.onNodeWithTag(DRAWER).performTouchInput { swipeDown(startY = top + 10f, endY = bottom + height, durationMillis = 200) }
        compose.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun a_little_drag_does_not_close_it() {
        show()
        compose.onNodeWithTag(DRAWER).performTouchInput { swipeDown(startY = top + 10f, endY = top + 30f, durationMillis = 600) }
        compose.waitForIdle()
        assertEquals(0, dismissed)
        assertInsideTheRoom("after a little drag")
    }

    @Test
    fun it_fits_a_phone_on_its_side() {
        show { content -> SidewaysHost(width = 800, height = 360) { content() } }
        assertInsideTheRoom("800 x 360")
        assertLaidOutAsTheScreenUnderIt("800 x 360")
    }

    @Test
    fun it_zooms_with_a_tablet() {
        var size by mutableStateOf(TabletSize.TEN_UPRIGHT)
        show { content -> TabletHost(size) { content() } }
        for (each in listOf(TabletSize.TEN_UPRIGHT, TabletSize.EIGHT_SIDEWAYS)) {
            size = each
            compose.waitForIdle()
            assertInsideTheRoom("$each")
            assertLaidOutAsTheScreenUnderIt("$each")
        }
    }

    @Test
    fun its_words_stay_whole_at_twice_the_text() {
        show { content -> UprightHost(size = DpSize(360.dp, 640.dp), fontScale = 2f) { content() } }
        assertLaidOutAsTheScreenUnderIt("twice the text")
        assertWhole("twice the text", compose.onNodeWithTag(WORDS), textScale = 2f)
        assertInsideTheRoom("twice the text")
    }

    private companion object {
        const val UNDER = "under"
        const val DRAWER = "drawer"
        const val PROBE_IN = "probe_in"
        const val PROBE_OUT = "probe_out"
        const val WORD_IN = "word_in"
        const val WORD_OUT = "word_out"
        const val WORDS = "words"
        const val TILES = "tiles"
        const val PROBE_WORD = "Ab"
        const val LONG_WORDS = "🎵 The new tune goes into the open book"
        const val TITLE = "Drawer's title"
        val PROBE_SIZE = 100.dp
    }
}
