// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.Held
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.Pitch
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.WrongNote
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.assertAnnounced
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.isNear
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.DarkFluteColors
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.theme.FluteColors
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
import hr.bertlab.fluteassistant.ui.theme.NoteLetterColors
import hr.bertlab.fluteassistant.ui.theme.Sun
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FluteScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<FluteUiState>
    private lateinit var metronome: MutableState<MetronomeUiState>
    private val pressed = mutableListOf<Int>()
    private val released = mutableListOf<Int>()
    private val activated = mutableListOf<Int>()
    private var playToggles = 0
    private var signs = 0
    private val octaves = mutableListOf<Int>()
    private var erases = 0
    private val eraseAnswers = ArrayDeque<Boolean>()
    private val stepTaps = mutableListOf<Int>()
    private var stageTaps = 0
    private val restEvents = mutableListOf<String>()
    private var breaths = 0
    private var joins = 0
    private var chosenBpm: Int? = null
    private var chosenSignature: TimeSignature? = null
    private var speedOpens = 0
    private var speedDones = 0
    private val writeOpens = mutableListOf<Part>()
    private val writeDones = mutableListOf<WriteDone>()
    private lateinit var shown: ShownView
    private var shelfOpens = 0
    private val chosenBooks = mutableListOf<Int>()
    private val placed = mutableListOf<Int>()
    private var incomingDrops = 0
    private var yourTurns = 0
    private var stops = 0
    private val ticks = mutableListOf<Boolean>()
    private var micRequests = 0
    private var settingsOpens = 0
    private var micDismissals = 0
    private val back = BackKey()

    /**
     * Renders [FluteContent] in [locale]. A [height] puts it in a box that tall (a short screen);
     * a [restoration] renders it through that tester, so a test can emulate the Activity's
     * re-creation with `rememberSaveable` state saved and restored. The staff's [timeSignature] is
     * the metronome's, as on the phone.
     */
    private fun show(
        initial: FluteUiState,
        locale: Locale = Locale.ENGLISH,
        height: Dp? = null,
        restoration: StateRestorationTester? = null,
        timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
        dark: Boolean = false,
        // The writing screen by default: most of these tests write (since 2026-12-10, the first screen's are FluteFirstScreenTest's).
        view: FluteView = FluteView.WRITING,
    ) {
        state = mutableStateOf(initial.inTime(timeSignature))
        shown = ShownView(view)
        metronome = mutableStateOf(MetronomeUiState(config = MetronomeConfig(bpm = 120, timeSignature = timeSignature)))
        val content: @Composable () -> Unit = {
            LocaleProvider(locale) {
                back.Watch()
                val flute: @Composable () -> Unit = {
                    FluteContent(
                        state = shown.of(state.value.ticked()),
                        metronome = metronome.value,
                        actions = FluteActions(
                            onKeyPressed = { pressed += it },
                            onKeyReleased = { released += it },
                            onKeyActivated = { activated += it },
                            onRestPressed = { restEvents += "press" },
                            onRestReleased = { restEvents += "release" },
                            onRestActivated = { restEvents += "activate" },
                            onBreath = { breaths++ },
                            onJoin = { joins++ },
                            onSign = { signs++ },
                            onOctave = { octaves += it },
                            onTogglePlayback = { playToggles++ },
                            // As the view model: an erase with a step chosen removes it and lets the choice go. Its
                            // answer is the next of [eraseAnswers], else true: false is a press that only cancelled.
                            onEraseLast = {
                                erases++
                                state.value = state.value.copy(selected = null)
                                eraseAnswers.removeFirstOrNull() ?: true
                            },
                            onStepTapped = { stepTaps += it },
                            onStageTapped = { stageTaps++ },
                            onBpmChange = { bpm ->
                            chosenBpm = bpm
                            metronome.value = metronome.value.copy(config = metronome.value.config.withBpm(bpm))
                        },
                            onTimeSignatureChange = { chosenSignature = it },
                            // As the view model: the screens move with these four.
                            onSpeedOpen = {
                                speedOpens++
                                shown.view = FluteView.SPEED
                            },
                            onSpeedDone = {
                                speedDones++
                                shown.view = FluteView.FIRST
                            },
                            onWriteOpen = {
                                writeOpens += it
                                shown.openWriting(it)
                            },
                            onWriteDone = {
                                writeDones += it
                                shown.view = FluteView.FIRST
                            },
                            onShelfOpen = { shelfOpens++ },
                            onBookChosen = { chosenBooks += it },
                            onPlace = { placed += it },
                            onDropIncoming = { incomingDrops++ },
                            onYourTurn = { yourTurns++ },
                            onStop = { stops++ },
                            onTick = { ticks += it },
                            onRequestMic = { micRequests++ },
                            onOpenSettings = { settingsOpens++ },
                            onMicDismiss = { micDismissals++ },
                        ),
                    )
                }
                val sized: @Composable () -> Unit = { if (height == null) flute() else Box(Modifier.height(height)) { flute() } }
                if (dark) FluteAssistantTheme(darkTheme = true) { sized() } else sized()
            }
        }
        if (restoration != null) restoration.setContent(content) else compose.setContent(content)
    }

    /** The metronome takes [timeSignature], as its tab or the flute's speed panel sets it. */
    /** The metronome's beat changes: the score is written again in it, as the view model does (since 2026-11-26). */
    private fun setTimeSignature(timeSignature: TimeSignature) {
        metronome.value = metronome.value.copy(config = metronome.value.config.copy(timeSignature = timeSignature))
        state.value = state.value.inTime(timeSignature)
    }

    /** This state's score in [time]: the staff draws the score's beat, which the view model keeps the metronome's. */
    private fun FluteUiState.inTime(time: TimeSignature): FluteUiState =
        if (score.time == time) this else copy(score = Engraver.write(tune, time, score.tempo, score.key, score.pickup))

    @Test
    fun shows_the_letter_keys_with_a_hint_before_the_first_tap() {
        show(FluteUiState())
        compose.onNodeWithText("👆 Tap or hold a note").assertIsDisplayed()
        compose.onNodeWithContentDescription("Flute keys").assertExists()
        val c4 = compose.onNodeWithContentDescription("C4").getBoundsInRoot()
        val d4 = compose.onNodeWithContentDescription("D4").getBoundsInRoot()
        assertTrue("D4 $d4 should be right of C4 $c4", d4.left >= c4.right)
        // 58 dp, as on the canvas; the layout rounds it to whole pixels (152 px, 57.9 dp, on a 2.625 screen).
        assertTrue("a key should be 58 dp tall, was ${c4.height}", abs((c4.height - 58.dp).value) <= 0.5f)
    }

    @Test
    fun pressing_a_key_reports_press_and_release_separately() {
        show(FluteUiState())
        compose.onNodeWithContentDescription("G4").performTouchInput { down(center) }
        assertEquals(listOf(4), pressed)
        assertTrue(released.isEmpty())
        compose.onNodeWithContentDescription("G4").performTouchInput { up() }
        assertEquals(listOf(4), released)
    }

    @Test
    fun a_press_the_system_cancels_still_lets_go_of_the_key() {
        // Palm rejection or a system gesture ends a touch with a cancel, not an up; the ViewModel
        // must hear the release all the same, or the next piece of the hold could not go on with it.
        show(FluteUiState())
        compose.onNodeWithContentDescription("G4").performTouchInput { down(center) }
        compose.onNodeWithContentDescription("G4").performTouchInput { cancel() }
        assertEquals(listOf(4), pressed)
        assertEquals(listOf(4), released)
        compose.onNodeWithContentDescription("Rest").performTouchInput { down(center) }
        compose.onNodeWithContentDescription("Rest").performTouchInput { cancel() }
        assertEquals(listOf("press", "release"), restEvents)
    }

    @Test
    fun the_held_note_is_on_the_staff_and_named_in_the_line() {
        show(
            FluteUiState(
                score = score(listOf(note(67, HoldLength.QUARTER))),
                held = Held(67, index = 0),
            ),
        )
        compose.onAllNodesWithText("G4").assertCountEquals(1) // the key; the line's pill is read by its description, the staff is silent
        compose.onNodeWithContentDescription("Fingering for G4").assertDoesNotExist() // the line took the flute drawing's place
        compose.onNodeWithContentDescription("Your tune, 1 note").assertExists()
        compose.onNode(hasContentDescription("G4, 1 beat") and hasAnyAncestor(hasContentDescription("Your tune, 1 note"))).assertExists()
        compose.onNodeWithText("👆 Tap or hold a note").assertDoesNotExist()
    }

    @Test
    fun play_and_erase_are_disabled_while_the_tune_is_empty() {
        // Play is the first screen's and the sponge the writing screen's since 2026-12-10.
        show(FluteUiState(), view = FluteView.FIRST)
        compose.onNodeWithText("Play").assertIsNotEnabled()
        compose.onNodeWithText("✏️ Tap the lines to write a tune").assertIsDisplayed()
        compose.runOnIdle { shown.view = FluteView.WRITING }
        compose.onNodeWithContentDescription("Erase the last note").assertIsNotEnabled()
        compose.onNodeWithText("👆 Tap or hold a note").assertIsDisplayed()
        state.value = state.value.copy(score = score(listOf(note(60, HoldLength.QUARTER))))
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Erase the last note").assertIsEnabled()
        compose.onNodeWithContentDescription("Erase the last note").performClick()
        assertEquals(1, erases)
        compose.runOnIdle { shown.view = FluteView.FIRST }
        compose.onNodeWithText("Play").assertIsEnabled()
        compose.onNodeWithText("Play").performClick()
        assertEquals(1, playToggles)
    }

    @Test
    fun the_erase_button_sinks_while_pressed() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER)))))
        val erase = compose.onNodeWithContentDescription("Erase the last note")
        // A pixel on the button's top edge: its ink outline at rest, empty once it sinks.
        fun topPixel(): Color {
            val pixels = erase.captureToImage().toPixelMap()
            return pixels[pixels.width / 2, with(compose.density) { 1.dp.roundToPx() }]
        }
        val idle = topPixel()
        erase.performTouchInput { down(center) }
        assertNotEquals("the button should sink while held", idle, topPixel())
        erase.performTouchInput { up() }
        assertEquals(idle, topPixel())
    }

    @Test
    fun the_pill_reads_stop_while_playing() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER))), playing = Playing(1)))
        compose.onNodeWithText("Stop").assertIsDisplayed()
        compose.onNodeWithText("Play").assertDoesNotExist()
    }

    @Test
    fun the_line_scrolls_to_the_newest_note() {
        val tune = List(29) { note(if (it % 2 == 0) 60 else 62, HoldLength.QUARTER) } + note(84, HoldLength.QUARTER)
        show(FluteUiState(score = score(tune), held = Held(84, index = 29)))
        compose.onNode(hasContentDescription("C6, 1 beat") and hasAnyAncestor(hasContentDescription("Your tune, 30 notes"))).assertIsDisplayed()
    }

    @Test
    fun the_two_button_labels_fit_a_narrow_phone_in_croatian() {
        state = mutableStateOf(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER)))))
        compose.setContent {
            LocaleProvider(Locale.forLanguageTag("hr")) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
                    Box(Modifier.width(360.dp)) {
                        FluteContent(
                            state = state.value.ticked(),
                            metronome = MetronomeUiState(),
                            actions = FluteActions(),
                        )
                    }
                }
            }
        }
        for (label in listOf("Odsviraj", "Poslušaj me")) {
            val layouts = mutableListOf<TextLayoutResult>()
            val node = compose.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
            node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            assertFalse("the $label label should shrink to fit, not be cut short", layouts.single().isLineEllipsized(0))
        }
    }

    /** Upright the advice is one line that shrinks to 14 sp and no further: every line, the longest Croatian ones too, shows whole. */
    @Test
    fun every_advice_shows_whole_on_a_narrow_phone_in_croatian_at_large_text() {
        val twoNotes = listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER))
        val lines = listOf(
            Listening(index = 0, hearing = Hearing.LOUD_UNCLEAR) to "🎵 Odsviraj jedan dug, čist ton",
            Listening(index = 0, hearing = Hearing.QUIET_UNCLEAR) to "📱 Dođi bliže mobitelu",
            Listening(index = 0, remark = StepMark.SHORT) to "⏳ Prekratko, drži dulje",
            Listening(index = 0, remark = StepMark.SHORT, faded = true) to "😮‍💨 Možda nema zraka? Udahni",
            Listening(index = 0, pitch = Pitch.HIGH) to "⬇️ Malo niže",
            Listening(index = 0, wrong = WrongNote(0, 64)) to "👀 Provjeri prste",
            Listening(index = 0, tongued = true) to "✂️ Poveži ih, bez jezika",
            Listening(index = 0, countIn = true) to "🪈 Pripremi se: c1", // through the count-in, since 2026-11-28
        )
        state = mutableStateOf(FluteUiState(score = score(twoNotes), listening = lines.first().first))
        compose.setContent {
            LocaleProvider(Locale.forLanguageTag("hr")) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
                    Box(Modifier.width(360.dp)) {
                        FluteContent(state = state.value.ticked(), metronome = MetronomeUiState(), actions = FluteActions())
                    }
                }
            }
        }
        for ((listening, line) in lines) {
            compose.runOnIdle { state.value = state.value.copy(listening = listening) }
            compose.waitForIdle()
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(line, useUnmergedTree = true).fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            val layout = layouts.single()
            assertFalse("\"$line\" runs past its one line", layout.hasVisualOverflow)
            assertEquals("\"$line\" shows whole", line.length, layout.getLineEnd(0, visibleEnd = true))
        }
    }

    @Test
    fun croatian_copy() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), note(64, HoldLength.QUARTER)))), Locale.forLanguageTag("hr"), view = FluteView.FIRST)
        compose.onNodeWithText("Odsviraj").assertExists()
        compose.onNodeWithText("Poslušaj me").assertExists()
        compose.runOnIdle { shown.view = FluteView.WRITING }
        compose.onNodeWithContentDescription("Obriši zadnju notu").assertExists()
        compose.onNodeWithContentDescription("c1").assertExists()
        compose.onNodeWithContentDescription("Tvoja pjesmica, 3 note").assertExists()
        compose.onNodeWithContentDescription("d1, 1 doba").assertExists()
    }

    @Test
    fun each_note_in_the_line_says_how_long_it_is() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.EIGHTH), note(62, HoldLength.HALF), note(64, HoldLength.WHOLE)))))
        compose.onNodeWithContentDescription("C4, half a beat").assertExists()
        compose.onNodeWithContentDescription("D4, 2 beats").assertExists()
        compose.onNodeWithContentDescription("E4, 4 beats").assertExists()
    }

    @Test
    fun a_sixteenth_is_read_out_as_a_quarter_of_a_beat() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.SIXTEENTH), rest(HoldLength.SIXTEENTH)))))
        compose.onNodeWithContentDescription("C4, a quarter of a beat").assertExists()
        compose.onNodeWithContentDescription("Rest, a quarter of a beat").assertExists()
    }

    @Test
    fun a_sixteenth_is_read_out_in_croatian() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.SIXTEENTH)))), Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("c1, četvrtina dobe").assertExists()
    }

    @Test
    fun note_lengths_are_said_in_croatian() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.EIGHTH), note(62, HoldLength.DOTTED_HALF)))), Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("c1, pola dobe").assertExists()
        compose.onNodeWithContentDescription("d1, 3 dobe").assertExists()
    }

    @Test
    fun holding_a_key_does_not_move_the_keys() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER)))))
        val before = compose.onNodeWithContentDescription("C4").getBoundsInRoot()
        state.value = state.value.copy(score = score(listOf(note(60, HoldLength.HALF))), held = Held(60, index = 0))
        compose.onNodeWithContentDescription("C4, 2 beats").assertExists()
        assertEquals(before, compose.onNodeWithContentDescription("C4").getBoundsInRoot())
        state.value = FluteUiState()
        assertEquals(before, compose.onNodeWithContentDescription("C4").getBoundsInRoot())
    }

    @Test
    fun the_rest_key_reports_press_and_release_and_the_breath_key_marks_on_touch() {
        show(FluteUiState())
        compose.onNodeWithContentDescription("Rest").performTouchInput { down(center) }
        assertEquals(listOf("press"), restEvents)
        compose.onNodeWithContentDescription("Rest").performTouchInput { up() }
        assertEquals(listOf("press", "release"), restEvents)
        compose.onNodeWithContentDescription("Rest").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("activate", restEvents.last())
        compose.onNodeWithContentDescription("Breathe").performTouchInput { down(center) }
        assertEquals(1, breaths)
        compose.onNodeWithContentDescription("Breathe").performTouchInput { up() }
        compose.onNodeWithContentDescription("Breathe").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(2, breaths)
        assertTrue(pressed.isEmpty())
    }

    @Test
    fun rests_and_breaths_in_the_line_say_what_they_are() {
        show(
            FluteUiState(
                // A breath between the two rests: side by side they are one silence (2026-11-26).
                score = score(listOf(note(60, HoldLength.QUARTER), rest(HoldLength.EIGHTH), Breath, rest(HoldLength.HALF))),
            ),
        )
        val line = hasAnyAncestor(hasContentDescription("Your tune, 1 note"))
        compose.onNode(hasContentDescription("Rest, half a beat") and line).assertExists()
        compose.onNode(hasContentDescription("Rest, 2 beats") and line).assertExists()
        compose.onNode(hasContentDescription("Breathe here") and line).assertExists()
        compose.onNodeWithContentDescription("Fingering for C4").assertDoesNotExist()
    }

    @Test
    fun a_held_rest_is_written_on_the_staff_with_its_length() {
        show(FluteUiState(score = score(listOf(rest(HoldLength.HALF))), held = Held(midi = null, index = 0)))
        compose.onAllNodesWithContentDescription("Rest").assertCountEquals(1) // the key
        compose.onNodeWithContentDescription("Rest, 2 beats").assertExists()
    }

    @Test
    fun rests_and_breaths_in_croatian() {
        // A breath between the two rests: side by side they are one silence (2026-11-26).
        show(FluteUiState(score = score(listOf(rest(HoldLength.QUARTER), Breath, rest(HoldLength.EIGHTH)))), Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("Stanka, 1 doba").assertExists()
        compose.onNodeWithContentDescription("Stanka, pola dobe").assertExists()
        compose.onNodeWithContentDescription("Ovdje udahni").assertExists()
        compose.onNodeWithContentDescription("Udahni").assertExists()
        compose.onNodeWithContentDescription("Stanka").assertExists()
    }

    @Test
    fun the_line_starts_with_the_metronome_time_signature() {
        show(FluteUiState(), timeSignature = TimeSignature.THREE_FOUR)
        compose.onNodeWithContentDescription("Time signature 3/4").assertIsDisplayed()
        compose.onNodeWithText("👆 Tap or hold a note").assertIsDisplayed()
        state.value = state.value.copy(score = score(listOf(note(60, HoldLength.QUARTER))))
        setTimeSignature(TimeSignature.SIX_EIGHT)
        compose.onNodeWithContentDescription("Time signature 6/8").assertIsDisplayed()
        compose.onNodeWithContentDescription("Time signature 3/4").assertDoesNotExist()
    }

    @Test
    fun a_note_tied_across_a_bar_line_is_read_once_at_its_whole_length() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.DOTTED_HALF), note(69, HoldLength.HALF), rest(HoldLength.WHOLE)))))
        compose.onAllNodesWithContentDescription("A4, 2 beats").assertCountEquals(1)
        compose.onAllNodesWithContentDescription("Rest, 4 beats").assertCountEquals(1)
    }

    /** A held note over a bar line reads as one note (the user's pick "3", 2026-11-25): one name pill across its pieces. */
    @Test
    fun a_held_note_over_a_bar_line_has_one_name() {
        show(FluteUiState(score = score(listOf(note(65, HoldLength.EIGHTH), note(67, HoldLength.EIGHTH), note(69, HoldLength.EIGHTH), note(71, HoldLength.DOTTED_HALF)))))
        val pills = compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true)
        pills.assertCountEquals(4)
        // h¹'s one pill runs over its pieces and the bar line: 29 + 58 + 10 + 29, less the 3 dp gap.
        assertEquals(123f, pills[3].getUnclippedBoundsInRoot().width.value, 0.5f)
    }

    @Test
    fun a_rest_over_a_bar_line_has_one_sleep() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.DOTTED_HALF), rest(HoldLength.HALF)))))
        compose.onAllNodesWithTag(REST_SLEEP_TAG, useUnmergedTree = true).assertCountEquals(1)
    }

    /**
     * Two presses joined by ⌒ into a tie are the one note a book writes for their whole length (since 2026-11-25, "follow
     * book approach for every note"; until then two names and a muted arc): one name, read out once.
     */
    @Test
    fun a_tie_between_two_presses_is_one_note_with_one_name() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.HALF), note(60, HoldLength.HALF, joined = true)))))
        compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithContentDescription("C4, 4 beats").assertExists()
    }

    @Test
    fun a_merged_note_is_read_out_once_with_its_whole_length() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), note(60, HoldLength.EIGHTH, joined = true)))))
        compose.onNodeWithContentDescription("C4, 1 and a half beats").assertExists()
        compose.onAllNodes(hasContentDescription("C4, ", substring = true)).assertCountEquals(1)
    }

    @Test
    fun the_tune_line_counts_a_tie_as_one_note() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), note(60, HoldLength.EIGHTH, joined = true), note(64, HoldLength.QUARTER)))))
        compose.onNodeWithContentDescription("Your tune, 2 notes").assertExists()
    }

    /**
     * A tied note is lit as the one note it is (since 2026-11-25; one step since 2026-11-26): here the key held on a tie
     * press, which grows that note, the same `litIndex` that Play and Your turn light. The yellow ring stands round the one
     * head.
     */
    @Test
    fun a_tied_note_is_lit_while_a_tie_press_grows_it() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(64, HoldLength.QUARTER), note(64, HoldLength.EIGHTH, joined = true))), held = Held(64, index = 0, base = Duration(4))))
        val row = tuneRow()
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        val y = StaffGeometry.yOf(StaffNotes.positionOf(64)) + roomOf(row)
        // Under the head, in the ring's band: the ring's own yellow, not the held band's paler one.
        assertTrue(row.countNear(Sun, first - 2f, first + 2f, y + StaffGeometry.LIT_RADIUS - 2.5f) > 0)
    }

    /** The key signature (stage 2) is spoken, and the time figures and the notes stand right of it by its room. */
    @Test
    fun a_key_signature_is_named_and_moves_the_notes_right() {
        val step = hasContentDescription("G4, 1 beat") and hasAnyAncestor(hasContentDescription("Your tune, 1 note"))
        show(FluteUiState(score = score(listOf(note(67, HoldLength.QUARTER)))))
        val plain = compose.onNode(step).getUnclippedBoundsInRoot().left
        state.value = state.value.copy(score = score(listOf(note(67, HoldLength.QUARTER)), key = KeySignature(1)))
        compose.onNodeWithContentDescription("Key signature: 1 sharp").assertExists()
        val signed = compose.onNode(step).getUnclippedBoundsInRoot().left
        assertEquals(StaffGeometry.KEY_SIGN_ROOM, (signed - plain).value, 0.5f)
    }

    /**
     * Each sign of a key signature stands centred in its room after the clef, as a note's sign stands centred before its
     * head: the first one's ink starts at the room's left, and air is left before the time figures (Task 5's pictures:
     * drawn from their left edge, the last flat ran into the 4).
     */
    @Test
    fun each_key_sign_stands_in_its_room_clear_of_the_time_figures() {
        needsDevice()
        val key = KeySignature(-2)
        show(FluteUiState(score = score(listOf(note(70, HoldLength.QUARTER)), key = key)))
        val signs = compose.onNodeWithContentDescription("Key signature: 2 flats").getBoundsInRoot()
        val screen = compose.onRoot().captureToImage().toPixelMap()
        val d = compose.density
        // The staff's own dp, from the signs' box: its left stands at the clef's right edge, its top on the top line.
        val left = signs.left.value - StaffGeometry.CLEF_RIGHT
        val topLine = signs.top.value
        val lines = (0..4).map { topLine + it * StaffGeometry.LINE_GAP }
        val rows = (with(d) { (topLine - 30f).dp.roundToPx() } until with(d) { (topLine + 4 * StaffGeometry.LINE_GAP).dp.roundToPx() })
            .filter { py -> lines.none { abs(it - py / d.density) < 1.6f } }
        fun inkBetween(x0: Float, x1: Float) = (with(d) { (left + x0).dp.roundToPx() }..with(d) { (left + x1).dp.roundToPx() })
            .any { x -> rows.any { py -> screen[x, py].isNear(LightFluteColors.text) } }
        assertTrue("the first flat's ink starts at its room's left", inkBetween(StaffGeometry.CLEF_RIGHT + 0.5f, StaffGeometry.CLEF_RIGHT + 2f))
        val signsEnd = StaffGeometry.CLEF_RIGHT + StaffGeometry.keyRoom(key)
        val figures = StaffGeometry.signatureX(key) - StaffGeometry.SIGNATURE_FIGURE_HALF
        assertFalse("air between the last flat and the time figures", inkBetween(signsEnd + 0.7f, figures - 0.3f))
    }

    @Test
    fun a_tune_with_no_key_signature_has_none() {
        show(FluteUiState(score = score(listOf(note(67, HoldLength.QUARTER)))))
        compose.onAllNodesWithContentDescription("Key signature", substring = true).assertCountEquals(0)
    }

    @Test
    fun a_merged_note_is_read_out_in_croatian() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), note(60, HoldLength.SIXTEENTH, joined = true)))), Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("c1, 1 i četvrt dobe").assertExists()
    }

    @Test
    fun a_tap_anywhere_on_a_merged_note_chooses_its_first_step() {
        show(FluteUiState(score = score(listOf(note(64, HoldLength.QUARTER), note(60, HoldLength.QUARTER), note(60, HoldLength.EIGHTH, joined = true)))))
        compose.onNodeWithContentDescription("C4, 1 and a half beats").performClick()
        assertEquals(listOf(1), stepTaps)
    }

    @Test
    fun a_tied_note_chosen_is_selected_whole() {
        // A tie is one step since 2026-11-26: there is no second press to choose it by.
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), note(60, HoldLength.EIGHTH, joined = true))), selected = 0))
        compose.onNodeWithContentDescription("C4, 1 and a half beats").assertIsSelected()
    }

    @Test
    fun your_turn_on_a_merged_note_shows_one_bubble_and_one_mark() {
        val tune = listOf(note(60, HoldLength.QUARTER), note(60, HoldLength.EIGHTH, joined = true), note(64, HoldLength.QUARTER))
        show(FluteUiState(score = score(tune), listening = Listening(index = 0)))
        compose.onAllNodes(hasContentDescription("C4, 1 and a half beats", substring = true)).assertCountEquals(1)
        state.value = state.value.copy(listening = Listening(index = 0, wrong = WrongNote(index = 0, midi = 62)))
        compose.onNodeWithContentDescription("C4, 1 and a half beats, heard D4").assertExists()
        // The tie is one step since 2026-11-26: one mark.
        state.value = state.value.copy(listening = null, marks = mapOf(0 to StepMark.FIRST_TRY))
        compose.onNodeWithContentDescription("C4, 1 and a half beats, got it").assertExists()
        compose.onAllNodes(hasContentDescription("got it", substring = true)).assertCountEquals(1)
    }

    @Test
    fun the_time_signature_in_croatian() {
        show(FluteUiState(), Locale.forLanguageTag("hr"), timeSignature = TimeSignature.SIX_EIGHT)
        compose.onNodeWithContentDescription("Mjera 6/8").assertExists()
    }

    @Test
    fun a_new_time_signature_rewrites_the_staff_without_moving_the_keys() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.HALF))), held = Held(60, index = 0)))
        val before = compose.onNodeWithContentDescription("C4").getBoundsInRoot()
        setTimeSignature(TimeSignature.SIX_EIGHT)
        compose.onNodeWithContentDescription("Time signature 6/8").assertIsDisplayed()
        compose.onNodeWithContentDescription("C4, 2 beats").assertExists()
        assertEquals(before, compose.onNodeWithContentDescription("C4").getBoundsInRoot())
    }

    @Test
    fun the_speed_knob_names_the_drums_animal_and_stands_on_the_speed_row() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER)))), view = FluteView.FIRST)
        val knob = compose.onNodeWithContentDescription("Speed: Rabbit, tap to change")
        knob.assertIsDisplayed()
        val knobBounds = knob.getBoundsInRoot()
        // Since 2026-12-10 the knob stands alone at the start of the first screen's speed row, over the page, with no lift:
        // its shadow, 5 dp under it, ends over the page's top.
        val page = compose.onNodeWithTag(FLUTE_PAGE_TAG).getBoundsInRoot()
        assertTrue("the knob $knobBounds and its shadow should end over the page $page", knobBounds.bottom + 5.dp <= page.top + 0.5.dp)
        assertTrue("the knob $knobBounds should start at the page's left $page", abs((knobBounds.left - page.left).value) <= 0.5f)
        assertTrue("the knob should be 54 dp, was ${knobBounds.width}", abs((knobBounds.width - 54.dp).value) <= 0.5f)
        compose.runOnIdle { metronome.value = MetronomeUiState(config = MetronomeConfig(bpm = 60)) }
        compose.onNodeWithContentDescription("Speed: Turtle, tap to change").assertIsDisplayed()
    }

    @Test
    fun the_speed_knob_shows_on_an_empty_tune_too() {
        show(FluteUiState(), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").assertIsDisplayed()
        compose.onNodeWithText("✏️ Tap the lines to write a tune").assertIsDisplayed()
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").performClick()
        assertEquals(1, speedOpens)
    }

    @Test
    fun the_knob_speaks_croatian() {
        show(FluteUiState(), Locale.forLanguageTag("hr"), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Brzina: Zec, dodirni za promjenu").assertIsDisplayed()
    }

    /** The knob as it is drawn; the emoji have no semantics, so its pixels are how a test sees them. */
    private fun knobPixels(animal: String): PixelMap =
        compose.onNodeWithContentDescription("Speed: $animal, tap to change").captureToImage().toPixelMap()

    private fun setSpeed(bpm: Int) = compose.runOnIdle { metronome.value = MetronomeUiState(config = MetronomeConfig(bpm = bpm)) }

    /** Where the badge starts in a [knob] of 54 dp: 28 dp from its top and from its left. */
    private fun badgeStart(knob: PixelMap) = knob.width * 28 / 54

    @Test
    fun the_speed_changes_only_the_knobs_badge_and_the_drum_stays_as_it_is() {
        needsDevice()
        show(FluteUiState(), view = FluteView.FIRST)
        val rabbit = knobPixels("Rabbit")
        setSpeed(60)
        val turtle = knobPixels("Turtle")
        val start = badgeStart(rabbit)
        for (x in 0 until start) {
            for (y in 0 until start) assertEquals("($x, $y) is the drum's", rabbit[x, y], turtle[x, y])
        }
        val badge = (start until rabbit.width).flatMap { x -> (start until rabbit.height).map { y -> x to y } }
        assertTrue("the badge should show the speed's animal", badge.any { (x, y) -> rabbit[x, y] != turtle[x, y] })
    }

    @Test
    fun the_knob_keeps_its_drum_and_loses_its_animal_while_the_tune_runs() {
        needsDevice()
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)))
        val rabbit = knobPixels("Rabbit")
        setSpeed(60)
        val turtle = knobPixels("Turtle")
        for (x in 0 until rabbit.width) {
            for (y in 0 until rabbit.height) assertEquals("($x, $y) should not follow the speed", rabbit[x, y], turtle[x, y])
        }
        // An empty disc is one colour inside its ring; the drum is not.
        val middle = rabbit.width / 3 until rabbit.width * 2 / 3
        val colours = middle.flatMap { x -> middle.map { y -> rabbit[x, y] } }.toSet()
        assertTrue("the drum should stay on the knob, found ${colours.size} colour(s)", colours.size > 1)
    }

    @Test
    fun a_tap_on_the_knobs_badge_opens_the_speed_panel() {
        show(FluteUiState(), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").performTouchInput {
            click(Offset(width * 0.78f, height * 0.78f)) // the badge's middle, 42 dp in
        }
        assertEquals(1, speedOpens)
    }

    @Test
    fun the_knobs_badge_sinks_with_the_knob() {
        needsDevice()
        show(FluteUiState(), view = FluteView.FIRST)
        val knob = compose.onNodeWithContentDescription("Speed: Rabbit, tap to change")
        val top = knob.getBoundsInRoot().top
        val rest = knob.captureToImage().toPixelMap()
        knob.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(200) // past the press delay of a scrolling column
        assertTrue("the knob should sink", knob.getBoundsInRoot().top > top)
        // The capture follows the sunk knob, so a badge that went with it lands on the same pixels.
        val pressed = knob.captureToImage().toPixelMap()
        knob.performTouchInput { up() }
        val start = badgeStart(rest)
        val width = minOf(rest.width, pressed.width)
        val height = minOf(rest.height, pressed.height)
        val badge = (start until width).flatMap { x -> (start until height).map { y -> x to y } }
        val moved = badge.count { (x, y) ->
            val a = rest[x, y]
            val b = pressed[x, y]
            abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue) > 0.5f
        }
        assertTrue("$moved of ${badge.size} pixels of the badge stayed behind", moved < badge.size / 12)
    }

    @Test
    fun the_book_button_shows_the_open_books_sweet_and_opens_the_shelf() {
        show(FluteUiState(openBook = 1), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Cookie, tap to change").assertIsEnabled().performClick()
        assertEquals(1, shelfOpens)
    }

    @Test
    fun the_book_button_is_inert_while_the_tune_runs() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER))), playing = Playing(0)))
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").assertIsNotEnabled().performClick()
        assertEquals(0, shelfOpens)
        compose.onNodeWithContentDescription("Lollipop, open now").assertDoesNotExist()
    }

    @Test
    fun the_corner_buttons_tell_a_screen_reader_they_are_off_once_the_tune_starts() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER)))), view = FluteView.FIRST)
        val book = "Tune: Lollipop, tap to change"
        val knob = "Speed: Rabbit, tap to change"
        assertTrue("the book at rest", accessibilityEnabled(book))
        assertTrue("the knob at rest", accessibilityEnabled(knob))
        state.value = state.value.copy(playing = Playing(0))
        compose.waitForIdle()
        compose.onNodeWithContentDescription(book).assertIsNotEnabled()
        compose.onNodeWithContentDescription(knob).assertIsNotEnabled()
        assertFalse("a screen reader is told the book is on while the tune runs", accessibilityEnabled(book))
        assertFalse("a screen reader is told the knob is on while the tune runs", accessibilityEnabled(knob))
    }

    /**
     * Whether Android's accessibility layer reports the button described as [description] as
     * enabled, read from the merged button a screen reader focuses. Not from a `uiautomator dump`
     * matched by `content-desc`: when a merged button has children, Compose adds a child node
     * holding only the description (`SemanticsNode.emitFakeNodes`), and that child always reads
     * enabled. The book's cover has its sweet as a child; the knob loses its animal while the tune
     * runs, which is why a dump showed the knob off and the book on.
     */
    private fun accessibilityEnabled(description: String): Boolean {
        val node = compose.onNodeWithContentDescription(description).fetchSemanticsNode()
        val view = (node.root as ViewRootForTest).view
        var enabled: Boolean? = null
        compose.runOnUiThread {
            enabled = view.accessibilityNodeProvider!!.createAccessibilityNodeInfo(node.id)!!.isEnabled
        }
        return enabled!!
    }

    @Test
    fun the_book_button_speaks_croatian() {
        show(FluteUiState(openBook = 3), locale = Locale.forLanguageTag("hr"), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Pjesmica: Krafna, dodirni za promjenu").assertExists()
    }

    @Test
    fun the_book_button_sits_under_the_clef_left_of_the_notes() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER)))), view = FluteView.FIRST)
        // The node is the book's cover, the pressable part; its page edges stand 6 dp further right.
        val cover = compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").getBoundsInRoot()
        val bookRight = cover.right + 6.dp
        // The tune's row starts NOTES_CLIP (57 dp) into the staff; the book stands left of it, under the time signature,
        // beside the names (on the first screen's page since 2026-12-10, the knob on the speed row over it).
        val tuneRow = compose.onNodeWithContentDescription("Your tune, 1 note").getBoundsInRoot()
        val signature = compose.onNodeWithContentDescription("Time signature 4/4").getBoundsInRoot()
        assertTrue("the book $cover should sit below the time signature $signature", cover.top >= signature.bottom - 1.dp)
        assertTrue("the book, page edges and all, ending at $bookRight, should end before the notes start $tuneRow", bookRight <= tuneRow.left + 1.dp)
        assertTrue("the cover should be 48 dp wide, was ${cover.width}", abs((cover.width - 48.dp).value) <= 0.5f)
        assertTrue("the cover should be 64 dp tall, was ${cover.height}", abs((cover.height - 64.dp).value) <= 0.5f)
    }

    // ---- The shelf ----

    /** Six books, all empty but the cookie's, which holds three notes. */
    private val threeNoteCookie = List(6) { Book() }.toMutableList().also {
        it[1] = Book(score(listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), note(64, HoldLength.QUARTER)), tempo = 120))
    }

    @Test
    fun the_shelf_takes_the_stage_with_six_books() {
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = threeNoteCookie), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        assertEquals(1, shelfOpens)
        compose.onNodeWithContentDescription("Flute keys").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your tune, 1 note").assertDoesNotExist()
        compose.onNodeWithText("Play").assertDoesNotExist()
        listOf("Lollipop, open now", "Cookie, 3 notes", "Cupcake, empty", "Donut, empty", "Ice cream, empty", "Candy, empty")
            .forEach { compose.onNodeWithContentDescription(it).assertExists() }
    }

    /** Six books, all empty but the cookie's, which holds a piano and no flute note (the flute's sponged away). */
    private val pianoCookie = List(6) { Book() }.toMutableList().also {
        val piano = PianoPart.of(listOf(48, 52, 55).mapIndexed { i, midi -> PianoNote(WrittenPitch.of(midi), PianoTime(i * 48), PianoTime(48), Hand.LOWER) })
        it[1] = Book(score(emptyList(), tempo = 120).copy(piano = piano))
    }

    @Test
    fun a_book_with_only_a_piano_is_said_to_be_a_pianos() {
        // Since 2026-12-10 (the user's pick A): not "Cookie, 0 notes", and in Croatian not "Keks, 0 nota".
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = pianoCookie), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        compose.onNodeWithContentDescription("Cookie, piano").assertExists()
        compose.onNodeWithContentDescription("Cookie, 0 notes").assertDoesNotExist()
    }

    @Test
    fun in_croatian_a_book_with_only_a_piano_is_a_klavir() {
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = pianoCookie), locale = Locale.forLanguageTag("hr"), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Pjesmica: Lizalica, dodirni za promjenu").performClick()
        compose.onNodeWithContentDescription("Keks, klavir").assertExists()
    }

    @Test
    fun a_tap_on_a_book_chooses_it_and_closes_the_shelf() {
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = threeNoteCookie), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        compose.onNodeWithContentDescription("Cookie, 3 notes").performClick()
        assertEquals(listOf(1), chosenBooks)
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists() // the shelf closes to the first screen (since 2026-12-10)
        compose.onNodeWithContentDescription("Cookie, 3 notes").assertDoesNotExist()
    }

    @Test
    fun a_tap_on_the_open_book_closes_the_shelf() {
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = threeNoteCookie), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        compose.onNodeWithContentDescription("Lollipop, open now").performClick()
        assertEquals(listOf(0), chosenBooks)
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists() // the shelf closes to the first screen (since 2026-12-10)
        compose.onNodeWithContentDescription("Lollipop, open now").assertDoesNotExist()
    }

    /** The cover of the shelf's book that a screen reader hears as [description], as it is drawn. */
    private fun coverPixels(description: String): PixelMap =
        compose.onNodeWithContentDescription(description).captureToImage().toPixelMap()

    /**
     * An empty book is the one to tap for a new tune, and faded means "cannot be pressed" everywhere else in the
     * app, so its sweet is drawn whole: the same picture as when the book holds notes. The sweet stands over the
     * label, in the cover's upper half, and the label is the same size either way, so it does not move.
     */
    @Test
    fun an_empty_book_shows_its_sweet_whole() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = List(6) { Book() }), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        val empty = coverPixels("Cookie, empty")
        compose.runOnIdle { state.value = state.value.copy(books = threeNoteCookie) }
        val full = coverPixels("Cookie, 3 notes")
        var differing = 0
        for (y in empty.height * 22 / 100 until empty.height * 54 / 100) {
            for (x in empty.width * 15 / 100 until empty.width * 85 / 100) if (empty[x, y] != full[x, y]) differing++
        }
        assertEquals("an empty book's sweet should be drawn as a full one's, not faded", 0, differing)
    }

    /**
     * The longest unbroken stretch of dark ink along any row of a cover's label: the label stands in the lower half,
     * clear of the spine at the start (12 dp of ink) and of the cover's outline at the other edge.
     */
    private fun longestInkRun(cover: PixelMap): Int {
        var longest = 0
        for (y in cover.height * 56 / 100 until cover.height * 78 / 100) {
            var run = 0
            for (x in cover.width * 12 / 100 until cover.width * 95 / 100) {
                run = if (cover[x, y].luminance() < 0.3f) run + 1 else 0
                longest = maxOf(longest, run)
            }
        }
        return longest
    }

    /** An empty book's label is a dashed, pale outline, as every empty place in the app is; a full one's is solid ink. */
    @Test
    fun an_empty_books_label_is_dashed() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = threeNoteCookie), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        val full = coverPixels("Cookie, 3 notes")
        val empty = coverPixels("Cupcake, empty")
        assertTrue("a full book's label has a solid outline, ${longestInkRun(full)} of ${full.width} px", longestInkRun(full) > full.width / 3)
        assertTrue("an empty book's label has no solid outline, ${longestInkRun(empty)} of ${empty.width} px", longestInkRun(empty) < empty.width / 10)
    }

    /**
     * A book with only a piano shows the piano's picture on its label where the bubbles go (since 2026-12-10, the user's
     * pick A), in the label's solid outline: the picture's dark ink stands in the label's middle, where an empty label of
     * that outline had none.
     */
    @Test
    fun a_book_with_only_a_piano_shows_the_piano_on_its_label() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = pianoCookie), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        val cover = coverPixels("Cookie, piano")
        assertTrue("a solid outline, ${longestInkRun(cover)} of ${cover.width} px", longestInkRun(cover) > cover.width / 3)
        val labelTop = (cover.height * 56 / 100 until cover.height * 78 / 100).first { y ->
            (cover.width * 12 / 100 until cover.width * 95 / 100).count { x -> cover[x, y].luminance() < 0.3f } > cover.width / 3
        }
        var ink = 0
        for (y in labelTop + cover.height * 2 / 100 until labelTop + cover.height * 7 / 100) {
            for (x in cover.width * 45 / 100 until cover.width * 60 / 100) if (cover[x, y].luminance() < 0.3f) ink++
        }
        assertTrue("the piano's ink in the label's middle ($ink px)", ink > 20)
    }

    // ---- The phone's Back ----

    @Test
    fun back_leaves_the_app_on_the_first_screen_and_leaves_writing_as_ok_does() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        assertFalse("nothing is open, so Back is the phone's", back.taken(compose))
        compose.runOnIdle { shown.view = FluteView.WRITING }
        back.press(compose)
        assertEquals(listOf(WriteDone.BACK), writeDones)
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
    }

    @Test
    fun back_closes_the_speed_panel_as_ok_does() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").performClick()
        back.press(compose)
        assertEquals(1, speedDones)
        // Since 2026-12-10 the panel closes to the first screen, where its knob is.
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        assertFalse("the panel is closed, so Back is the phone's again", back.taken(compose))
    }

    @Test
    fun back_closes_an_open_wheel_before_the_speed_panel() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").performClick()
        compose.onNodeWithText("120").performClick()
        compose.onNodeWithText("119").assertIsDisplayed()
        back.press(compose)
        compose.onNodeWithText("119").assertDoesNotExist()
        assertEquals(0, speedDones)
        compose.onNodeWithContentDescription("Tempo ring, drag around it to change the speed").assertIsDisplayed()
        back.press(compose)
        assertEquals(1, speedDones)
    }

    @Test
    fun back_closes_the_shelf_on_the_open_book() {
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = threeNoteCookie), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        back.press(compose)
        assertEquals(listOf(0), chosenBooks)
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists() // the shelf closes to the first screen (since 2026-12-10)
        assertFalse(back.taken(compose))
    }

    @Test
    fun back_is_not_now_on_the_microphone_card() {
        show(FluteUiState(score = score(twoNotes), micDenied = true))
        back.press(compose)
        assertEquals(1, micDismissals)
    }

    @Test
    fun back_stops_a_tune_that_runs() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)))
        back.press(compose)
        assertEquals(1, stops)
    }

    @Test
    fun the_shelf_survives_re_creation() {
        val restoration = StateRestorationTester(compose)
        show(FluteUiState(), restoration = restoration, view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription("Lollipop, open now").assertExists()
        compose.onNodeWithContentDescription("Flute keys").assertDoesNotExist()
    }

    @Test
    fun the_shelf_speaks_croatian() {
        show(FluteUiState(books = threeNoteCookie), locale = Locale.forLanguageTag("hr"), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Pjesmica: Lizalica, dodirni za promjenu").performClick()
        compose.onNodeWithContentDescription("Lizalica, otvorena pjesmica").assertExists()
        compose.onNodeWithContentDescription("Keks, 3 note").assertExists()
        compose.onNodeWithContentDescription("Muffin, prazna pjesmica").assertExists()
    }

    @Test
    fun the_shelf_fits_a_short_phone_without_scrolling() {
        // 470 dp is about what a 360 x 640 dp phone leaves the tab: above the shelf's minimum, so all six show.
        show(FluteUiState(books = threeNoteCookie), height = 470.dp, view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        compose.onNodeWithContentDescription("Lollipop, open now").assertIsDisplayed()
        compose.onNodeWithContentDescription("Candy, empty").assertIsDisplayed()
    }

    @Test
    fun the_shelf_reaches_its_last_book_on_a_short_screen() {
        // Below the shelf's minimum the books keep their height and the shelf scrolls.
        show(FluteUiState(books = threeNoteCookie), height = 340.dp, view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        compose.onNodeWithContentDescription("Candy, empty").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun tapping_the_knob_opens_the_drums_stage_in_place_and_ok_brings_the_tune_back() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER)))), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").performClick()
        assertEquals(1, speedOpens)
        compose.onNodeWithContentDescription("Tempo ring, drag around it to change the speed").assertIsDisplayed()
        compose.onNodeWithContentDescription("Beats in a bar: 4").assertIsDisplayed()
        compose.onNodeWithText("OK").assertIsDisplayed()
        compose.onNodeWithContentDescription("Flute keys").assertDoesNotExist()
        compose.onNodeWithText("Play").assertDoesNotExist()
        compose.onNodeWithContentDescription("Erase the last note").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your tune, 1 note").assertDoesNotExist()

        compose.onNodeWithContentDescription("More beats").performClick()
        assertEquals(TimeSignature.FIVE_FOUR, chosenSignature)
        compose.onNodeWithContentDescription("Duck").performClick()
        assertEquals(80, chosenBpm)

        compose.onNodeWithText("OK").performClick()
        assertEquals(1, speedDones)
        compose.onNodeWithContentDescription("Tempo ring, drag around it to change the speed").assertDoesNotExist()
        // Since 2026-12-10 OK brings the first screen back, where the knob is: the tune and Play, no keys.
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        compose.onNodeWithText("Play").assertIsDisplayed()
        compose.onNodeWithContentDescription("Your tune, 1 note").assertExists()
        compose.onNodeWithContentDescription("Speed: Duck, tap to change").assertIsDisplayed()
    }

    @Test
    fun the_speed_panel_shows_while_the_view_is_speed() {
        // The screen is the view model's since 2026-12-10, which outlives a re-creation: the panel shows while it says so.
        val restoration = StateRestorationTester(compose)
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER)))), restoration = restoration, view = FluteView.SPEED)
        compose.onNodeWithContentDescription("Tempo ring, drag around it to change the speed").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription("Tempo ring, drag around it to change the speed").assertIsDisplayed()
        compose.onNodeWithText("OK").assertIsDisplayed()
    }

    @Test
    fun the_speed_panel_fits_a_short_screen() {
        // Short, but above the drum's 420 dp minimum, so the panel does not scroll: the ring shrinks.
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER)))), height = 500.dp, view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").performClick()
        compose.onNodeWithText("OK").assertIsDisplayed()
        val ring = compose.onNodeWithContentDescription("Tempo ring, drag around it to change the speed")
        ring.assertIsDisplayed()
        assertTrue("the ring should shrink below 304 dp on a short screen, was ${ring.getBoundsInRoot().height}", ring.getBoundsInRoot().height < 304.dp)
    }

    // ---- Your turn ----

    private val twoNotes = listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER))

    @Test
    fun your_turn_sits_beside_play_and_needs_a_note() {
        show(FluteUiState(score = score(listOf(rest(HoldLength.QUARTER)))), view = FluteView.FIRST)
        compose.onNodeWithText("Play").assertIsEnabled()
        compose.onNodeWithText("Listen to me").assertIsDisplayed()
        compose.onNodeWithText("Listen to me").assertIsNotEnabled()
        val play = compose.onNodeWithText("Play").getBoundsInRoot()
        val yourTurn = compose.onNodeWithText("Listen to me").getBoundsInRoot()
        val page = compose.onNodeWithTag(FLUTE_PAGE_TAG).getBoundsInRoot()
        assertTrue("Your turn $yourTurn should sit right of Play $play", yourTurn.left >= play.right)
        assertEquals("both big buttons share the height", play.height, yourTurn.height)
        assertTrue("both big buttons share the width: $play $yourTurn", abs((play.width - yourTurn.width).value) <= 1f)
        assertTrue(
            "Play $play and Your turn $yourTurn should span the page's width $page",
            abs((play.left - page.left).value) <= 1f && abs((yourTurn.right - page.right).value) <= 1f,
        )
        state.value = state.value.copy(score = score(twoNotes))
        compose.onNodeWithText("Listen to me").assertIsEnabled()
        compose.onNodeWithText("Listen to me").performClick()
        assertEquals(1, yourTurns)
    }

    @Test
    fun while_the_tune_runs_the_keys_and_the_sponge_are_gone_and_stop_is_wide() {
        show(FluteUiState(score = score(twoNotes), playing = Playing(0)))
        fun checkRunning() {
            compose.onNodeWithText("Stop").assertIsDisplayed()
            compose.onNodeWithText("Play").assertDoesNotExist()
            compose.onNodeWithText("Listen to me").assertDoesNotExist()
            compose.onNodeWithContentDescription("Flute keys").assertDoesNotExist()
            compose.onNodeWithContentDescription("Erase the last note").assertDoesNotExist()
            val stop = compose.onNodeWithText("Stop").getBoundsInRoot()
            val root = compose.onRoot().getBoundsInRoot()
            assertTrue("Stop $stop should span the row of $root", stop.width > root.width * 0.8f)
        }
        checkRunning()
        compose.onNodeWithText("Stop").performClick()
        assertEquals(1, stops)
        state.value = FluteUiState(score = score(twoNotes), listening = Listening(index = 0))
        checkRunning()
        compose.onNodeWithText("Stop").performClick()
        assertEquals(2, stops)
        assertEquals(0, playToggles)
    }

    @Test
    fun the_staff_grows_while_the_tune_runs() {
        show(FluteUiState(score = score(twoNotes)), height = 653.dp)
        val rest = compose.onNodeWithContentDescription("Your tune, 2 notes").getBoundsInRoot()
        // The writing staff's box is the released 257 on every phone since 2026-12-10 (call 6); 292 on the A55 before.
        val box = TuneStaffHeight
        assertTrue("at rest the staff is ${rest.height}, expected $box", abs((rest.height - box).value) <= 1f)
        state.value = state.value.copy(listening = Listening(index = 0))
        val running = compose.onNodeWithContentDescription("Your tune, 2 notes").getBoundsInRoot()
        val expected = tuneStaffHeight(RunningStaffScale)
        assertTrue("running the staff is ${running.height}, expected $expected", abs((running.height - expected).value) <= 1f)
    }

    /**
     * What a Galaxy A55 with three navigation buttons leaves the tab, about 652 dp (2026-11-10): the
     * stage, the keys and the Play row needed 642 of it (610 since 2026-11-18). The height check counted 664, so that phone
     * was laid out as one too short: its spare height lay under the Play row instead of round the
     * keys, and Stop stood 100 dp over Play's place. Since 2026-12-10 the writing screen gives the spare height to the
     * keys, and Stop still stands where the first screen's Play was.
     */
    @Test
    fun a_phone_that_only_just_holds_the_tab_is_laid_out_like_a_taller_one() {
        show(FluteUiState(score = score(twoNotes)), height = 652.dp)
        val keys = compose.onNodeWithContentDescription("Flute keys").getBoundsInRoot()
        // Since 2026-12-10 the writing box stays 257 and the keys take everything the tab has under it (call 6).
        val expected = 652.dp - (20.dp + 48.dp + 14.dp + 32.dp + TuneStaffHeight + 14.dp)
        assertTrue("the keys' room should take the spare height: ${keys.height}, expected $expected", abs((keys.height - expected).value) <= 1f)
        compose.runOnIdle { shown.view = FluteView.FIRST }
        val play = compose.onNodeWithText("Play").getBoundsInRoot()
        state.value = state.value.copy(listening = Listening(index = 0))
        val stop = compose.onNodeWithText("Stop").getBoundsInRoot()
        assertTrue("Stop ($stop) should stand where Play ($play) was", abs((stop.bottom - play.bottom).value) <= 1f)
    }

    @Test
    fun marks_and_the_note_heard_read_on_the_staff() {
        show(FluteUiState(score = score(twoNotes), marks = mapOf(0 to StepMark.FIRST_TRY), listening = Listening(index = 1)))
        compose.onNodeWithContentDescription("C4, 1 beat, got it").assertExists()
        compose.onNodeWithContentDescription("G4, 1 beat").assertExists() // the note whose time it is: nothing earned yet
        state.value = state.value.copy(listening = Listening(index = 1, wrong = WrongNote(index = 1, midi = 69)))
        compose.onNodeWithContentDescription("G4, 1 beat, heard A4").assertExists()
        state.value = state.value.copy(listening = null, marks = mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.RETRY))
        compose.onNodeWithContentDescription("C4, 1 beat, got it").assertExists()
        compose.onNodeWithContentDescription("G4, 1 beat, got it after a retry").assertExists()
        compose.onNodeWithContentDescription("Flute keys").assertExists()
    }

    /**
     * The pixels of the marks row under the first beat of a captured step: where its star, the
     * note heard or the listening dots are drawn, the step's last [StaffGeometry.MARKS_HEIGHT] (the row is its foot, under
     * any room over the staff, which at rest moves everything down) and [StaffGeometry.BEAT_WIDTH] wide, at the running
     * scale (or [s], 1 at rest).
     */
    /** The marks row under a step, [signRoom] dp in when the step carries a sign (its row stands right of the sign's room). */
    private fun marksRow(step: PixelMap, s: Float = RunningStaffScale, signRoom: Float = 0f): List<Color> {
        val density = compose.density
        val top = maxOf(0, step.height - with(density) { (StaffGeometry.MARKS_HEIGHT * s).dp.roundToPx() })
        val left = with(density) { (signRoom * s).dp.roundToPx() }
        val right = minOf(step.width, left + with(density) { (StaffGeometry.BEAT_WIDTH * s).dp.roundToPx() })
        return (left until right).flatMap { x -> (top until step.height).map { y -> step[x, y] } }
    }

    private fun Color.near(other: Color) = abs(red - other.red) + abs(green - other.green) + abs(blue - other.blue) < 0.15f

    /**
     * In silence nothing stands under the note whose time it is: the grey dots there went with the run that waited at
     * each note (2026-11-27); the dots now stand only under a step marked "not heard". The note heard now is
     * [the_note_heard_now_stands_under_the_note_whose_time_it_is].
     */
    @Test
    fun in_silence_nothing_stands_under_the_note_whose_time_it_is() {
        needsDevice()
        show(FluteUiState(score = score(twoNotes), marks = mapOf(0 to StepMark.FIRST_TRY), listening = Listening(index = 1)))
        val due = compose.onNodeWithContentDescription("G4, 1 beat")
        val silent = marksRow(due.captureToImage().toPixelMap())
        val card = silent.first()
        assertTrue("in silence the row under the note whose time it is holds no dots", silent.count { !it.near(card) } <= silent.size / 20)
        state.value = state.value.copy(listening = Listening(index = 1, heardNow = 69))
        compose.onNodeWithContentDescription("G4, 1 beat").assertExists() // a screen reader is not told of the passing note
        state.value = state.value.copy(listening = null)
        val rest = marksRow(compose.onNodeWithContentDescription("G4, 1 beat").captureToImage().toPixelMap(), s = 1f)
        assertTrue("at rest the row under a step with no mark is empty", rest.all { it.near(rest.first()) })
    }

    @Test
    fun the_staff_keeps_the_note_just_played_in_view_before_the_lit_one() {
        // Thirty quarter notes, far more than the running staff shows at once, so the lit one lands mid-tune.
        val tune = MutableList(30) { note(if (it % 2 == 0) 60 else 62, HoldLength.QUARTER) }
        tune[18] = note(84, HoldLength.QUARTER) // C6: the note before the one just played
        tune[19] = note(83, HoldLength.QUARTER) // B5: just played, with its star
        tune[20] = note(81, HoldLength.QUARTER) // A5: its time now
        show(FluteUiState(score = score(tune), marks = mapOf(19 to StepMark.FIRST_TRY), listening = Listening(index = 20)))
        val line = hasAnyAncestor(hasContentDescription("Your tune, 30 notes"))
        assertWhollyShown(hasContentDescription("B5, 1 beat, got it") and line)
        assertWhollyShown(hasContentDescription("A5, 1 beat") and line)
        assertNotWhollyShown(hasContentDescription("C6, 1 beat") and line)
    }

    /** The one node matching [matcher] is on screen with none of it clipped away by the staff's edge. */
    private fun assertWhollyShown(matcher: SemanticsMatcher) {
        val node = compose.onNode(matcher).fetchSemanticsNode()
        assertTrue("${matcher.description}: ${node.boundsInRoot} shows less than its ${node.size}", node.boundsInRoot.width >= node.size.width - 1f)
    }

    /** No node matching [matcher] is on screen in full: a step scrolled off the staff may still exist, unplaced or clipped to a sliver. */
    private fun assertNotWhollyShown(matcher: SemanticsMatcher) {
        val whole = compose.onAllNodes(matcher).fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced && it.boundsInRoot.width >= it.size.width - 1f }
        assertTrue("${matcher.description} is wholly on screen", whole.isEmpty())
    }

    @Test
    fun the_advice_line_speaks_only_while_the_sound_is_unclear() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0, hearing = Hearing.LOUD_UNCLEAR)))
        compose.onNodeWithText("🎵 Play one long, clear note").assertIsDisplayed()
        state.value = state.value.copy(listening = Listening(index = 0, hearing = Hearing.QUIET_UNCLEAR))
        compose.onNodeWithText("📱 Come closer to the phone").assertIsDisplayed()
        state.value = state.value.copy(listening = Listening(index = 0))
        compose.onNodeWithText("📱 Come closer to the phone").assertDoesNotExist()
        compose.onNodeWithText("🎵 Play one long, clear note").assertDoesNotExist()
        state.value = FluteUiState(score = score(twoNotes), playing = Playing(0))
        compose.onNodeWithText("🎵 Play one long, clear note").assertDoesNotExist()
    }

    /** A faded button's shadow, [depth] deep, must show right down under the middle of its bottom edge. */
    private fun assertWholeShadowUnder(button: SemanticsNodeInteraction, depth: Dp) {
        val bounds = button.getBoundsInRoot()
        val screen = compose.onRoot().captureToImage().toPixelMap()
        val pixels = { dp: Dp -> with(compose.density) { dp.toPx() }.roundToInt() }
        val x = pixels((bounds.left + bounds.right) / 2)
        val shadow = screen[x, pixels(bounds.bottom + depth - 1.dp)]
        val under = screen[x, pixels(bounds.bottom + depth + 3.dp)]
        assertTrue(
            "the shadow's last row $shadow should be darker than what is under it $under",
            shadow.luminance() < under.luminance() - 0.1f,
        )
    }

    @Test
    fun the_faded_knob_and_book_keep_their_whole_shadow_while_the_tune_runs() {
        needsDevice()
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)))
        assertWholeShadowUnder(compose.onNodeWithContentDescription("Speed: Rabbit, tap to change"), 5.dp)
        assertWholeShadowUnder(compose.onNodeWithContentDescription("Tune: Lollipop, tap to change"), 5.dp)
    }

    @Test
    fun the_faded_keys_and_buttons_of_an_empty_tune_keep_their_whole_shadow() {
        needsDevice()
        show(FluteUiState())
        assertWholeShadowUnder(compose.onNodeWithContentDescription("Erase the last note"), 5.dp)
        compose.runOnIdle { shown.view = FluteView.FIRST }
        assertWholeShadowUnder(compose.onNodeWithText("Play"), 8.dp)
        assertWholeShadowUnder(compose.onNodeWithText("Listen to me"), 8.dp)
    }

    @Test
    fun the_knob_is_inert_while_the_tune_runs() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)), view = FluteView.FIRST)
        val knob = compose.onNodeWithContentDescription("Speed: Rabbit, tap to change")
        knob.assertIsDisplayed()
        knob.assertIsNotEnabled()
        knob.performClick()
        assertEquals(0, speedOpens)
        state.value = FluteUiState(score = score(twoNotes))
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").assertIsEnabled()
    }

    @Test
    fun a_denied_microphone_shows_the_card_with_a_way_back() {
        show(FluteUiState(score = score(twoNotes), micDenied = true), view = FluteView.FIRST)
        compose.onNodeWithText("Can I listen?").assertIsDisplayed()
        compose.onNodeWithText("Yes").assertIsDisplayed()
        // Settings leaves the app, so it waits until the phone will not ask again.
        compose.onNodeWithText("Settings").assertDoesNotExist()
        compose.onNodeWithText("Not now").assertIsDisplayed()
        compose.onNodeWithContentDescription("Flute keys").assertDoesNotExist()
        compose.onNodeWithText("Play").assertDoesNotExist()
        compose.onNodeWithText("Listen to me").assertDoesNotExist()
        compose.onNodeWithText("Yes").performClick()
        assertEquals(1, micRequests)
        state.value = state.value.copy(micBlocked = true)
        compose.onNodeWithText("Settings").performClick()
        assertEquals(1, settingsOpens)
        compose.onNodeWithText("Not now").performClick()
        assertEquals(1, micDismissals)
        state.value = state.value.copy(micDenied = false)
        // Since 2026-12-10 the card goes back to the first screen, where Listen to me was pressed.
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        compose.onNodeWithText("Listen to me").assertIsDisplayed()
    }

    @Test
    fun croatian_mic_card() {
        show(FluteUiState(score = score(twoNotes), micDenied = true, micBlocked = true), Locale.forLanguageTag("hr"))
        compose.onNodeWithText("Smijem li slušati?").assertIsDisplayed()
        compose.onNodeWithText("Da").assertIsDisplayed()
        compose.onNodeWithText("Postavke").assertIsDisplayed()
        compose.onNodeWithText("Ne sad").assertIsDisplayed()
    }

    // ---- The room under the stage while the flute listens (the user's "3C" of 2026-11-10) ----

    /**
     * After a wrong note the room shows how the wanted note is fingered, with "Check your fingers", between the
     * stage and Stop and as wide as the stage, until the right note is played.
     */
    @Test
    fun a_wrong_note_brings_the_wanted_notes_fingering() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0, wrong = WrongNote(0, 64))))
        val fingering = compose.onNodeWithContentDescription("Fingering for C4").assertIsDisplayed().getBoundsInRoot()
        compose.onNodeWithText("👀 Check your fingers").assertIsDisplayed()
        compose.onNodeWithText("🪈 Get ready: C4").assertDoesNotExist()
        val staff = compose.onNodeWithContentDescription("Your tune, 2 notes").getBoundsInRoot()
        val stop = compose.onNodeWithText("Stop").getBoundsInRoot()
        val line = compose.onNodeWithText("👀 Check your fingers").getBoundsInRoot()
        assertTrue("the fingering $fingering stands under the staff $staff", fingering.top >= staff.bottom)
        assertTrue("the line $line stands under the fingering $fingering and over Stop $stop", line.top >= fingering.bottom && line.bottom <= stop.top)
        assertTrue("the fingering is ${fingering.width} wide", fingering.width > 300.dp)
        state.value = FluteUiState(score = score(twoNotes), listening = Listening(index = 1), marks = mapOf(0 to StepMark.RETRY))
        compose.onNodeWithContentDescription("Fingering for C4").assertDoesNotExist()
        compose.onNodeWithText("👀 Check your fingers").assertDoesNotExist()
    }

    @Test
    fun playing_the_tune_back_asks_for_nothing() {
        show(FluteUiState(score = score(twoNotes), playing = Playing(0)))
        compose.onNodeWithText("🪈 Get ready: C4").assertDoesNotExist()
        compose.onNodeWithContentDescription("Fingering for C4").assertDoesNotExist()
    }

    /** A note let go too early: the line asks to hold it longer, and no fingering shows, the fingers were right (2026-11-11). */
    @Test
    fun a_note_let_go_too_early_asks_to_hold_it_longer_with_no_fingering() {
        val running = Listening(index = 0)
        show(FluteUiState(score = score(twoNotes), listening = running.copy(remark = StepMark.SHORT)))
        compose.onNodeWithText("⏳ Too short, hold longer").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fingering for C4").assertDoesNotExist()
        compose.onNodeWithText("🪈 Get ready: C4").assertDoesNotExist()
        state.value = FluteUiState(score = score(twoNotes), listening = running)
        compose.onNodeWithText("⏳ Too short, hold longer").assertDoesNotExist()
    }

    @Test
    fun the_listening_room_speaks_croatian() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0, countIn = true)), Locale.forLanguageTag("hr"))
        compose.onNodeWithText("🪈 Pripremi se: c1").assertIsDisplayed()
        state.value = FluteUiState(score = score(twoNotes), listening = Listening(index = 0, wrong = WrongNote(0, 64)))
        compose.onNodeWithContentDescription("Grif za c1").assertIsDisplayed()
        compose.onNodeWithText("👀 Provjeri prste").assertIsDisplayed()
        state.value = FluteUiState(score = score(twoNotes), listening = Listening(index = 0, remark = StepMark.SHORT))
        compose.onNodeWithText("⏳ Prekratko, drži dulje").assertIsDisplayed()
    }

    /** The guess says maybe (2026-11-13): out of air for a note that faded. A note blown high has the tuner's words, and no fingering: the fingers were right (2026-11-14). */
    @Test
    fun the_why_lines_say_maybe_in_both_languages() {
        val faded = Listening(index = 0, remark = StepMark.SHORT, faded = true)
        val high = Listening(index = 0, pitch = Pitch.HIGH)
        show(FluteUiState(score = score(twoNotes), listening = faded))
        compose.onNodeWithText("😮‍💨 Maybe out of air? Big breath first").assertIsDisplayed()
        state.value = FluteUiState(score = score(twoNotes), listening = high)
        compose.onNodeWithText("⬇️ A little lower").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fingering for C4").assertDoesNotExist() // the fingers were right
    }

    @Test
    fun the_why_lines_speak_croatian() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0, remark = StepMark.SHORT, faded = true)), Locale.forLanguageTag("hr"))
        compose.onNodeWithText("😮‍💨 Možda nema zraka? Udahni").assertIsDisplayed()
        state.value = FluteUiState(score = score(twoNotes), listening = Listening(index = 0, pitch = Pitch.HIGH))
        compose.onNodeWithText("⬇️ Malo niže").assertIsDisplayed()
    }

    // ---- Feedback, not stars (2026-11-14) ----

    @Test
    fun a_note_blown_high_or_low_has_the_tuners_words_and_no_fingering() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0, heardNow = 60, pitch = Pitch.HIGH)))
        compose.onNodeWithText("⬇️ A little lower").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fingering", substring = true).assertDoesNotExist()
        state.value = state.value.copy(listening = Listening(index = 0, heardNow = 60, pitch = Pitch.LOW))
        compose.onNodeWithText("⬆️ A little higher").assertIsDisplayed()
    }

    @Test
    fun the_marks_say_what_each_note_was() {
        val three = listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER), note(69, HoldLength.QUARTER))
        show(FluteUiState(score = score(three), marks = mapOf(0 to StepMark.HIGH, 1 to StepMark.LOW, 2 to StepMark.SHORT)))
        compose.onNodeWithContentDescription("C4, 1 beat, too high").assertExists()
        compose.onNodeWithContentDescription("G4, 1 beat, too low").assertExists()
        compose.onNodeWithContentDescription("A4, 1 beat, let go too early").assertExists()
    }

    // ---- Your turn on the beat (2026-11-27): ⬅️ ➡️, the heard note and the dots, the lines, the bell ----

    private val threeNotes = listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER), note(64, HoldLength.QUARTER))

    /** A run on the beat whose time is at step [index]; the tick's place is there too ([ticked]). */
    private fun onBeat(index: Int, heardNow: Int? = null, countIn: Boolean = false) =
        Listening(index = index, countIn = countIn, heardNow = heardNow)

    @Test
    fun early_and_late_show_their_arrows_under_the_note() {
        show(FluteUiState(score = score(twoNotes), marks = mapOf(0 to StepMark.EARLY, 1 to StepMark.LATE)))
        compose.onNodeWithContentDescription("C4, 1 beat, too early").assertExists()
        compose.onNodeWithContentDescription("G4, 1 beat, too late").assertExists()
    }

    @Test
    fun early_and_late_draw_their_arrows_in_the_marks_row() {
        needsDevice()
        show(FluteUiState(score = score(twoNotes), marks = mapOf(0 to StepMark.EARLY, 1 to StepMark.LATE)))
        for (description in listOf("C4, 1 beat, too early", "G4, 1 beat, too late")) {
            val row = marksRow(compose.onNodeWithContentDescription(description).captureToImage().toPixelMap(), s = 1f)
            assertTrue("$description: an arrow should be drawn in the marks row", row.count { !it.near(row.first()) } > row.size / 20)
        }
    }

    @Test
    fun another_note_is_said_after_the_run() {
        show(FluteUiState(score = score(twoNotes), marks = mapOf(1 to StepMark.OTHER), heardInstead = mapOf(1 to 65)))
        compose.onNodeWithContentDescription("G4, 1 beat, another note").assertExists()
    }

    @Test
    fun another_note_shows_the_note_that_was_heard_after_the_run_too() {
        needsDevice()
        show(FluteUiState(score = score(twoNotes), marks = mapOf(1 to StepMark.OTHER), heardInstead = mapOf(1 to 65)))
        val row = marksRow(compose.onNodeWithContentDescription("G4, 1 beat, another note").captureToImage().toPixelMap(), s = 1f)
        val f = noteColor(65)
        assertTrue("F4 heard instead should fill a bubble under G4", row.count { it.near(f) } > row.size / 3)
    }

    @Test
    fun nothing_is_said_as_not_heard() {
        show(FluteUiState(score = score(twoNotes), marks = mapOf(1 to StepMark.NOTHING)))
        compose.onNodeWithContentDescription("G4, 1 beat, not heard").assertExists()
    }

    @Test
    fun nothing_shows_the_dots() {
        needsDevice()
        show(FluteUiState(score = score(twoNotes), marks = mapOf(1 to StepMark.NOTHING)))
        val row = marksRow(compose.onNodeWithContentDescription("G4, 1 beat, not heard").captureToImage().toPixelMap(), s = 1f)
        val card = row.first()
        assertTrue("the listening dots' ring should be drawn, not nothing", row.count { !it.near(card) } > row.size / 20)
        assertTrue("grey dots, not a note's bubble", row.none { it.near(noteColor(67)) })
    }

    @Test
    fun the_note_heard_now_stands_under_the_note_whose_time_it_is() {
        needsDevice()
        show(FluteUiState(score = score(threeNotes), marks = mapOf(0 to StepMark.FIRST_TRY), listening = onBeat(2, heardNow = 64)))
        val step = compose.onNodeWithContentDescription("E4, 1 beat").captureToImage().toPixelMap()
        val e = noteColor(64)
        val row = marksRow(step)
        assertTrue("the E heard now should fill a bubble under the note whose time it is", row.count { it.near(e) } > row.size / 3)
        val other = marksRow(compose.onNodeWithContentDescription("G4, 1 beat").captureToImage().toPixelMap())
        assertTrue("no bubble under the step before", other.none { it.near(e) })
    }

    @Test
    fun the_line_says_wait_for_the_tick_and_a_little_sooner() {
        show(FluteUiState(score = score(twoNotes), listening = onBeat(1).copy(remark = StepMark.EARLY), marks = mapOf(0 to StepMark.EARLY)))
        compose.onNodeWithText("⬅️ Wait for the tick").assertIsDisplayed()
        state.value = state.value.copy(listening = onBeat(1).copy(remark = StepMark.LATE), marks = mapOf(0 to StepMark.LATE))
        compose.onNodeWithText("➡️ A little sooner").assertIsDisplayed()
    }

    /** With a screen reader the running tune's line speaks up by itself, in words without its emoji (2026-12-02). */
    @Test
    fun the_running_line_is_said_to_a_screen_reader_without_its_emoji() {
        show(FluteUiState(score = score(twoNotes), listening = onBeat(0, countIn = true)))
        compose.assertAnnounced("🪈 Get ready: C4", said = "Get ready: C4")
        state.value = state.value.copy(listening = Listening(index = 0, hearing = Hearing.QUIET_UNCLEAR))
        compose.assertAnnounced("📱 Come closer to the phone", said = "Come closer to the phone")
        state.value = state.value.copy(listening = onBeat(1).copy(finishing = true, often = Often.LATE))
        compose.assertAnnounced("➡️ Often late. Try a slower speed", said = "Often late. Try a slower speed")
    }

    /**
     * Through a run the line is one line whose words change, never a line taken away and another put in its place: a
     * screen reader is told only of a change to a line it knows (the final review of 2026-12-02 found "Get ready", the
     * remarks and the ended run's line were two lines, and the ended run's was never said).
     */
    @Test
    fun the_running_line_stays_one_line_through_the_run() {
        show(FluteUiState(score = score(twoNotes), listening = onBeat(0, countIn = true)))
        val first = runningLineId()
        state.value = state.value.copy(listening = Listening(index = 0, hearing = Hearing.QUIET_UNCLEAR))
        compose.waitForIdle()
        assertEquals("from Get ready to a remark", first, runningLineId())
        state.value = state.value.copy(listening = onBeat(1).copy(finishing = true, often = Often.LATE))
        compose.waitForIdle()
        assertEquals("from a remark to the ended run's line", first, runningLineId())
    }

    /** The running line's spoken layer, found by its live region whatever it says. */
    private fun runningLineId(): Int = compose.onNode(
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
        useUnmergedTree = true,
    ).fetchSemanticsNode().id

    @Test
    fun the_ended_runs_line() {
        val ended = onBeat(1).copy(finishing = true, often = Often.LATE)
        show(FluteUiState(score = score(twoNotes), listening = ended, marks = mapOf(0 to StepMark.LATE, 1 to StepMark.LATE)))
        compose.onNodeWithText("➡️ Often late. Try a slower speed").assertIsDisplayed()
        compose.onNodeWithText("Stop").assertIsDisplayed()
        state.value = state.value.copy(listening = ended.copy(often = Often.EARLY))
        compose.onNodeWithText("⬅️ Often early. Wait for the tick").assertIsDisplayed()
        state.value = state.value.copy(listening = ended.copy(often = Often.MISSED))
        compose.onNodeWithText("🐢 Try a slower speed").assertIsDisplayed()
    }

    @Test
    fun the_ended_runs_line_speaks_croatian() {
        val ended = onBeat(1).copy(finishing = true, often = Often.LATE)
        show(FluteUiState(score = score(twoNotes), listening = ended), Locale.forLanguageTag("hr"))
        compose.onNodeWithText("➡️ Često kasniš. Probaj sporije").assertIsDisplayed()
        state.value = state.value.copy(listening = ended.copy(often = Often.EARLY))
        compose.onNodeWithText("⬅️ Često žuriš. Pričekaj otkucaj").assertIsDisplayed()
        state.value = state.value.copy(listening = ended.copy(often = Often.MISSED))
        compose.onNodeWithText("🐢 Probaj sporije").assertIsDisplayed()
    }

    @Test
    fun the_longest_line_stays_whole_in_croatian_at_the_largest_text_on_a_narrow_phone() {
        state = mutableStateOf(FluteUiState(score = score(twoNotes), listening = onBeat(1).copy(finishing = true, often = Often.LATE)))
        compose.setContent {
            LocaleProvider(Locale.forLanguageTag("hr")) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    Box(Modifier.width(360.dp)) {
                        FluteContent(state = state.value.ticked(), metronome = MetronomeUiState(), actions = FluteActions())
                    }
                }
            }
        }
        assertWhole("360 dp, hr, text 2", compose.onNodeWithText("➡️ Često kasniš. Probaj sporije", useUnmergedTree = true), textScale = 2f)
    }

    /** The count-in's line (since 2026-11-28, longer than "Odsviraj c1" was) at twice the text on a narrow phone. */
    @Test
    fun the_get_ready_line_stays_whole_in_croatian_at_the_largest_text_on_a_narrow_phone() {
        state = mutableStateOf(FluteUiState(score = score(twoNotes), listening = onBeat(0, countIn = true)))
        compose.setContent {
            LocaleProvider(Locale.forLanguageTag("hr")) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    Box(Modifier.width(360.dp)) {
                        FluteContent(state = state.value.ticked(), metronome = MetronomeUiState(), actions = FluteActions())
                    }
                }
            }
        }
        assertWhole("360 dp, hr, text 2", compose.onNodeWithText("🪈 Pripremi se: c1", useUnmergedTree = true), textScale = 2f)
    }

    @Test
    fun through_the_count_in_the_prompt_names_the_first_note() {
        show(FluteUiState(score = score(twoNotes), listening = onBeat(0, countIn = true)))
        compose.onNodeWithText("🪈 Get ready: C4").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fingering for C4").assertDoesNotExist()
        state.value = state.value.copy(listening = onBeat(0))
        compose.onNodeWithText("🪈 Get ready: C4").assertDoesNotExist()
        state.value = state.value.copy(listening = onBeat(1), marks = mapOf(0 to StepMark.FIRST_TRY))
        compose.onNodeWithText("🪈 Get ready: G4").assertDoesNotExist()
    }

    // ---- The count-in's stepping stones (2026-11-28): a stone a click before the tune ----

    /** A run of [twoNotes] in 4/4 with the animal on [stone] of its four, or, with none, on step [index] of the tune. */
    private fun onStone(stone: Int?, index: Int = 0) = FluteUiState(
        score = score(twoNotes), listening = onBeat(index, countIn = stone != null),
        beatPlace = Place(index, Duration.ZERO, stone = stone), beatLead = 4,
    )

    private fun animalMiddle() = compose.onNodeWithTag(WALKING_ANIMAL_TAG).getUnclippedBoundsInRoot().let { (it.left + it.right) / 2 }

    private fun firstPillMiddle() =
        compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true)[0].getUnclippedBoundsInRoot().let { (it.left + it.right) / 2 }

    private fun assertNear(what: String, expected: Dp, actual: Dp, slack: Float = 1f) =
        assertTrue("$what: expected $expected, was $actual", abs((actual - expected).value) <= slack)

    @Test
    fun in_the_lead_in_the_animal_steps_to_the_second_place_and_the_tune_comes_to_it() {
        val beat = (StaffGeometry.BEAT_WIDTH * RunningStaffScale).dp
        show(onStone(null))
        val over = firstPillMiddle() - animalMiddle() // the animal over the first note: its pill's middle is the head's, but for the pill's gap
        assertNear("the animal stands over the first note's pill", 0.dp, over, slack = 3f)
        state.value = onStone(0)
        val first = animalMiddle()
        assertNear("four stones before the first note", beat * 4, firstPillMiddle() - first - over)
        for ((stone, left) in listOf(1 to 3, 2 to 2, 3 to 1)) {
            state.value = onStone(stone)
            assertNear("stone $stone, the animal at the second place", beat, animalMiddle() - first)
            assertNear("stone $stone, $left to go", beat * left, firstPillMiddle() - animalMiddle() - over)
        }
        state.value = onStone(null)
        assertNear("beat one, the animal stays at the second place", beat, animalMiddle() - first)
        assertNear("and the first note is under it", over, firstPillMiddle() - animalMiddle())
        state.value = onStone(null, index = 1)
        val ran = firstPillMiddle()
        state.value = FluteUiState(score = score(twoNotes), playing = Playing(1))
        assertNear("after the lead-in a short tune stands where Play has it", firstPillMiddle(), ran)
    }

    /** The lead-in is the row's start padding: with one longer than the row no step is in view, and the animal still has its place. */
    @Test
    fun a_lead_in_longer_than_the_row_still_stands_the_animal_on_its_first_stone() {
        show(onStone(0))
        val first = animalMiddle()
        state.value = onStone(0).copy(beatLead = 12) // as a pickup's: the first note is past the row's end
        assertNear("the first stone is the first place", first, animalMiddle())
        state.value = onStone(1).copy(beatLead = 12)
        assertNear("a stone on", first + (StaffGeometry.BEAT_WIDTH * RunningStaffScale).dp, animalMiddle())
    }

    /**
     * Where the animal's middle stands from the row's left edge, [beats] beat's rooms after the first place, and [past]
     * dp at rest more (the 5 dp it stands further on past a bar line or a sign, so the beat before is whole in the row).
     */
    private fun assertTheAnimalIsAtPlace(what: String, tune: String, beats: Int, past: Float = 0f) {
        val row = compose.onNodeWithContentDescription(tune).getUnclippedBoundsInRoot()
        val first = (StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X) * RunningStaffScale
        assertNear(what, row.left + (first + (beats * StaffGeometry.BEAT_WIDTH + past) * RunningStaffScale).dp, animalMiddle())
    }

    /**
     * A step chosen and let go before the run (a tap on a note to hear it) keeps the staff where it is while nothing is
     * lit. On a stone nothing is lit either, and the staff must follow all the same (the final review of 2026-11-28: the
     * staff stood at the tune's end through the count-in, the animal and its stones out of the row).
     */
    @Test
    fun a_step_let_go_before_the_run_does_not_hold_the_staff_through_the_count_in() {
        val tune = List(24) { note(60, HoldLength.QUARTER) }
        fun onStoneOf(stone: Int?) = FluteUiState(
            score = score(tune), listening = onBeat(0, countIn = stone != null),
            beatPlace = Place(0, Duration.ZERO, stone = stone), beatLead = 4,
        )
        show(FluteUiState(score = score(tune)))
        state.value = state.value.copy(selected = 2)
        compose.waitForIdle()
        state.value = state.value.copy(selected = null) // the same tap again lets it go
        compose.waitForIdle()
        state.value = onStoneOf(0)
        assertTheAnimalIsAtPlace("the first stone", "Your tune, 24 notes", beats = 0)
        state.value = onStoneOf(1)
        assertTheAnimalIsAtPlace("the second stone", "Your tune, 24 notes", beats = 1)
        state.value = onStoneOf(3)
        assertTheAnimalIsAtPlace("the last stone, the row slid", "Your tune, 24 notes", beats = 1)
        state.value = onStoneOf(null)
        assertTheAnimalIsAtPlace("beat one", "Your tune, 24 notes", beats = 1)
    }

    /** The same with the step still chosen when Listen to me is tapped: the run lets it go as it begins. */
    @Test
    fun a_step_still_chosen_when_the_run_begins_does_not_hold_the_staff_either() {
        val tune = List(24) { note(60, HoldLength.QUARTER) }
        show(FluteUiState(score = score(tune), selected = 2))
        compose.waitForIdle()
        state.value = FluteUiState(
            score = score(tune), listening = onBeat(0, countIn = true), beatPlace = Place(0, Duration.ZERO, stone = 0), beatLead = 4,
        )
        assertTheAnimalIsAtPlace("the first stone", "Your tune, 24 notes", beats = 0)
        state.value = state.value.copy(beatPlace = Place(0, Duration.ZERO, stone = 2))
        assertTheAnimalIsAtPlace("the third stone, the row slid", "Your tune, 24 notes", beats = 1)
    }

    /**
     * A tune that opens with a rest: on its first note the animal never hops back (the final review of 2026-11-28: it
     * hopped back a place just as the child began to play). It keeps the second place while the row can still slide
     * (here until the first step stands at its usual place) and walks on over what is left.
     */
    @Test
    fun a_tune_that_opens_with_a_rest_never_hops_the_animal_back_on_its_first_note() {
        val tune = listOf(rest(HoldLength.QUARTER), note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER))
        fun at(stone: Int?, index: Int = 0) = FluteUiState(
            score = score(tune), listening = onBeat(1, countIn = stone != null),
            beatPlace = Place(index, Duration.ZERO, stone = stone), beatLead = 4,
        )
        show(at(3))
        assertTheAnimalIsAtPlace("the last stone", "Your tune, 2 notes", beats = 1)
        state.value = at(null)
        assertTheAnimalIsAtPlace("beat one, on the rest: it stays", "Your tune, 2 notes", beats = 1)
        state.value = at(null, index = 1)
        assertTheAnimalIsAtPlace("the first note: it stays, the row slid its last beat", "Your tune, 2 notes", beats = 1)
        state.value = at(null, index = 2)
        assertTheAnimalIsAtPlace("the last note, where the row ends: a step on", "Your tune, 2 notes", beats = 2)
    }

    // ---- While the tune runs the animal keeps the second place (2026-11-28, the child: "hard to follow animal") ----

    /** Quarters, a half, a whole, eighths, a black note and halves, then quarters enough that the row never ends under them. */
    private val mixedTune = listOf(
        note(67, HoldLength.QUARTER), note(69, HoldLength.QUARTER), note(71, HoldLength.HALF), note(72, HoldLength.WHOLE),
        note(71, HoldLength.QUARTER), note(69, HoldLength.QUARTER), note(67, HoldLength.EIGHTH), note(69, HoldLength.EIGHTH), note(70, HoldLength.QUARTER),
        note(72, HoldLength.HALF), note(71, HoldLength.HALF),
    ) + List(24) { note(if (it % 2 == 0) 60 else 62, HoldLength.QUARTER) }

    /** A run of [tune] in 4/4 as the view model shows it on click [click]: the animal where the tick put it, the ring with it. */
    private fun onClick(tune: List<LineItem>, click: Int): FluteUiState {
        val written = score(tune)
        val timetable = Timetable.of(written.line.items, Pulse(80))
        val place = timetable.placeAt(click)!!
        return FluteUiState(
            score = written, listening = onBeat(place.index, countIn = place.stone != null), beatPlace = place, beatLead = timetable.leadIn,
        )
    }

    /**
     * The child's report of 2026-11-28: mid-tune the animal walked on along a long note while the staff stood, then
     * leapt back while the staff slid a whole note at once. From the second click of the count-in to the row's end it
     * now stands at one place, the row's second, and the staff slides to it on every click.
     */
    @Test
    fun mid_tune_the_animal_keeps_the_second_place_whatever_the_notes_lengths() {
        show(onClick(mixedTune, 0))
        assertTheAnimalIsAtPlace("the first stone", "Your tune, 35 notes", beats = 0)
        // The count-in's other three clicks and the five bars of mixed lengths. On a bar's first beat (but the tune's
        // first) and on the black note, the fourth beat of bar three, it stands 5 dp further on: past the bar line or
        // the sign, so the beat before is still whole in the row.
        for (click in 1 until 4 + 20) {
            state.value = onClick(mixedTune, click)
            val beat = click - 4
            val past = if ((beat > 0 && beat % 4 == 0) || beat == 11) 5f else 0f
            assertTheAnimalIsAtPlace("click $click", "Your tune, 35 notes", beats = 1, past = past)
        }
    }

    /**
     * One motion (`walkWithStaff`): while the staff slides to the animal on a click, frame by frame, the animal does not
     * move on screen. Until 2026-11-28 it slid by a tween and the row by `animateScrollToItem`'s spring, and it swayed
     * against the staff at every click. Past a bar line it goes its 5 dp on, and never back on the way.
     */
    @Test
    fun while_the_staff_slides_the_animal_stands_still_on_screen() {
        fun whole() = compose.onNodeWithContentDescription("C5, 4 beats").getUnclippedBoundsInRoot().left
        val beat = (StaffGeometry.BEAT_WIDTH * RunningStaffScale).dp
        show(onClick(mixedTune, 4 + 2)) // the half note's first beat; the whole note after it is in view
        val still = animalMiddle()
        var staff = whole()
        val from = staff
        compose.mainClock.autoAdvance = false
        state.value = onClick(mixedTune, 4 + 3)
        var frames = 0
        repeat(40) {
            compose.mainClock.advanceTimeByFrame()
            assertNear("frame $it: the animal", still, animalMiddle(), slack = 0.6f)
            val now = whole()
            assertTrue("frame $it: the staff slides one way ($staff to $now)", now <= staff + 0.2.dp)
            if (now < staff - 0.2.dp) frames++
            staff = now
        }
        assertNear("the staff slid a beat's room", from - beat, staff)
        assertTrue("over many frames, not at once: $frames", frames >= 8)
        // The next click is the whole note's, past the bar line: the animal goes 5 dp on while the staff slides.
        state.value = onClick(mixedTune, 4 + 4)
        var animal = animalMiddle()
        repeat(40) {
            compose.mainClock.advanceTimeByFrame()
            val now = animalMiddle()
            assertTrue("frame $it: the animal goes on, never back ($animal to $now)", now >= animal - 0.2.dp)
            animal = now
        }
        compose.mainClock.autoAdvance = true
        assertNear("5 dp past the bar line", still + (5 * RunningStaffScale).dp, animal)
    }

    /** The row stops at its end: the animal walks on over the last notes, and never past the row. */
    @Test
    fun over_the_last_notes_the_animal_walks_on_to_the_rows_end() {
        val tune = List(24) { note(if (it % 2 == 0) 60 else 62, HoldLength.QUARTER) }
        show(onClick(tune, 4 + 13))
        assertTheAnimalIsAtPlace("mid-tune", "Your tune, 24 notes", beats = 1)
        val row = compose.onNodeWithContentDescription("Your tune, 24 notes").getUnclippedBoundsInRoot()
        var last = animalMiddle()
        for (click in 4 + 14 until 4 + 24) {
            state.value = onClick(tune, click)
            val now = animalMiddle()
            // Back by no more than the 5 dp it stood further on past a bar line (6.7 dp on the running staff).
            assertTrue("click $click: the animal does not go back ($last to $now)", now >= last - 7.dp)
            last = now
        }
        assertTrue("on the last note it has walked on from the second place", last > row.left + row.width / 2)
        val head = (StaffGeometry.ANIMAL_SIZE * RunningStaffScale / 2).dp
        assertTrue("and stands whole inside the row: $last of ${row.right}", last + head <= row.right)
    }

    /**
     * The leftmost node tagged [tag] that the row has placed: by place and not by order, as the row lays out a step in
     * its start padding after the ones in view, and on a phone it also composes the next step ahead of time without
     * placing it (the emulator, 2026-11-28: that one has no bounds).
     */
    private fun leftmost(tag: String): DpRect {
        val nodes = compose.onAllNodesWithTag(tag, useUnmergedTree = true)
        val at = nodes.fetchSemanticsNodes().withIndex().filter { it.value.layoutInfo.isPlaced }.minBy { it.value.positionInRoot.x }.index
        return nodes[at].getUnclippedBoundsInRoot()
    }

    private fun nameOf(step: Int) = if (step == 0) leftmost(NAME_TAG) else compose.onAllNodesWithTag(NAME_TAG, useUnmergedTree = true)[step].getUnclippedBoundsInRoot()

    /**
     * The user, 2026-11-28: "if previous tone is very long, it should show end with notes number". A whole note just
     * played has only its last beat's room left at the row's first place: its name stands there, in its pill, and what
     * it earned under it; a note a beat long slides out as it is.
     */
    @Test
    fun a_long_note_just_played_shows_its_end_with_its_name_and_what_it_earned() {
        val tune = listOf(note(72, HoldLength.WHOLE)) + List(24) { note(if (it % 2 == 0) 60 else 62, HoldLength.QUARTER) }
        val firstPlace = ((StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X) * RunningStaffScale).dp
        show(onClick(tune, 4).copy(marks = mapOf(0 to StepMark.FIRST_TRY)))
        val row = compose.onNodeWithContentDescription("Your tune, 25 notes").getUnclippedBoundsInRoot()
        fun middle(bounds: DpRect) = (bounds.left + bounds.right) / 2
        fun star() = leftmost(MARK_ROW_TAG)
        assertNear("beat one: the name under the head, under the animal", animalMiddle(), middle(nameOf(0)))
        // Its second, third and fourth beat: the name stays at the row's first place while the note slides out under it.
        for (click in 5..7) {
            state.value = onClick(tune, click).copy(marks = mapOf(0 to StepMark.FIRST_TRY))
            assertNear("click $click: the whole note's name at the row's first place", row.left + firstPlace, middle(nameOf(0)))
            assertNear("click $click: its star under the name", middle(nameOf(0)), middle(star()))
        }
        // The next note's first beat, past the bar line: the whole note's last beat's room is what is left of it.
        state.value = onClick(tune, 8).copy(marks = mapOf(0 to StepMark.FIRST_TRY))
        val pill = leftmost(NAME_PILL_TAG)
        assertTrue("the name is at its pill's end and inside it", nameOf(0).right <= pill.right + 0.5.dp && pill.right - nameOf(0).right < 3.dp)
        assertNear("its last beat's room is whole at the row's left edge, the bar line after it", row.left + (StaffGeometry.HEAD_X * RunningStaffScale).dp, middle(nameOf(0)))
        assertNear("its star still under the name", middle(nameOf(0)), middle(star()))
        assertTrue("and the name's room is all inside the row", nameOf(0).left >= row.left - 0.5.dp)
        assertTrue("the pill is the whole note's, four beats long", pill.width > (3 * StaffGeometry.BEAT_WIDTH * RunningStaffScale).dp)
    }

    @Test
    fun stop_in_the_count_in_leaves_the_writing_staff_where_it_was() {
        show(FluteUiState(score = score(twoNotes)))
        val before = firstPillMiddle()
        state.value = onStone(2)
        state.value = FluteUiState(score = score(twoNotes))
        assertNear("the first note", before, firstPillMiddle())
    }

    private fun stones() = compose.onAllNodesWithTag(LEAD_STONE_TAG, useUnmergedTree = true)

    private fun breath() = compose.onAllNodesWithTag(LEAD_BREATH_TAG, useUnmergedTree = true)

    @Test
    fun the_stones_ahead_are_the_ticks_left_and_the_breath_comes_on_the_last() {
        show(onStone(0))
        stones().assertCountEquals(4)
        breath().assertCountEquals(0)
        state.value = onStone(2) // a click was dropped: nothing behind the animal stays
        stones().assertCountEquals(2)
        breath().assertCountEquals(0)
        state.value = onStone(3)
        stones().assertCountEquals(1)
        breath().assertCountEquals(1)
        state.value = onStone(null)
        stones().assertCountEquals(0)
        breath().assertCountEquals(0)
    }

    @Test
    fun a_stone_lies_under_the_animal_and_the_breath_beside_it() {
        show(onStone(3))
        val s = RunningStaffScale
        val animal = compose.onNodeWithTag(WALKING_ANIMAL_TAG).getUnclippedBoundsInRoot()
        val stone = stones()[0].getUnclippedBoundsInRoot()
        assertNear("the stone under the animal", (animal.left + animal.right) / 2, (stone.left + stone.right) / 2)
        assertNear("at its feet", (animal.top + animal.bottom) / 2 + (13.5f * s).dp, stone.top)
        assertNear("its width", (17f * s).dp, stone.width)
        assertNear("its height", (6f * s).dp, stone.height)
        val face = breath()[0].getUnclippedBoundsInRoot()
        val staff = compose.onNodeWithContentDescription("Your tune, 2 notes").getUnclippedBoundsInRoot()
        assertNear("the breath's middle", (animal.left + animal.right) / 2 + (20.5f * s).dp, (face.left + face.right) / 2)
        assertNear("its height above the animal's middle", (animal.top + animal.bottom) / 2 - (12f * s).dp, (face.top + face.bottom) / 2)
        assertNear("its size", (16f * s).dp, face.height)
        assertTrue("inside the card: its top ${face.top} against the staff's ${staff.top}", face.top >= staff.top - 3.dp)
    }

    /**
     * The breath's picture is not cut to its box: an emoji's line is taller than its size, and a text laid out in a box
     * of that size clips itself (seen on the emulator's capture of Gate 1, 2026-11-28: the face cut at its foot).
     */
    @Test
    fun the_breath_is_drawn_whole() {
        show(onStone(3))
        val box = breath()[0].getUnclippedBoundsInRoot()
        val emoji = breath()[0].onChildren()[0].getUnclippedBoundsInRoot()
        assertTrue("the emoji's line is ${emoji.height} tall, cut to its box's ${box.height}", emoji.height > box.height)
        assertNear("it stands in the box's middle", (box.top + box.bottom) / 2, (emoji.top + emoji.bottom) / 2)
        assertNear("across too", (box.left + box.right) / 2, (emoji.left + emoji.right) / 2)
    }

    @Test
    fun the_writing_staff_draws_no_stone_and_play_none_after_its_count_in() {
        show(FluteUiState(score = score(twoNotes), beatLead = 4))
        stones().assertCountEquals(0)
        state.value = playingOn(null)
        stones().assertCountEquals(0)
        breath().assertCountEquals(0)
    }

    /** Play with the animal on [stone] of its count-in's four, or, with none, on step [index] of the tune (since 2026-11-28 Play counts in). */
    private fun playingOn(stone: Int?, index: Int = 0) =
        FluteUiState(score = score(twoNotes), playing = Playing(index, stone = stone), beatLead = 4)

    /**
     * When Play ends, the lead-in's room goes from the row in the same frame as the running staff does. The staff must go
     * from where the tune ran straight to where it is written, as it did with no count-in, and show no third place on
     * the way (the final review of 2026-11-28 asked; a probe showed the same two places with a count-in and without).
     */
    @Test
    fun the_staff_does_not_jerk_when_play_ends_after_its_count_in() {
        show(FluteUiState(score = score(twoNotes)))
        val writing = firstPillMiddle()
        state.value = playingOn(null, index = 1)
        val ran = firstPillMiddle()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { state.value = FluteUiState(score = score(twoNotes), beatLead = 4) }
        val seen = (0 until 40).map {
            compose.mainClock.advanceTimeByFrame()
            firstPillMiddle()
        }
        fun near(a: Dp, b: Dp) = abs((a - b).value) <= 1f
        assertTrue("it ends where it is written: $writing, was ${seen.last()}", near(seen.last(), writing))
        val between = seen.filterNot { near(it, ran) || near(it, writing) }.distinct()
        assertTrue("a place that is neither where it ran ($ran) nor where it is written ($writing): $between", between.isEmpty())
    }

    @Test
    fun play_counts_in_with_the_stones_the_breath_and_the_line() {
        show(playingOn(0))
        stones().assertCountEquals(4)
        compose.onNodeWithText("🪈 Get ready: C4").assertIsDisplayed()
        assertTheAnimalIsAtPlace("the first stone", "Your tune, 2 notes", beats = 0)
        state.value = playingOn(3)
        stones().assertCountEquals(1)
        breath().assertCountEquals(1)
        assertTheAnimalIsAtPlace("the last stone", "Your tune, 2 notes", beats = 1)
        state.value = playingOn(null)
        stones().assertCountEquals(0)
        breath().assertCountEquals(0)
        compose.onNodeWithText("🪈 Get ready: C4").assertDoesNotExist()
        assertTheAnimalIsAtPlace("the first note: it stays", "Your tune, 2 notes", beats = 1)
        state.value = playingOn(null, index = 1)
        val counted = firstPillMiddle()
        state.value = FluteUiState(score = score(twoNotes), playing = Playing(1))
        assertNear("from the second note Play's staff stands where it does with no count-in", firstPillMiddle(), counted)
    }

    @Test
    fun dragged_back_after_the_count_in_the_lead_in_is_empty_and_the_next_note_brings_the_staff_back() {
        show(onStone(null))
        compose.onNodeWithContentDescription("Your tune, 2 notes").performScrollToIndex(0)
        stones().assertCountEquals(0)
        compose.onNodeWithTag(WALKING_ANIMAL_TAG).assertExists()
        state.value = onStone(null, index = 1)
        val back = firstPillMiddle()
        state.value = FluteUiState(score = score(twoNotes), playing = Playing(1))
        assertNear("the next note brings the tune back to where Play has it", firstPillMiddle(), back)
    }

    private fun bell() = compose.onNodeWithContentDescription("Tick while you play")

    @Test
    fun the_bell_switches_the_tick() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        bell().assertDoesNotExist()
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").performClick()
        bell().assertIsDisplayed().assertIsToggleable().assertIsOn()
        bell().performClick()
        assertEquals(listOf(false), ticks)
        state.value = state.value.copy(tick = false)
        bell().assertIsOff()
        bell().performClick()
        assertEquals(listOf(false, true), ticks)
        compose.onNodeWithText("OK").performClick()
        bell().assertDoesNotExist()
    }

    @Test
    fun the_bell_and_the_panels_own_controls_all_fit() {
        // A small phone's tab and the A55's (653 dp tall upright): one content, the size changed under the open panel.
        val sizes = listOf(360.dp to 430.dp, 411.dp to 653.dp)
        var size by mutableStateOf(sizes.first())
        // The panel open: the knob's screen, the view model's since 2026-12-10.
        state = mutableStateOf(FluteUiState(score = score(twoNotes), view = FluteView.SPEED))
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                Box(Modifier.size(size.first, size.second).testTag("tab")) {
                    FluteContent(state = state.value.ticked(), metronome = MetronomeUiState(), actions = FluteActions())
                }
            }
        }
        for ((width, height) in sizes) {
            compose.runOnIdle { size = width to height }
            compose.waitForIdle()
            val tab = compose.onNodeWithTag("tab").getUnclippedBoundsInRoot()
            val parts = mapOf(
                "the bell" to bell(),
                "OK" to compose.onNodeWithText("OK"),
                "the ring" to compose.onNodeWithContentDescription("Tempo ring, drag around it to change the speed"),
                "the minus" to compose.onNodeWithContentDescription("Fewer beats"),
                "the plus" to compose.onNodeWithContentDescription("More beats"),
            ).mapValues { (_, node) -> node.getUnclippedBoundsInRoot() }
            for ((name, box) in parts) {
                assertTrue("$width x $height: $name ($box) should be in the tab ($tab)", box.left >= tab.left && box.right <= tab.right && box.top >= tab.top && box.bottom <= tab.bottom)
            }
            val names = parts.keys.toList()
            for (i in names.indices) for (j in i + 1 until names.size) {
                val a = parts.getValue(names[i])
                val b = parts.getValue(names[j])
                val overlap = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
                assertFalse("$width x $height: ${names[i]} ($a) and ${names[j]} ($b) overlap", overlap)
            }
            val bell = parts.getValue("the bell")
            val ok = parts.getValue("OK")
            assertEquals("$width x $height: the bell as tall as OK", (ok.bottom - ok.top).value, (bell.bottom - bell.top).value, 1f)
            assertEquals("$width x $height: the bell round", (bell.bottom - bell.top).value, (bell.right - bell.left).value, 1f)
            assertTrue("$width x $height: the bell left of OK", bell.right <= ok.left)
        }
    }

    // ---- A note held too long (2026-11-16): the hand under it ----

    @Test
    fun a_note_held_too_long_shows_the_hand() {
        show(FluteUiState(score = score(twoNotes), marks = mapOf(0 to StepMark.LONG)))
        compose.onNodeWithContentDescription("C4, 1 beat, held too long").assertExists()
        compose.runOnIdle { state.value = FluteUiState(score = score(twoNotes), listening = Listening(index = 1, remark = StepMark.LONG), marks = mapOf(0 to StepMark.LONG)) }
        compose.onNodeWithText("✋ Too long, let go sooner").assertIsDisplayed()
    }

    @Test
    fun a_note_held_too_long_says_so_in_croatian() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 1, remark = StepMark.LONG), marks = mapOf(0 to StepMark.LONG)), Locale.forLanguageTag("hr"))
        compose.onNodeWithText("✋ Predugo, pusti ranije").assertIsDisplayed()
        compose.onNodeWithContentDescription("c1, 1 doba, predugo").assertExists()
    }

    // ---- Legato (2026-11-16): the slur, a joined note's words, ✂️ ----

    private val slurred = listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER, joined = true), note(64, HoldLength.QUARTER))

    @Test
    fun a_joined_note_is_described_as_joined() {
        show(FluteUiState(score = score(slurred)))
        compose.onNodeWithContentDescription("D4, 1 beat, joined to the note before").assertExists()
        compose.onNodeWithContentDescription("E4, 1 beat").assertExists()
    }

    @Test
    fun a_tongued_mark_is_described() {
        show(FluteUiState(score = score(slurred), marks = mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.TONGUED)))
        compose.onNodeWithContentDescription("D4, 1 beat, joined to the note before, tongued, not joined").assertExists()
    }

    @Test
    fun a_joined_note_is_described_in_croatian() {
        show(FluteUiState(score = score(slurred), marks = mapOf(1 to StepMark.TONGUED)), locale = Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription(", spojeno s notom prije, jezikom, nije spojeno", substring = true).assertExists()
    }

    /** Ink pixels of the staff in the box [x0]..[x1] by [y0]..[y1], in dp from the tune row's left and the staff's top. */
    private fun inkIn(row: PixelMap, x0: Float, x1: Float, y0: Float, y1: Float): Int {
        val d = compose.density
        val ink = LightFluteColors.text
        var count = 0
        for (x in with(d) { x0.dp.roundToPx() } until with(d) { x1.dp.roundToPx() }) {
            for (y in with(d) { y0.dp.roundToPx() } until with(d) { y1.dp.roundToPx() }) if (row[x, y].near(ink)) count++
        }
        return count
    }

    @Test
    fun slurs_and_the_waiting_arc_are_drawn() {
        needsDevice()
        show(FluteUiState(score = score(slurred)))
        val row = compose.onNodeWithContentDescription("Your tune, 3 notes").captureToImage().toPixelMap()
        // The first head stands NOTES_START - NOTES_CLIP + HEAD_X into the row, a beat (29 dp) apart; c¹ at 165, d¹ at 156.
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        val beat = StaffGeometry.BEAT_WIDTH
        // Since 2026-11-18 the staff's box has what the screen spares over it, up to 63 dp, and the staff stands that much lower.
        val room = roomOf(row)
        assertTrue("a slur under c and d", inkIn(row, first + 6, first + beat - 6, 171f + room, 186f + room) > 0)
        // From 166: d¹'s head, the font's at 0.9 since 2026-11-24, reaches 164.7 with its edge.
        assertEquals("nothing under d and e, not joined", 0, inkIn(row, first + beat + 6, first + 2 * beat - 6, 166f + room, 180f + room))
        state.value = state.value.copy(joinWaiting = true)
        val waiting = compose.onNodeWithContentDescription("Your tune, 3 notes").captureToImage().toPixelMap()
        // From 10.5 right of e¹'s centre: its head's edge, the font's since 2026-11-24, reaches 151.9 at 6 (the final review).
        assertTrue("a dashed arc runs on from e", inkIn(waiting, first + 2 * beat + 10.5f, first + 2 * beat + 26, 152f + room, 168f + room) > 0)
    }

    @Test
    fun a_slur_stays_under_its_notes_when_the_staff_has_scrolled() {
        needsDevice()
        // Twelve quarters, then e joined to f: the pair starts 383 dp into the row, past a phone's width, so the staff
        // scrolls to show it. The slur's layer is moved by the row's scroll and not drawn again: it must move with it.
        val tune = List(12) { note(60, HoldLength.QUARTER) } +
            note(64, HoldLength.QUARTER) + note(65, HoldLength.QUARTER, joined = true)
        show(FluteUiState(score = score(tune)))
        compose.waitForIdle()
        val rowNode = compose.onNodeWithContentDescription("Your tune, 14 notes")
        val rowLeft = rowNode.getBoundsInRoot().left
        val e = (compose.onNodeWithContentDescription("E4, 1 beat").getBoundsInRoot().left - rowLeft).value
        val f = (compose.onNodeWithContentDescription("F4, 1 beat, joined to the note before").getBoundsInRoot().left - rowLeft).value
        val unscrolled = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + 12 * StaffGeometry.BEAT_WIDTH + 3 * StaffGeometry.BAR_SLOT
        assertTrue("the staff must have scrolled for this to test anything: e stands $e dp into the row", e < unscrolled - 1f)
        // e¹ at 147 and f¹ at 138: the slur hangs under both heads, below the staff's bottom line and over the names;
        // all of it lower by the room the box has over the staff (the final review of 2026-11-18: with the room left out
        // the window held a staff line, and the test could not fail).
        val row = rowNode.captureToImage().toPixelMap()
        val room = roomOf(row)
        val ink = inkIn(row, e + StaffGeometry.HEAD_X + 8, f + StaffGeometry.HEAD_X - 8, 155f + room, 172f + room)
        assertTrue("the slur under e and f, where they stand now", ink > 0)
    }

    // ---- The ⌒ key (2026-11-16): left of 💤, faded with nothing to join, down while a join waits ----

    @Test
    fun the_join_key_is_faded_with_nothing_to_join_and_selected_while_a_join_waits() {
        show(FluteUiState())
        compose.onNodeWithContentDescription("Join to the next note").assertIsNotEnabled()
        state.value = state.value.copy(score = score(listOf(note(60, HoldLength.QUARTER))))
        // No "not selected" for a screen reader while no join waits: the key says selected only while one does.
        compose.onNodeWithContentDescription("Join to the next note").assertIsEnabled()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        state.value = state.value.copy(joinWaiting = true)
        compose.onNodeWithContentDescription("Join to the next note").assertIsSelected()
        state.value = state.value.copy(score = score(listOf(note(60, HoldLength.QUARTER), rest(HoldLength.QUARTER))), joinWaiting = false)
        compose.onNodeWithContentDescription("Join to the next note").assertIsNotEnabled()
    }

    @Test
    fun tapping_the_join_key_reports_it() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER)))))
        compose.onNodeWithContentDescription("Join to the next note").performTouchInput { down(center) }
        assertEquals("on the finger going down", 1, joins)
        compose.onNodeWithContentDescription("Join to the next note").performTouchInput { up() }
        compose.onNodeWithContentDescription("Join to the next note").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(2, joins)
    }

    @Test
    fun the_join_key_is_named_for_a_screen_reader_in_croatian() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER)))), Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("Spoji sa sljedećom notom").assertExists()
    }

    // ---- The ♯♭ key (2026-11-17; first in the tools' row since 2026-11-18): the next note its letter's sharp or flat ----

    private val signKey = "Sharp or flat for the next note"

    @Test
    fun while_the_sign_waits_the_keys_show_their_signed_notes_and_d_a_fade() {
        show(FluteUiState())
        compose.onNodeWithContentDescription(signKey).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        compose.onNodeWithContentDescription("E♭4").assertDoesNotExist()
        state.value = state.value.copy(signWaiting = true)
        compose.onNodeWithContentDescription(signKey).assertIsSelected()
        // C6 takes its sharp since the range runs to C7 (2026-11-18).
        for (name in listOf("C♯4", "E♭4", "F♯4", "G♯4", "B♭4")) {
            compose.onNodeWithContentDescription(name).assertIsEnabled()
        }
        for (name in listOf("D4", "A4")) compose.onNodeWithContentDescription(name).assertIsNotEnabled()
        compose.onNodeWithContentDescription("C4").assertDoesNotExist()
        state.value = state.value.copy(signWaiting = false)
        compose.onNodeWithContentDescription("C4").assertIsEnabled()
        compose.onNodeWithContentDescription("D4").assertIsEnabled()
    }

    @Test
    fun a_signed_key_held_reports_one_press_and_one_release() {
        // The key's face goes from E♭ back to E while the finger is down (the press spent the sign): the hold must go on.
        show(FluteUiState(signWaiting = true))
        compose.onNodeWithContentDescription("E♭4").performTouchInput { down(center) }
        assertEquals(listOf(2), pressed)
        compose.runOnIdle { state.value = state.value.copy(signWaiting = false) }
        compose.waitForIdle()
        assertTrue("let go of while still held: $released", released.isEmpty())
        compose.onNodeWithContentDescription("E4").performTouchInput { up() }
        assertEquals(listOf(2), pressed)
        assertEquals(listOf(2), released)
    }

    @Test
    fun a_key_held_while_the_sign_is_tapped_is_not_let_go() {
        // D is off the moment the sign waits; the note under the finger must go on until the finger lifts.
        show(FluteUiState())
        compose.onNodeWithContentDescription("D4").performTouchInput { down(center) }
        compose.runOnIdle { state.value = state.value.copy(signWaiting = true) }
        compose.waitForIdle()
        assertTrue("let go of while still held: $released", released.isEmpty())
        compose.onNodeWithContentDescription("D4").performTouchInput { up() }
        assertEquals(listOf(1), pressed)
        assertEquals(listOf(1), released)
    }

    @Test
    fun while_the_sign_waits_croatian_names_are_whole_at_large_text() = assertSignedNamesWhole(Locale.forLanguageTag("hr"), 1.3f)

    /** The final review of 2026-11-17: a signed name shrinks to fit at the largest text, as the black keys' did. */
    @Test
    fun while_the_sign_waits_the_names_are_whole_at_the_largest_text() {
        assertSignedNamesWhole(Locale.forLanguageTag("hr"), 2f)
    }

    @Test
    fun while_the_sign_waits_english_names_are_whole_at_the_largest_text() {
        assertSignedNamesWhole(Locale.ENGLISH, 2f)
    }

    /** The black notes' names are longer than the white ones' ("gis2" against "g2"): a 360 dp phone at [fontScale]. */
    private fun assertSignedNamesWhole(locale: Locale, fontScale: Float) {
        state = mutableStateOf(FluteUiState(signWaiting = true))
        compose.setContent {
            LocaleProvider(locale) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = fontScale)) {
                    Box(Modifier.width(360.dp)) {
                        FluteContent(state = state.value.onWritingScreen().ticked(), metronome = MetronomeUiState(), actions = FluteActions())
                    }
                }
            }
        }
        val names = if (locale == Locale.ENGLISH) {
            listOf("C♯4", "E♭4", "F♯4", "G♯4", "B♭4")
        } else {
            listOf("cis1", "es1", "fis1", "gis1", "b1")
        }
        for (name in names) {
            assertWhole("360 dp, $locale, text $fontScale", compose.onNodeWithText(name, useUnmergedTree = true), textScale = fontScale)
        }
    }

    @Test
    fun a_held_signed_note_lights_its_white_key() {
        // The final review of 2026-11-17: E's key wrote an E♭ and is held; it is E's key that is down, not none.
        show(FluteUiState(score = score(listOf(note(63, HoldLength.EIGHTH))), held = Held(63, index = 0, key = 2)))
        val e = compose.onNodeWithText("E4", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val d = compose.onNodeWithText("D4", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("E's key should be down for its E♭: its name sits lower than D's ($e, $d)", (e.top - d.top).value > 2f)
    }

    /** The colour an on-screen name's text is drawn in, from its layout. */
    private fun nameColour(name: String): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(name, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style.color
    }

    /**
     * An off key's name is the theme's muted text, whole (since 2026-12-01, "keys B": a grey key with a muted name), so it
     * reads about 6 to 1 on the grey by day and at night, where ink was lost on the night's grey; an on key's is ink.
     */
    @Test
    fun an_off_keys_name_is_the_muted_text_by_day() {
        show(FluteUiState(signWaiting = true))
        assertEquals("D, off", LightFluteColors.mutedText, nameColour("D4"))
        assertEquals("C♯, on", InkOnFill, nameColour("C♯4"))
    }

    @Test
    fun an_off_keys_name_is_the_muted_text_at_night() {
        show(FluteUiState(signWaiting = true), dark = true)
        assertEquals("D, off", DarkFluteColors.mutedText, nameColour("D4"))
    }

    /** The chosen octave's pill is the chosen colour, not yellow (since 2026-12-01, "b light, a dark": yellow means now). */
    @Test
    fun the_chosen_octave_pill_is_the_chosen_colour() {
        needsDevice()
        show(FluteUiState())
        val pill = compose.onNodeWithContentDescription("Octave 4").captureToImage().toPixelMap() // C4 to B4, the first
        val fill = pill[pill.width / 2, (pill.height * 0.15f).toInt()] // above the name, inside the outline
        assertTrue("the first octave's pill is the chosen colour, is $fill", fill.isNear(LightFluteColors.chosen, 0.03f))
    }

    @Test
    fun a_key_held_while_the_sign_waits_is_not_faded() {
        needsDevice()
        // D is held when ♯♭ is tapped: it still sounds, so it is drawn whole; A, not held, is off (a grey key).
        show(FluteUiState(score = score(listOf(note(62, HoldLength.EIGHTH))), held = Held(62, index = 0), signWaiting = true))
        fun fill(name: String): Color = compose.onNodeWithContentDescription(name).captureToImage().toPixelMap()
            .let { it[(it.width * 0.14f).toInt(), it.height / 2] }
        assertTrue("held D should be whole, is ${fill("D4")}", fill("D4").near(noteColor(62)))
        assertFalse("A, not held, should be off, is ${fill("A4")}", fill("A4").near(noteColor(69)))
        // Since 2026-12-01 (the user's "keys B") an off key is a crisp grey key, not its colour seen through.
        assertTrue("A, off, is the grey key, is ${fill("A4")}", fill("A4").isNear(LightFluteColors.track, 0.03f))
        // The name, whole: the darkest pixel in the key's middle half is the muted text (a faded name's is about #A0A9BE,
        // ink's #1F2440; the outline, which the whole key's pixels would also hold, is outside the middle half).
        val darkest = middleHalf(compose.onNodeWithContentDescription("A4").captureToImage().toPixelMap()).minBy { it.luminance() }
        assertTrue("A's name is the muted text whole, not faded: its darkest is $darkest", darkest.isNear(LightFluteColors.mutedText, 0.03f))
    }

    /** The pixels of [map]'s middle half, from a quarter in to three quarters, both ways: inside a key, clear of its outline. */
    private fun middleHalf(map: PixelMap): List<Color> =
        (map.width / 4 until map.width * 3 / 4).flatMap { x -> (map.height / 4 until map.height * 3 / 4).map { y -> map[x, y] } }

    /**
     * An off tool key (⌒ with nothing to join, on an empty tune) is the crisp grey key with its picture faded inside it
     * (since 2026-12-01, "keys B": a tool shows a picture, which fades, where a letter key's name does not).
     */
    @Test
    fun an_off_tool_key_is_grey_with_its_picture_faded() {
        needsDevice()
        show(FluteUiState())
        val join = compose.onNodeWithContentDescription("Join to the next note").captureToImage().toPixelMap()
        val fill = join[(join.width * 0.14f).toInt(), join.height / 2]
        assertTrue("the off ⌒ is the grey key, is $fill", fill.isNear(LightFluteColors.track, 0.03f))
        val darkest = middleHalf(join).minBy { it.luminance() }
        assertTrue("its arc is faded, not ink: its darkest is $darkest", darkest.luminance() > InkOnFill.luminance() + 0.1f)
    }

    @Test
    fun tapping_the_sign_key_reports_it() {
        show(FluteUiState())
        compose.onNodeWithContentDescription(signKey).performTouchInput { down(center) }
        assertEquals("on the finger going down", 1, signs)
        compose.onNodeWithContentDescription(signKey).performTouchInput { up() }
        compose.onNodeWithContentDescription(signKey).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(2, signs)
    }

    @Test
    fun the_sign_key_is_named_for_a_screen_reader_in_croatian() {
        show(FluteUiState(signWaiting = true), Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("Povisilica ili snizilica za sljedeću notu").assertIsSelected()
        compose.onNodeWithContentDescription("b1").assertIsEnabled() // h1's key writes b1 (B♭4)
        compose.onNodeWithContentDescription("es1").assertIsEnabled()
    }

    // ---- Sharps and flats on the staff (2026-11-16) ----

    private val signed = listOf(note(66, HoldLength.QUARTER), note(65, HoldLength.QUARTER), note(67, HoldLength.QUARTER))

    @Test
    fun a_black_note_is_named_with_its_sign() {
        show(FluteUiState(score = score(signed)))
        compose.onNodeWithContentDescription("F♯4, 1 beat").assertExists()
        compose.onNodeWithContentDescription("F4, 1 beat").assertExists() // a natural adds nothing to the name
    }

    @Test
    fun a_black_note_is_named_with_its_sign_in_croatian() {
        show(FluteUiState(score = score(signed)), Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("fis1, 1 doba").assertExists()
    }

    @Test
    fun a_signed_step_is_ten_dp_wider() {
        show(FluteUiState(score = score(signed)))
        val sharp = compose.onNodeWithContentDescription("F♯4, 1 beat").getBoundsInRoot()
        val natural = compose.onNodeWithContentDescription("F4, 1 beat").getBoundsInRoot()
        val plain = compose.onNodeWithContentDescription("G4, 1 beat").getBoundsInRoot()
        assertEquals(29f, plain.width.value, 0.5f)
        assertEquals(39f, sharp.width.value, 0.5f)
        assertEquals(39f, natural.width.value, 0.5f)
    }

    /**
     * The room the box of a captured row or step has over the staff, in dp (since 2026-11-18): the staff stands that
     * much lower in it than `StaffGeometry`'s numbers say.
     */
    private fun roomOf(captured: PixelMap): Float = captured.height / compose.density.density - StaffGeometry.TOTAL_HEIGHT

    /** Pixels of [colour] in [step]'s first [width] dp, within 10 dp of [y] on the staff, the staff's lines left out. */
    private fun signInk(step: PixelMap, width: Float, y: Float, colour: Color): Int {
        val d = compose.density
        val room = roomOf(step)
        val lines = (0..4).map { StaffGeometry.TOP_LINE_Y + room + it * StaffGeometry.LINE_GAP }
        var count = 0
        for (x in with(d) { 2.dp.roundToPx() } until with(d) { width.dp.roundToPx() }) {
            for (py in with(d) { (y + room - 10f).dp.roundToPx() } until with(d) { (y + room + 10f).dp.roundToPx() }) {
                val inDp = py / d.density
                if (lines.any { kotlin.math.abs(it - inDp) < 1.6f }) continue
                if (step[x, py].near(colour)) count++
            }
        }
        return count
    }

    /**
     * What a note that is not current must not show on the flute's staff (since 2026-11-30, the user's "like paper"): a
     * letter's own colour, which the current note is drawn in, by day and at night. Since 2026-12-01 (Rainbow) E is a
     * gold and no longer `Sun`, the yellow of the ring and of a held step's band, so neither counts as a letter's colour
     * here; until then this had to stay off a box that held a lit ring or a held band.
     */
    private val lettersColours = NoteLetterColors + LightFluteColors.litNote + DarkFluteColors.litNote

    private fun assertNoLettersColour(what: String, pixels: List<Color>) =
        assertTrue("$what has no letter's colour", pixels.none { pixel -> lettersColours.any { pixel.isNear(it) } })

    @Test
    fun the_signs_are_drawn_before_their_heads() {
        needsDevice()
        show(FluteUiState(score = score(signed)))
        val f = StaffGeometry.yOf(StaffNotes.positionOf(65))
        // Both stand on F: a note's own sign is the staff's ink, as the note is (since 2026-11-30).
        val shade = LightFluteColors.text
        assertTrue("the sharp", signInk(compose.onNodeWithContentDescription("F♯4, 1 beat").captureToImage().toPixelMap(), 13f, f, shade) > 0)
        assertTrue("the natural", signInk(compose.onNodeWithContentDescription("F4, 1 beat").captureToImage().toPixelMap(), 13f, f, shade) > 0)
        // That a plain step draws no sign is held by its width (`a_signed_step_is_ten_dp_wider`): its head starts about
        // 5 dp in, so a pixel window before it would be too narrow to say anything.
    }

    // ---- The staff's symbols from the music font (spec 2026-11-24-flute-staff-music-symbols-design.md) ----

    private fun tuneRow() = compose.onNodeWithContentDescription("Your tune", substring = true).captureToImage().toPixelMap()

    /** The row's pixel at [x], [y] in dp from its left and the staff's top. */
    private fun PixelMap.at(x: Float, y: Float) = this[with(compose.density) { x.dp.roundToPx() }, with(compose.density) { y.dp.roundToPx() }]

    /**
     * At night a rest is the night's ink, and so are a note's own sharp, its stem and its flag (since 2026-11-30; the
     * note's night shade for two days before), with none of the day's ink on any of them and no letter's colour on the
     * note's. Each is read in its own box with the staff's lines left out (they are night ink themselves, and would pass
     * the check with nothing drawn; the final review of 2026-11-24). Not the whole staff: the name pills write in the
     * day's ink on their fills by design.
     */
    @Test
    fun at_night_a_rest_and_a_notes_sign_stem_and_flag_are_the_nights_ink() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(66, HoldLength.EIGHTH), rest(HoldLength.QUARTER), note(65, HoldLength.HALF)))), dark = true)
        val row = tuneRow()
        val room = roomOf(row)
        val d = compose.density
        // F♯4's step has a sign's room before its head; the rest's step follows an eighth's room on.
        val head = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.ACCIDENTAL_ROOM + StaffGeometry.HEAD_X
        val y = StaffGeometry.yOf(StaffNotes.positionOf(65)) + room
        val rest = head + StaffGeometry.BEAT_WIDTH
        val boxes = mapOf(
            "the sharp" to listOf(head - StaffGeometry.SIGN_X - 6f, head - StaffGeometry.SIGN_X + 6f, y - 16f, y + 16f),
            "the stem and the flag" to listOf(head + 7f, head + 19f, y - StaffGeometry.STEM_REACH, y - 22f),
            "the rest" to listOf(rest - 8f, rest + 8f, StaffGeometry.MIDDLE_LINE_Y + room - 18f, StaffGeometry.MIDDLE_LINE_Y + room + 18f),
        )
        val lines = (0..4).map { StaffGeometry.TOP_LINE_Y + room + it * StaffGeometry.LINE_GAP }
        boxes.forEach { (name, box) ->
            val (x0, x1, y0, y1) = box
            val rows = (with(d) { y0.dp.roundToPx() } until with(d) { y1.dp.roundToPx() }).filter { py ->
                lines.none { kotlin.math.abs(it - py / d.density) < 1.6f }
            }
            val pixels = (with(d) { x0.dp.roundToPx() } until with(d) { x1.dp.roundToPx() }).flatMap { x -> rows.map { py -> row[x, py] } }
            assertTrue("$name has the night ink", pixels.any { it.isNear(DarkFluteColors.text) })
            assertTrue("$name has none of the day ink", pixels.none { it.isNear(LightFluteColors.text) })
            if (name != "the rest") assertNoLettersColour(name, pixels)
        }
    }

    /**
     * 2026-11-30: a note is the staff's ink, the font's own shape with no letter's colour and no edge; an open head's
     * hollow is the card.
     */
    private fun assertANoteIsTheStaffsInk(dark: Boolean) {
        needsDevice()
        val colors = if (dark) DarkFluteColors else LightFluteColors
        // a¹ stands in a space: no staff line crosses its head's middle.
        show(FluteUiState(score = score(listOf(note(69, HoldLength.QUARTER), note(69, HoldLength.HALF)))), dark = dark)
        val row = tuneRow()
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        val half = first + StaffGeometry.BEAT_WIDTH
        val y = StaffGeometry.yOf(StaffNotes.positionOf(69)) + roomOf(row)
        val ink = colors.text
        assertTrue("the quarter's head is the staff's ink", row.at(first, y).isNear(ink))
        assertTrue("its stem too", row.at(first + StaffGeometry.STEM_X, y - 25f).near(ink))
        assertTrue("the half note's hollow is the card", row.at(half, y).near(colors.card))
        assertTrue("its ring is the staff's ink", row.countNear(ink, half - StaffGeometry.HEAD_RX, half + StaffGeometry.HEAD_RX, y) > 0)
        // The head's whole box, the rows of the staff's lines left out.
        val room = roomOf(row)
        val lines = (0..4).map { StaffGeometry.TOP_LINE_Y + room + it * StaffGeometry.LINE_GAP }
        val d = compose.density
        val rows = (with(d) { (y - StaffGeometry.HEAD_RY - 1.5f).dp.roundToPx() }..with(d) { (y + StaffGeometry.HEAD_RY + 1.5f).dp.roundToPx() })
            .filter { py -> lines.none { abs(it - py / d.density) < 1.6f } }
        val across = with(d) { (first - StaffGeometry.HEAD_RX - 1.5f).dp.roundToPx() }..with(d) { (first + StaffGeometry.HEAD_RX + 1.5f).dp.roundToPx() }
        assertNoLettersColour("the head's box", rows.flatMap { py -> across.map { row[it, py] } })
        // No edge round the head. Only the night can tell: by day the outline and the staff's ink are one colour.
        if (dark) assertEquals("no edge round the head", 0, rows.sumOf { py -> across.count { row[it, py].isNear(colors.outline, 0.03f) } })
    }

    @Test
    fun by_day_a_note_is_the_staffs_ink_head_and_stem_and_an_open_heads_hollow_is_the_card() = assertANoteIsTheStaffsInk(dark = false)

    @Test
    fun at_night_a_note_is_the_staffs_ink_head_and_stem_and_an_open_heads_hollow_is_the_card() = assertANoteIsTheStaffsInk(dark = true)

    /** Pixels near [color] along the row [y] from [x0] to [x1], in dp. */
    private fun PixelMap.countNear(color: Color, x0: Float, x1: Float, y: Float, tolerance: Float = 0.08f): Int {
        val d = compose.density
        val py = with(d) { y.dp.roundToPx() }
        return (with(d) { x0.dp.roundToPx() }..with(d) { x1.dp.roundToPx() }).count { this[it, py].isNear(color, tolerance) }
    }

    /**
     * 2026-11-28: the chosen (or playing) step has a yellow ring round it, the disc before; its head stands on the card.
     * Since the evening of 2026-11-30 the current note's head is its letter's colour, not the ink: since 2026-12-01 the
     * name's own (E's gold, Rainbow; that morning 2.0.2's yellow, `Sun` itself), a stronger shade before. The head is read
     * within 5 dp of its middle, clear of the ring.
     */
    private fun assertAChosenEStandsOnTheCardInsideARing(dark: Boolean) {
        needsDevice()
        val colors = if (dark) DarkFluteColors else LightFluteColors
        show(FluteUiState(score = score(listOf(note(64, HoldLength.QUARTER))), selected = 0), dark = dark)
        val row = tuneRow()
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        // e¹ is on the bottom line: read 4 dp over its middle, clear of the line, and left of it, clear of the stem.
        val y = StaffGeometry.yOf(StaffNotes.positionOf(64)) + roomOf(row) - 4f
        // On this row the head ends about 8 dp left of its middle, the ring's band runs from 11.3 to 15.5.
        assertTrue("the head is E's shade", row.countNear(colors.litNote[2], first - 5f, first + 5f, y) > 0)
        assertEquals("no ink in the head", 0, row.countNear(colors.text, first - 5f, first + 5f, y, tolerance = 0.03f))
        assertEquals("no yellow between the head and the ring: the disc is gone", 0, row.countNear(Sun, first - 11f, first - 9f, y))
        assertTrue("the card shows there", row.countNear(colors.card, first - 11f, first - 9f, y, tolerance = 0.03f) > 0)
        assertTrue("the ring", row.countNear(Sun, first - 15f, first - 12f, y) > 0)
    }

    @Test
    fun by_day_a_chosen_e_stands_on_the_card_inside_a_yellow_ring() = assertAChosenEStandsOnTheCardInsideARing(dark = false)

    @Test
    fun at_night_a_chosen_e_stands_on_the_card_inside_a_yellow_ring() = assertAChosenEStandsOnTheCardInsideARing(dark = true)

    /** A chosen rest at night is the night's ink inside its ring: no disc under it, so it needs no dark ink of its own. */
    @Test
    fun at_night_a_chosen_rest_is_the_nights_ink_inside_its_ring() {
        needsDevice()
        show(FluteUiState(score = score(listOf(rest(HoldLength.QUARTER))), selected = 0), dark = true)
        val row = tuneRow()
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        val middle = StaffGeometry.MIDDLE_LINE_Y + roomOf(row)
        // Rows off the staff's lines (the middle line and the ones 18 dp from it are night ink themselves).
        val rows = listOf(-7f, -5f, 5f, 7f).map { middle + it }
        assertTrue("the rest in the night's ink", rows.sumOf { row.countNear(DarkFluteColors.text, first - 6f, first + 6f, it) } > 0)
        assertEquals("no yellow under it", 0, rows.sumOf { row.countNear(Sun, first - 6f, first + 6f, it) })
        assertTrue("its ring", row.countNear(Sun, first - 15.5f, first - 12f, middle + 5f) > 0)
    }

    /**
     * 2026-11-30: a beam is one beam in the staff's ink, by each stem and midway between them, where it changed colour
     * for two days (and where the card once showed through as a hairline).
     */
    @Test
    fun a_beam_over_two_letters_is_the_staffs_ink_from_end_to_end() {
        needsDevice()
        // c¹ and g¹: g¹'s stem keeps its top, the beam slants up to it by a line gap at most.
        show(FluteUiState(score = score(listOf(note(60, HoldLength.EIGHTH), note(67, HoldLength.EIGHTH)))))
        val row = tuneRow()
        val room = roomOf(row)
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        val (c, g) = first + StaffGeometry.STEM_X to first + StaffGeometry.BEAT_WIDTH + StaffGeometry.STEM_X
        val gTop = StaffGeometry.yOf(StaffNotes.positionOf(67)) - StaffGeometry.STEM_REACH + room
        val cTop = gTop + StaffGeometry.BEAM_MAX_SLANT
        val line = StaffGeometry.BeamLine(c, cTop, g, gTop)
        // 2 dp under the beam's top edge: inside its 8 dp, and at all three places at least 2 dp clear of the staff's
        // lines. Halfway down, the midway sample stood on the second line, which is ink with no beam drawn (the final
        // review of 2026-11-30).
        fun beamAt(x: Float) = row.at(x, line.yAt(x) + 2f)
        assertTrue("right of C's stem", beamAt(c + 4f).near(LightFluteColors.text))
        assertTrue("midway between the stems", beamAt((c + g) / 2).near(LightFluteColors.text))
        assertTrue("left of G's stem", beamAt(g - 4f).near(LightFluteColors.text))
    }

    /**
     * The whole rest hangs from the line over the middle one, so a chosen one's ring is centred on its block (the final
     * review of 2026-11-28: centred on the middle line, the ring ran across the block, and at night white on yellow was lost).
     */
    @Test
    fun at_night_a_chosen_whole_rest_stands_inside_its_ring() {
        needsDevice()
        show(FluteUiState(score = score(listOf(rest(HoldLength.WHOLE))), selected = 0), dark = true)
        val row = tuneRow()
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        val share = StaffGeometry.LINE_GAP * StaffGeometry.REST_BLOCK_SHARE
        val half = MusicSymbols.REST_BLOCK_WIDTH * share / 2
        val hangs = StaffGeometry.MIDDLE_LINE_Y - StaffGeometry.LINE_GAP + roomOf(row)
        val middle = hangs + MusicSymbols.REST_WHOLE_DROP / 2 * share
        val under = hangs + MusicSymbols.REST_WHOLE_DROP * share + 1.5f
        assertTrue("the block in the night's ink", row.countNear(DarkFluteColors.text, first - half + 1f, first + half - 1f, middle) > 0)
        for (y in listOf(middle, under)) {
            assertEquals("no yellow across the block or just under it, at $y", 0, row.countNear(Sun, first - half - 2.5f, first + half + 2.5f, y))
        }
        assertTrue("its ring beside it", row.countNear(Sun, first - StaffGeometry.REST_LIT_RADIUS - 0.5f, first - half - 3f, middle) > 0)
    }

    /** 2026-11-28, the spec's list: the staff itself stays the staff's ink at night, its clef and a bar line too. */
    @Test
    fun at_night_the_clef_and_a_bar_line_stay_the_staffs_ink() {
        needsDevice()
        show(FluteUiState(score = score(List(4) { note(67, HoldLength.QUARTER) })), dark = true)
        val signature = compose.onNodeWithContentDescription("Time signature 4/4").getBoundsInRoot()
        val screen = compose.onRoot().captureToImage().toPixelMap()
        val d = compose.density
        // The staff's own dp from the time figures' box: its top stands on the top line.
        val left = signature.left.value - (StaffGeometry.signatureX(KeySignature.NONE) - StaffGeometry.SIGNATURE_SIZE / 2)
        val topLine = signature.top.value
        val lines = (0..4).map { topLine + it * StaffGeometry.LINE_GAP }
        val rows = (with(d) { (topLine - 10f).dp.roundToPx() } until with(d) { (topLine + 4 * StaffGeometry.LINE_GAP + 10f).dp.roundToPx() })
            .filter { py -> lines.none { abs(it - py / d.density) < 1.6f } }
        val clef = (with(d) { (left + StaffGeometry.CLEF_X).dp.roundToPx() } until with(d) { (left + StaffGeometry.CLEF_RIGHT).dp.roundToPx() })
            .flatMap { x -> rows.map { screen[x, it] } }
        assertStaffInkOnly("the clef", clef)
        val row = tuneRow()
        val bar = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + 4 * StaffGeometry.BEAT_WIDTH + StaffGeometry.BAR_SLOT / 2
        val at = StaffGeometry.MIDDLE_LINE_Y + roomOf(row) - StaffGeometry.STEP
        assertStaffInkOnly("the bar line", (-1..1).map { row.at(bar + it, at) })
    }

    /** [pixels] hold the night's staff ink and no letter's colour. */
    private fun assertStaffInkOnly(what: String, pixels: List<Color>) {
        assertTrue("$what is in the night's ink", pixels.any { it.isNear(DarkFluteColors.text) })
        assertNoLettersColour(what, pixels)
    }

    /** 2026-11-30: a dot, the tie between a note's pieces and a whole head are the staff's ink, and a whole head's hollow is the card. */
    @Test
    fun a_dot_a_tie_and_a_whole_head_are_the_staffs_ink_and_the_whole_heads_hollow_is_the_card() {
        needsDevice()
        // A whole a¹ after a quarter runs over the bar line: a dotted half and a quarter, tied.
        show(FluteUiState(score = score(listOf(note(69, HoldLength.QUARTER), note(69, HoldLength.WHOLE)))))
        val row = tuneRow()
        val a = LightFluteColors.text
        val y = StaffGeometry.yOf(StaffNotes.positionOf(69)) + roomOf(row)
        val origin = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP
        val marks = StaffLine.of(state.value.score).marks
        val heads = stepPlaces(marks, marks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }).getValue(1).heads.map { origin + it }
        assertTrue("the dot", row.at(heads[0] + StaffGeometry.DOT_X, y).near(a))
        val middle = (heads[0] + heads[1]) / 2
        val tie = y + (StaffGeometry.TIE_START + StaffGeometry.TIE_CONTROL) / 2
        assertTrue("the tie, at its lowest", row.countNear(a, middle - 1f, middle + 1f, tie) > 0)
        state.value = FluteUiState(score = score(listOf(note(69, HoldLength.WHOLE))))
        val whole = tuneRow()
        val cx = origin + StaffGeometry.HEAD_X
        assertTrue("the whole head's hollow is the card", whole.at(cx, y).near(LightFluteColors.card))
        assertTrue("its ring is the staff's ink", whole.countNear(a, cx - StaffGeometry.WHOLE_RX, cx + StaffGeometry.WHOLE_RX, y) > 0)
    }

    /** 2026-11-30: a key signature and a note's own sign beside it are both the staff's ink. */
    @Test
    fun the_key_signature_and_a_notes_own_sign_are_the_staffs_ink() {
        needsDevice()
        // D major, F♯ and C♯: the F written natural takes its own ♮.
        show(FluteUiState(score = score(listOf(note(65, HoldLength.QUARTER)), key = KeySignature(2))))
        val signs = compose.onNodeWithContentDescription("Key signature: 2 sharps").getBoundsInRoot()
        val screen = compose.onRoot().captureToImage().toPixelMap()
        val d = compose.density
        val lines = (0..4).map { signs.top.value + it * StaffGeometry.LINE_GAP }
        val rows = (with(d) { signs.top.roundToPx() } until with(d) { signs.bottom.roundToPx() })
            .filter { py -> lines.none { abs(it - py / d.density) < 1.6f } }
        val pixels = (with(d) { signs.left.roundToPx() } until with(d) { signs.right.roundToPx() }).flatMap { x -> rows.map { screen[x, it] } }
        assertTrue("the signature in the day's ink", pixels.any { it.isNear(LightFluteColors.text) })
        assertNoLettersColour("the signature", pixels)
        val natural = compose.onNodeWithContentDescription("F4, 1 beat").captureToImage().toPixelMap()
        assertTrue("the note's own natural is the staff's ink", signInk(natural, 13f, StaffGeometry.yOf(StaffNotes.positionOf(65)), LightFluteColors.text) > 0)
    }

    /** The plans' Review Focus (2026-11-28, 2026-11-30): the theme switched while a tune shows, every note and beam takes the other ink at once. */
    @Test
    fun switching_the_theme_while_a_tune_shows_redraws_its_notes_and_beams() {
        needsDevice()
        val night = mutableStateOf(false)
        val tune = score(listOf(note(67, HoldLength.EIGHTH), note(67, HoldLength.EIGHTH)))
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                FluteAssistantTheme(darkTheme = night.value) {
                    FluteContent(state = FluteUiState(score = tune).onWritingScreen(), metronome = MetronomeUiState(config = MetronomeConfig(bpm = 120)), actions = FluteActions())
                }
            }
        }
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        fun assertDrawnIn(colors: FluteColors) {
            val row = tuneRow()
            val ink = colors.text
            val y = StaffGeometry.yOf(StaffNotes.positionOf(67)) + roomOf(row)
            // g¹ is on a line: read 4 dp over its middle, and the beam, flat over two g¹, between the stems.
            assertTrue("the head is the theme's ink", row.at(first, y - 4f).isNear(ink))
            val beam = y - StaffGeometry.STEM_REACH + StaffGeometry.BEAM_THICKNESS / 2
            assertTrue("the beam is the theme's ink", row.at(first + StaffGeometry.STEM_X + 8f, beam).isNear(ink))
        }
        assertDrawnIn(LightFluteColors)
        night.value = true
        assertDrawnIn(DarkFluteColors)
    }

    // ---- The current note in its colour (the evening of 2026-11-30, the user's pick C) ----
    // Every sample's height is checked against the staff's lines (75, 93, 111, 129 and 147 dp, 2 wide): a sample on a line
    // reads the line's ink with nothing drawn there (the final review of 2026-11-30).

    /** The current note is its letter's colour, head and stem; the next note, on the same letter, is the staff's ink. */
    @Test
    fun the_current_note_is_its_colour_and_a_neighbour_on_its_letter_is_ink() {
        needsDevice()
        // a¹ stands in a space: its middle at 120 dp, the lines at 111 and 129.
        show(FluteUiState(score = score(listOf(note(69, HoldLength.QUARTER), note(69, HoldLength.QUARTER))), selected = 0))
        val row = tuneRow()
        val room = roomOf(row)
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        val second = first + StaffGeometry.BEAT_WIDTH
        val y = StaffGeometry.yOf(StaffNotes.positionOf(69)) + room
        val a = LightFluteColors.litNote[5]
        assertTrue("the current head is A's shade", row.at(first, y).near(a))
        // 30 dp over the head's middle, 90 dp: 2 dp clear of the line at 93.
        assertTrue("its stem too", row.at(first + StaffGeometry.STEM_X, y - 30f).near(a))
        assertTrue("the next a¹ is the staff's ink", row.at(second, y).isNear(LightFluteColors.text))
        // The next head's box, the lines' rows left out. It starts about 2 dp right of the first note's ring, whose yellow
        // is E's own colour: keep it no wider.
        val lines = (0..4).map { StaffGeometry.TOP_LINE_Y + room + it * StaffGeometry.LINE_GAP }
        val d = compose.density
        val rows = (with(d) { (y - StaffGeometry.HEAD_RY - 1.5f).dp.roundToPx() }..with(d) { (y + StaffGeometry.HEAD_RY + 1.5f).dp.roundToPx() })
            .filter { py -> lines.none { abs(it - py / d.density) < 1.6f } }
        val across = with(d) { (second - StaffGeometry.HEAD_RX - 1.5f).dp.roundToPx() }..with(d) { (second + StaffGeometry.HEAD_RX + 1.5f).dp.roundToPx() }
        assertNoLettersColour("the next a¹'s head", rows.flatMap { py -> across.map { row[it, py] } })
    }

    /** The current note's own sharp, its dot and the tie between its pieces take its shade. */
    @Test
    fun the_current_notes_own_sign_and_tie_take_its_colour() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(66, HoldLength.QUARTER))), selected = 0))
        val f = StaffGeometry.yOf(StaffNotes.positionOf(65))
        val step = compose.onNodeWithContentDescription("F♯4, 1 beat").captureToImage().toPixelMap()
        assertTrue("the sharp is F's shade", signInk(step, 13f, f, LightFluteColors.litNote[3]) > 0)
        assertEquals("and has no ink", 0, signInk(step, 13f, f, LightFluteColors.text))
        // A whole a¹ after a quarter runs over the bar line: a dotted half and a quarter, tied, and the whole note is current.
        state.value = FluteUiState(score = score(listOf(note(69, HoldLength.QUARTER), note(69, HoldLength.WHOLE))), selected = 1)
        val row = tuneRow()
        val a = LightFluteColors.litNote[5]
        val y = StaffGeometry.yOf(StaffNotes.positionOf(69)) + roomOf(row)
        val origin = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP
        val marks = StaffLine.of(state.value.score).marks
        val heads = stepPlaces(marks, marks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }).getValue(1).heads.map { origin + it }
        assertTrue("the dotted half's dot is A's shade", row.at(heads[0] + StaffGeometry.DOT_X, y).near(a))
        // The tie at its lowest, 136.5 dp: clear of the lines at 129 and 147.
        val middle = (heads[0] + heads[1]) / 2
        val tie = y + (StaffGeometry.TIE_START + StaffGeometry.TIE_CONTROL) / 2
        assertTrue("the tie is A's shade", row.countNear(a, middle - 1f, middle + 1f, tie) > 0)
    }

    /** Under a beam the current note's head is its shade; the beam, which its neighbours share, stays the staff's ink. */
    @Test
    fun a_current_note_under_a_beam_is_its_colour_and_the_beam_stays_ink() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(60, HoldLength.EIGHTH), note(67, HoldLength.EIGHTH))), selected = 0))
        val row = tuneRow()
        val room = roomOf(row)
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        // c¹ sits on its ledger line (165 dp) and g¹ on the line at 129: read each 4 dp over its middle.
        val c1 = StaffGeometry.yOf(StaffNotes.positionOf(60)) + room - 4f
        val g1 = StaffGeometry.yOf(StaffNotes.positionOf(67)) + room - 4f
        assertTrue("c¹'s head is C's shade", row.countNear(LightFluteColors.litNote[0], first - 5f, first + 5f, c1) > 0)
        // Its ledger line stays ink: read it between the head (to 9.6 dp) and the ring (from 12 dp), on the line itself.
        val ledger = StaffGeometry.yOf(StaffNotes.positionOf(60)) + room
        assertTrue("c¹'s ledger line is the staff's ink", row.at(first - 10.8f, ledger).isNear(LightFluteColors.text))
        assertTrue("g¹'s head is the staff's ink", row.at(first + StaffGeometry.BEAT_WIDTH, g1).isNear(LightFluteColors.text))
        val (c, g) = first + StaffGeometry.STEM_X to first + StaffGeometry.BEAT_WIDTH + StaffGeometry.STEM_X
        val gTop = StaffGeometry.yOf(StaffNotes.positionOf(67)) - StaffGeometry.STEM_REACH + room
        val line = StaffGeometry.BeamLine(c, gTop + StaffGeometry.BEAM_MAX_SLANT, g, gTop)
        // 2 dp under the beam's top edge: about 96.5, 90 and 83.5 dp, each at least 2 dp clear of a line.
        fun beamAt(x: Float) = row.at(x, line.yAt(x) + 2f)
        assertTrue("the beam right of c¹'s stem is ink", beamAt(c + 4f).near(LightFluteColors.text))
        assertTrue("midway", beamAt((c + g) / 2).near(LightFluteColors.text))
        assertTrue("left of g¹'s stem", beamAt(g - 4f).near(LightFluteColors.text))
    }

    /**
     * A note still growing under its key is current too (`litIndex` falls back to `heldIndex`): its head is its shade over
     * the held step's yellow band. The other tests make a note current by choosing it; this one by holding its key.
     */
    @Test
    fun a_held_note_is_its_colour_too() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(69, HoldLength.QUARTER))), held = Held(69, index = 0)))
        val row = tuneRow()
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        // a¹ stands in a space: its middle at 120 dp. The head is drawn over the band.
        val y = StaffGeometry.yOf(StaffNotes.positionOf(69)) + roomOf(row)
        assertTrue("the held a¹ is A's shade", row.at(first, y).near(LightFluteColors.litNote[5]))
    }

    /**
     * A held E is gold on the band's yellow (Rainbow, since 2026-12-01): about 2.9 to 1 on it by day, where 2.0.2's E,
     * the band's own `Sun`, read 1.2 and was lost in it.
     */
    @Test
    fun a_held_e_is_gold_and_stands_out_from_its_band() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(64, HoldLength.QUARTER))), held = Held(64, index = 0)))
        val row = tuneRow()
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        // e¹ is on the bottom line: read 4 dp over its middle, clear of the line.
        val head = row.at(first, StaffGeometry.yOf(StaffNotes.positionOf(64)) + roomOf(row) - 4f)
        // 10 dp left of the head at 100 dp: far over its ring, clear of its stem and of the lines at 93 and 111.
        val band = row.at(first - 10f, 100f + roomOf(row))
        val expected = LightFluteColors.heldBand.compositeOver(LightFluteColors.card)
        assertTrue("the sample is the band, $expected, not $band", band.isNear(expected))
        assertTrue("the held e¹ is E's gold, not $head", head.near(NoteLetterColors[2]))
        val contrast = (maxOf(head.luminance(), band.luminance()) + 0.05f) / (minOf(head.luminance(), band.luminance()) + 0.05f)
        assertTrue("the held e¹ reads $contrast to 1 on its band, needs 2.5", contrast >= 2.5f)
    }

    /**
     * The held step's band is the theme's (`FluteColors.heldBand`): weaker at night since the evening of 2026-11-30 (the
     * user's "ok"), so the current note's stronger shade of then read about 3 to 1 on it where it read 2.
     */
    @Test
    fun at_night_the_held_band_is_the_nights_weaker_sun() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(69, HoldLength.QUARTER))), held = Held(69, index = 0)), dark = true)
        val row = tuneRow()
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        // 10 dp left of the head and 20 over its middle: 22 dp from it, clear of its ring (16), its stem, and of the lines
        // at 93 and 111 (100 dp).
        val band = row.at(first - 10f, 100f + roomOf(row))
        val expected = DarkFluteColors.heldBand.compositeOver(DarkFluteColors.card)
        assertTrue("the band at night is $expected, not $band", band.isNear(expected))
    }

    /** The colour goes with the ring: when the choice moves on, the note left is the staff's ink again at once. */
    @Test
    fun when_the_choice_moves_on_the_first_note_is_ink_again() {
        needsDevice()
        show(FluteUiState(score = score(listOf(note(69, HoldLength.QUARTER), note(69, HoldLength.QUARTER))), selected = 0))
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        val second = first + StaffGeometry.BEAT_WIDTH
        val before = tuneRow()
        val y = StaffGeometry.yOf(StaffNotes.positionOf(69)) + roomOf(before)
        assertTrue("the first a¹ is A's shade while it is chosen", before.at(first, y).near(LightFluteColors.litNote[5]))
        state.value = state.value.copy(selected = 1)
        val after = tuneRow()
        assertTrue("then the staff's ink", after.at(first, y).isNear(LightFluteColors.text))
        assertTrue("and the second a¹ is A's shade", after.at(second, y).near(LightFluteColors.litNote[5]))
    }

    /**
     * The theme switched while a note is current: it stays its letter's colour, the same in both themes since 2026-12-01
     * (each theme had its own shade before).
     */
    @Test
    fun switching_the_theme_keeps_the_current_note_its_letters_colour() {
        needsDevice()
        val night = mutableStateOf(false)
        val tune = score(listOf(note(67, HoldLength.QUARTER)))
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                FluteAssistantTheme(darkTheme = night.value) {
                    FluteContent(state = FluteUiState(score = tune, selected = 0).onWritingScreen(), metronome = MetronomeUiState(config = MetronomeConfig(bpm = 120)), actions = FluteActions())
                }
            }
        }
        val first = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.HEAD_X
        fun assertG(colors: FluteColors) {
            val row = tuneRow()
            // g¹ is on the line at 129: read 4 dp over its middle.
            val y = StaffGeometry.yOf(StaffNotes.positionOf(67)) + roomOf(row) - 4f
            assertTrue("the head is G's shade", row.at(first, y).isNear(colors.litNote[4]))
        }
        assertG(LightFluteColors)
        night.value = true
        assertG(DarkFluteColors)
    }

    // ---- The staff's room for a tune above c³ (2026-11-18) ----

    private val upToC7 = listOf(note(72, HoldLength.QUARTER), note(96, HoldLength.QUARTER))

    @Test
    fun a_tune_up_to_c4_leaves_the_keys_where_they_stand() {
        show(FluteUiState(score = score(twoNotes)))
        val staff = compose.onNodeWithContentDescription("Your tune, 2 notes").getBoundsInRoot()
        val keys = compose.onNodeWithContentDescription("Flute keys").getBoundsInRoot()
        state.value = FluteUiState(score = score(upToC7))
        val high = compose.onNodeWithContentDescription("Your tune, 2 notes").getBoundsInRoot()
        assertTrue("the staff's box keeps its height: $staff, $high", abs((high.height - staff.height).value) <= 0.5f && abs((high.top - staff.top).value) <= 0.5f)
        assertEquals(keys, compose.onNodeWithContentDescription("Flute keys").getBoundsInRoot())
        compose.onNode(hasContentDescription("C7, 1 beat") and hasAnyAncestor(hasContentDescription("Your tune, 2 notes"))).assertIsDisplayed()
    }

    @Test
    fun on_a_653_dp_tab_the_box_is_257_and_a_tune_up_to_c4_is_fitted_into_it() {
        // 292 until 2026-12-10, when the box became 257 at every height and the keys took the rest (call 6).
        assertTheBoxStands(tab = 653.dp, box = TuneStaffHeight)
    }

    @Test
    fun on_a_tab_too_short_the_box_is_the_released_257_and_the_tab_scrolls() {
        // Under the writing screen's least (`WritingFitsHeight`, 574 since 2026-12-10; 600 fitted it): the keys keep their
        // least and the screen scrolls to them.
        assertTheBoxStands(tab = 540.dp, box = TuneStaffHeight)
        val screen = compose.onNodeWithTag(WRITING_SCREEN_TAG)
        assertTrue("the writing screen scrolls", screen.fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsActions.ScrollBy))
        val sponge = compose.onNodeWithContentDescription("Erase the last note")
        assertTrue("the sponge starts under the tab", sponge.getUnclippedBoundsInRoot().bottom > screen.getBoundsInRoot().bottom)
        sponge.performScrollTo()
        assertTrue("the sponge is reached", sponge.getUnclippedBoundsInRoot().bottom <= screen.getBoundsInRoot().bottom + 0.5.dp)
    }

    /** On a [tab] that tall the staff's box is [box], whatever the tune, and the keys never move under it. */
    private fun assertTheBoxStands(tab: Dp, box: Dp) {
        show(FluteUiState(score = score(twoNotes)), height = tab)
        val staff = compose.onNodeWithContentDescription("Your tune, 2 notes").getUnclippedBoundsInRoot()
        val keys = compose.onNodeWithContentDescription("Flute keys").getUnclippedBoundsInRoot()
        assertTrue("the staff's box is ${staff.height}, expected $box", abs((staff.height - box).value) <= 1f)
        state.value = FluteUiState(score = score(upToC7))
        val high = compose.onNodeWithContentDescription("Your tune, 2 notes").getUnclippedBoundsInRoot()
        assertTrue("with a tune up to c4 the box is ${high.height}, expected $box", abs((high.height - box).value) <= 1f)
        assertEquals(keys, compose.onNodeWithContentDescription("Flute keys").getUnclippedBoundsInRoot())
    }

    @Test
    fun a_tune_up_to_c4_keeps_the_listening_room_while_it_runs() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)), height = 653.dp)
        val ordinary = compose.onNodeWithContentDescription("Your tune, 2 notes").getUnclippedBoundsInRoot()
        val stop = compose.onNodeWithText("Stop").getBoundsInRoot()
        val animal = compose.onNodeWithTag(WALKING_ANIMAL_TAG).getUnclippedBoundsInRoot()
        val animalY = (animal.top + animal.bottom) / 2 - ordinary.top
        assertTrue("over a tune up to c3 the animal walks at 27 as before, was $animalY", abs((animalY - 27.dp).value) <= 1f)
        state.value = FluteUiState(score = score(upToC7), listening = Listening(index = 0))
        val high = compose.onNodeWithContentDescription("Your tune, 2 notes").getUnclippedBoundsInRoot()
        assertTrue("a tune up to c4 runs ${high.height} tall, no taller than ${ordinary.height}", high.height <= ordinary.height + 1.dp)
        assertTrue("Stop stays where it was", abs((compose.onNodeWithText("Stop").getBoundsInRoot().top - stop.top).value) <= 1f)
        val animalHigh = compose.onNodeWithTag(WALKING_ANIMAL_TAG).getUnclippedBoundsInRoot()
        val animalYHigh = (animalHigh.top + animalHigh.bottom) / 2 - high.top
        assertTrue("over a tune up to c4 the animal walks higher, at $animalYHigh", abs((animalYHigh - 20.86.dp).value) <= 1f)
    }

    // ---- The octave pills (2026-11-18): c¹–h¹ … c⁴ over one row of letter keys named for the chosen octave ----

    private val tools = listOf("Sharp or flat for the next note", "Join to the next note", "Rest", "Breathe", "Erase the last note")

    @Test
    fun the_pills_stand_over_the_letters_and_the_tools_under_them() {
        show(FluteUiState())
        fun bounds(name: String) = compose.onNodeWithContentDescription(name).getBoundsInRoot()
        val pills = listOf("Octave 4", "Octave 5", "Octave 6", "Octave 7").map(::bounds)
        val letters = listOf("C4", "D4", "E4", "F4", "G4", "A4", "B4").map(::bounds)
        val (sign, join, rest, breath, erase) = tools.map(::bounds)
        val c = letters.first()
        for (key in letters) assertTrue("$key should share C4's row $c", abs((key.top - c.top).value) <= 1f && abs((key.width - c.width).value) <= 1f)
        for (key in listOf(sign, join, rest, breath, erase)) {
            assertTrue("$key should be one key wide in the row under the letters", abs((key.width - c.width).value) <= 1f && abs((key.top - sign.top).value) <= 1f)
        }
        assertTrue("the tools $sign under the letters $c", sign.top >= c.bottom)
        for ((pill, next) in pills.zipWithNext()) assertTrue("$pill left of $next, level", pill.right <= next.left && abs((pill.top - next.top).value) <= 1f)
        assertTrue("the pills ${pills.first()} over the letters $c", pills.first().bottom <= c.top + 1.dp)
        assertTrue("the pills span the keys", abs((pills.first().left - c.left).value) <= 1f && abs((pills.last().right - letters.last().right).value) <= 1f)
        // The tools stand in columns 1 2, 4 5 and 7.
        assertTrue("♯♭ under C", abs((sign.left - letters[0].left).value) <= 1f)
        assertTrue("⌒ under D", abs((join.left - letters[1].left).value) <= 1f)
        assertTrue("💤 under F", abs((rest.left - letters[3].left).value) <= 1f)
        assertTrue("😮‍💨 under G", abs((breath.left - letters[4].left).value) <= 1f)
        assertTrue("🧽 under B", abs((erase.right - letters[6].right).value) <= 1f)
        assertTrue("a key should be 58 dp tall, was ${c.height}", abs((c.height - 58.dp).value) <= 0.5f)
        assertTrue("a key should be 48 dp wide on a 412 dp phone, was ${c.width}", c.width >= 47.dp)
        // The pill is 40 dp tall with a 3 dp shadow (32 until 2026-11-19: "very hard to read"), and the 8 dp under it are its too.
        assertTrue("a pill is touched over at least 50 dp, was ${pills.first().height}", pills.first().height >= 50.dp)
        val name = compose.onNodeWithText("C4–B4", useUnmergedTree = true).getBoundsInRoot()
        assertTrue("the pill's name is drawn at about 22 dp: its line is ${name.height} tall", name.height >= 24.dp)
        compose.onNodeWithContentDescription("Octave 4").assertIsSelected()
        compose.onNodeWithContentDescription("Octave 5").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
    }

    @Test
    fun a_pill_renames_the_keys() {
        show(FluteUiState())
        val before = compose.onNodeWithContentDescription("D4").getBoundsInRoot()
        state.value = state.value.copy(octave = 3)
        for (name in listOf("C6", "D6", "E6", "F6", "G6", "A6", "B6")) compose.onNodeWithContentDescription(name).assertIsEnabled()
        compose.onNodeWithContentDescription("D4").assertDoesNotExist()
        compose.onNodeWithContentDescription("Octave 6").assertIsSelected()
        assertEquals("the same key, named d3 now", before, compose.onNodeWithContentDescription("D6").getBoundsInRoot())
        compose.onNodeWithText("D6", useUnmergedTree = true).assertExists() // the name is on the key, not only said
    }

    @Test
    fun in_octave_four_only_c_is_a_key() {
        show(FluteUiState(octave = 4))
        compose.onNodeWithContentDescription("C7").assertIsEnabled()
        for (name in listOf("D7", "E7", "F7", "G7", "A7", "B7")) compose.onNodeWithContentDescription(name).assertIsNotEnabled()
        state.value = state.value.copy(signWaiting = true)
        compose.onNodeWithContentDescription("C7").assertIsNotEnabled()
    }

    @Test
    fun tapping_a_pill_reports_its_octave() {
        show(FluteUiState())
        compose.onNodeWithContentDescription("Octave 6").performTouchInput { down(center) }
        assertEquals("on the finger going down", listOf(3), octaves)
        compose.onNodeWithContentDescription("Octave 6").performTouchInput { up() }
        compose.onNodeWithContentDescription("Octave 7").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(3, 4), octaves)
    }

    @Test
    fun a_key_held_while_the_octave_changes_is_not_let_go() {
        // The key's name goes from C4 to C5 under the finger; it still sounds C4, and the same finger lets it go.
        show(FluteUiState())
        compose.onNodeWithContentDescription("C4").performTouchInput { down(center) }
        compose.runOnIdle { state.value = state.value.copy(octave = 2) }
        compose.waitForIdle()
        assertTrue("let go of while still held: $released", released.isEmpty())
        compose.onNodeWithContentDescription("C5").performTouchInput { up() }
        assertEquals(listOf(0), pressed)
        assertEquals(listOf(0), released)
    }

    @Test
    fun the_pills_show_the_notes_of_their_octave() {
        // The user, 2026-11-18: "replace 1, 2, 3, 4 labels with c1-h1, c2-h2, c3-h3, and c4".
        show(FluteUiState())
        for (range in listOf("C4–B4", "C5–B5", "C6–B6", "C7")) compose.onNodeWithText(range, useUnmergedTree = true).assertExists()
        compose.onNodeWithText("4", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun in_croatian_the_pills_show_c1_to_h1_and_the_keys_carry_the_octave() {
        show(FluteUiState(octave = 3), Locale.forLanguageTag("hr"))
        for (range in listOf("c1–h1", "c2–h2", "c3–h3", "c4")) compose.onNodeWithText(range, useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Oktava 3").assertIsSelected()
        compose.onNodeWithContentDescription("Oktava 1").assertExists()
        compose.onNodeWithContentDescription("d3").assertIsEnabled()
        compose.onNodeWithContentDescription("h3").assertIsEnabled()
    }

    // A step chosen on the staff for the keys to change (since 2026-11-24, spec 2026-11-24-flute-edit-a-note-design.md).

    @Test
    fun a_tap_on_a_step_chooses_it() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), note(64, HoldLength.HALF)))))
        compose.onNodeWithContentDescription("E4, 2 beats").performClick()
        assertEquals(listOf(1), stepTaps)
    }

    @Test
    fun the_chosen_step_is_selected_and_the_sponge_says_so() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), note(64, HoldLength.HALF))), selected = 1))
        compose.onNodeWithContentDescription("E4, 2 beats").assertIsSelected()
        // Unchosen steps say nothing about it, or a screen reader says "not selected" on every one.
        compose.onNodeWithContentDescription("C4, 1 beat").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        compose.onNodeWithContentDescription("Erase the chosen note").assertIsEnabled()
        compose.onNodeWithContentDescription("Erase the last note").assertDoesNotExist()
    }

    @Test
    fun holding_erase_with_a_chosen_note_erases_once() {
        show(FluteUiState(score = score(List(6) { note(60 + it, HoldLength.QUARTER) }), selected = 2))
        compose.onNodeWithContentDescription("Erase the chosen note").assertExists()
        // Found by either name: the first erase lets the choice go and the key is renamed under the finger.
        val sponge = compose.onNode(hasContentDescription("Erase the", substring = true))
        compose.mainClock.autoAdvance = false
        sponge.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_500)
        sponge.performTouchInput { up() }
        assertEquals("the first erase lets the choice go, and the hold goes on no further", 1, erases)
        // The same hold with nothing chosen repeats, so the clock did reach the repeats.
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Erase the last note").assertExists()
        compose.mainClock.autoAdvance = false
        sponge.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_500)
        sponge.performTouchInput { up() }
        assertTrue("held with nothing chosen it repeats", erases > 2)
    }

    @Test
    fun a_held_sponge_whose_press_only_cancelled_erases_no_more_until_the_next_press() {
        // A waiting ⌒, ♯♭ or the sticker face goes first, and the view model answers false (since 2026-12-10, the user's
        // yes to the review): the hold stops there, as a hold on a chosen note does, and the next press erases.
        show(FluteUiState(score = score(List(6) { note(60 + it, HoldLength.QUARTER) }), joinWaiting = true))
        eraseAnswers += false
        val sponge = compose.onNodeWithContentDescription("Erase the last note")
        compose.mainClock.autoAdvance = false
        sponge.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_500)
        sponge.performTouchInput { up() }
        assertEquals("the press only cancelled, and the hold went no further", 1, erases)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        sponge.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(400L + 2 * 120L + 60L)
        sponge.performTouchInput { up() }
        assertTrue("the next hold erases and repeats ($erases)", erases >= 4)
    }

    @Test
    fun a_held_sponge_stops_at_a_repeat_that_only_cancelled() {
        // A ♯♭ tapped with another finger under a held sponge: the next repeat drops it, and the hold ends there.
        show(FluteUiState(score = score(List(6) { note(60 + it, HoldLength.QUARTER) })))
        eraseAnswers += listOf(true, true, false)
        val sponge = compose.onNodeWithContentDescription("Erase the last note")
        compose.mainClock.autoAdvance = false
        sponge.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_500)
        sponge.performTouchInput { up() }
        assertEquals("two erases, then the cancel ended the hold", 3, erases)
    }

    @Test
    fun a_breath_can_be_chosen_and_shows_it() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), Breath, note(64, HoldLength.HALF)))))
        compose.onNodeWithContentDescription("Breathe here").performClick()
        assertEquals(listOf(1), stepTaps)
        state.value = state.value.copy(selected = 1)
        compose.onNodeWithContentDescription("Breathe here").assertIsSelected()
    }

    @Test
    fun steps_cannot_be_chosen_while_the_tune_runs() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), note(64, HoldLength.HALF))), playing = Playing(0)))
        compose.onNodeWithContentDescription("E4, 2 beats").performClick()
        assertTrue(stepTaps.isEmpty())
    }

    @Test
    fun choosing_and_changing_a_step_does_not_scroll_the_staff() {
        val tune = List(24) { note(if (it == 3) 76 else 60, HoldLength.QUARTER) } // E5 is the fourth step
        show(FluteUiState(score = score(tune)))
        compose.onNodeWithContentDescription("Your tune, 24 notes").performTouchInput { swipeRight() } // back to the start
        compose.waitForIdle()
        val before = compose.onNodeWithContentDescription("E5, 1 beat").getBoundsInRoot().left
        state.value = state.value.copy(selected = 3)
        compose.waitForIdle()
        state.value = state.value.copy(held = Held(76, index = 3, replaces = true))
        compose.waitForIdle()
        assertEquals(before, compose.onNodeWithContentDescription("E5, 1 beat").getBoundsInRoot().left)
    }

    @Test
    fun a_step_let_go_leaves_the_staff_where_it_is_until_a_key_writes_at_the_end() {
        val tune = List(24) { note(if (it == 3) 76 else 60, HoldLength.QUARTER) } // E5 is the fourth step
        show(FluteUiState(score = score(tune)))
        compose.onNodeWithContentDescription("Your tune, 24 notes").performTouchInput { swipeRight() } // back to the start
        compose.waitForIdle()
        fun e5() = compose.onNodeWithContentDescription("E5, 1 beat").getBoundsInRoot().left
        val before = e5()
        state.value = state.value.copy(selected = 2)
        compose.waitForIdle()
        state.value = state.value.copy(selected = null) // the same tap again lets it go
        compose.waitForIdle()
        assertEquals("let go", before, e5())
        state.value = state.value.copy(selected = 5)
        compose.waitForIdle()
        state.value = state.value.copy(score = score(tune.filterIndexed { index, _ -> index != 5 }), selected = null) // 🧽 on it
        compose.waitForIdle()
        assertEquals("erased", before, e5())
        // The next key writes at the end, and the staff follows it there again.
        state.value = state.value.copy(score = score(state.value.tune + note(67, HoldLength.EIGHTH)), held = Held(67, index = 23))
        compose.waitForIdle()
        compose.onNodeWithContentDescription("G4, half a beat").assertIsDisplayed()
    }

    @Test
    fun a_tap_beside_the_notes_lets_the_chosen_step_go() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), note(64, HoldLength.HALF))), selected = 1))
        compose.onNodeWithContentDescription("Your tune, 2 notes").performTouchInput { click(Offset(width - 4f, height / 2f)) }
        assertEquals(1, stageTaps)
        compose.onNodeWithContentDescription("E4, 2 beats").performClick()
        assertEquals("a note's tap is the note's", 1, stageTaps)
        assertEquals(listOf(1), stepTaps)
    }

    @Test
    fun the_stage_takes_no_tap_while_the_tune_runs() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER), note(64, HoldLength.HALF))), playing = Playing(0)))
        compose.onNodeWithContentDescription("Your tune, 2 notes").performTouchInput { click(Offset(width - 4f, height / 2f)) }
        assertEquals(0, stageTaps)
    }

    /**
     * A rest's 💤 in its name pill is a picture, sized in dp as everything on the staff: the largest text leaves it
     * its size, inside the pill (the review of 2026-11-24: it was a size in sp, twice as large at twice the text).
     */
    @Test
    fun a_rests_sleep_emoji_does_not_grow_with_the_text_size() {
        val fontScale = mutableStateOf(1f)
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = fontScale.value)) {
                    FluteContent(
                        state = FluteUiState(score = score(listOf(rest(HoldLength.QUARTER)))).onWritingScreen(),
                        metronome = MetronomeUiState(),
                        actions = FluteActions(),
                    )
                }
            }
        }
        fun sleep() = compose.onNodeWithTag(REST_SLEEP_TAG, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val normal = sleep()
        fontScale.value = 2f
        compose.waitForIdle()
        val large = sleep()
        assertEquals("its width", normal.width.value, large.width.value, 0.5f)
        assertEquals("its height", normal.height.value, large.height.value, 0.5f)
    }

    // ---- A tune from a file on the shelf (stage 2, spec "The shelf") ----

    private val waitingTune = Opened.Tune(score(listOf(note(72, HoldLength.WHOLE))))

    private val refusalLines = mapOf(
        Refusal.NOT_A_TUNE to "🙈 The app can't read this file",
        Refusal.NOT_WRITTEN_YET to "🙈 The app can't write this tune yet",
        Refusal.OFF_THE_FLUTE to "🙈 This tune has notes the flute doesn't have",
        Refusal.TOO_LONG to "🙈 This tune is too long",
    )

    private val refusalLinesHr = mapOf(
        Refusal.NOT_A_TUNE to "🙈 Aplikacija ne može pročitati ovu datoteku",
        Refusal.NOT_WRITTEN_YET to "🙈 Aplikacija još ne zna zapisati ovu pjesmu",
        Refusal.OFF_THE_FLUTE to "🙈 Ova pjesma ima note koje flauta nema",
        Refusal.TOO_LONG to "🙈 Ova je pjesma preduga",
    )

    @Test
    fun a_waiting_tune_shows_the_shelf_with_its_line() {
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = threeNoteCookie, incoming = waitingTune))
        compose.onNodeWithText("🎵 Tap a book for the new tune").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cookie, 3 notes").assertIsDisplayed()
        compose.onNodeWithText("Play").assertDoesNotExist()
    }

    /** With a screen reader the shelf's line speaks up by itself, in words without its emoji (2026-12-02). */
    @Test
    fun a_waiting_tune_s_line_is_said_to_a_screen_reader_without_its_emoji() {
        show(FluteUiState(incoming = waitingTune))
        compose.assertAnnounced("🎵 Tap a book for the new tune", said = "Tap a book for the new tune")
    }

    @Test
    fun a_waiting_tune_s_line_is_in_croatian() {
        show(FluteUiState(incoming = waitingTune), locale = Locale.forLanguageTag("hr"))
        compose.onNodeWithText("🎵 Dodirni knjigu za novu pjesmu").assertIsDisplayed()
    }

    @Test
    fun every_book_takes_the_tap_while_a_tune_waits() {
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = threeNoteCookie, incoming = waitingTune))
        compose.onNodeWithContentDescription("Cookie, 3 notes").performClick()
        compose.onNodeWithContentDescription("Cupcake, empty").performClick()
        compose.onNodeWithContentDescription("Lollipop, open now").performClick()
        assertEquals(listOf(1, 2, 0), placed)
        assertEquals(emptyList<Int>(), chosenBooks)
    }

    @Test
    fun back_gives_the_tune_up() {
        show(FluteUiState(incoming = waitingTune))
        back.press(compose)
        assertEquals(1, incomingDrops)
        assertEquals(emptyList<Int>(), placed)
    }

    @Test
    fun each_refusal_has_its_line() {
        show(FluteUiState(incoming = Opened.Refused(Refusal.NOT_A_TUNE)))
        for ((reason, line) in refusalLines) {
            state.value = state.value.copy(incoming = Opened.Refused(reason))
            compose.onNodeWithText(line).assertIsDisplayed()
        }
    }

    @Test
    fun each_refusal_has_its_line_in_croatian() {
        show(FluteUiState(incoming = Opened.Refused(Refusal.NOT_A_TUNE)), locale = Locale.forLanguageTag("hr"))
        for ((reason, line) in refusalLinesHr) {
            state.value = state.value.copy(incoming = Opened.Refused(reason))
            compose.onNodeWithText(line).assertIsDisplayed()
        }
    }

    /** What a tap on a book does after a refusal is the view model's to say (`placeIncoming`), as with a tune waiting. */
    @Test
    fun after_a_refusal_a_tap_on_a_book_is_handed_on_like_any_other() {
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = threeNoteCookie, incoming = Opened.Refused(Refusal.TOO_LONG)))
        compose.onNodeWithContentDescription("Cookie, 3 notes").performClick()
        assertEquals(listOf(1), placed)
        assertEquals(emptyList<Int>(), chosenBooks)
        assertEquals(0, incomingDrops)
    }

    @Test
    fun the_shelf_at_rest_has_no_line() {
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = threeNoteCookie), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        compose.onNodeWithContentDescription("Cookie, 3 notes").assertIsDisplayed()
        (refusalLines.values + "🎵 Tap a book for the new tune").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
    }

    /**
     * A 360 x 640 dp phone leaves the tab about 470 dp (`the_shelf_fits_a_short_phone_without_scrolling`): in Croatian,
     * at twice the text, each refusal stays whole on at most two lines, and the six books are in the tab with no scroll.
     */
    @Test
    fun the_longest_line_is_whole_and_the_six_books_fit_the_smallest_phone() {
        state = mutableStateOf(FluteUiState(books = threeNoteCookie, incoming = Opened.Refused(Refusal.NOT_A_TUNE)))
        compose.setContent {
            LocaleProvider(Locale.forLanguageTag("hr")) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    Box(Modifier.size(360.dp, 470.dp)) {
                        FluteContent(state = state.value.ticked(), metronome = MetronomeUiState(), actions = FluteActions())
                    }
                }
            }
        }
        val books = listOf("Lizalica, otvorena pjesmica", "Keks, 3 note", "Muffin, prazna pjesmica", "Krafna, prazna pjesmica", "Sladoled, prazna pjesmica", "Bombon, prazna pjesmica")
        for ((reason, line) in refusalLinesHr) {
            state.value = state.value.copy(incoming = Opened.Refused(reason))
            val node = compose.onNodeWithText(line)
            assertWhole("360 dp, hr, text 2, $reason", node, textScale = 2f)
            val layouts = mutableListOf<TextLayoutResult>()
            node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            assertTrue("$reason: ${layouts.single().lineCount} lines", layouts.single().lineCount <= 2)
            for (book in books) {
                val bounds = compose.onNodeWithContentDescription(book).getUnclippedBoundsInRoot()
                assertTrue("$reason: $book at $bounds", bounds.top >= 0.dp && bounds.bottom <= 470.dp && bounds.left >= 0.dp && bounds.right <= 360.dp)
            }
        }
    }

    // ---- A written note's own spelling (since 2026-12-02, spec `2026-12-02-file-spelling-reading-design.md`) ----

    /** E minor's D♯5 and E5 as a file brings them, under one sharp: D♯ is written D♯, never E♭. */
    private val dSharpTune = score(
        Sounding(WrittenPitch(Letter.D, 1, 5), Duration.QUARTER),
        Sounding(WrittenPitch(Letter.E, 0, 5), Duration.QUARTER),
        key = KeySignature(1),
    )

    @Test
    fun a_written_d_sharp_is_named_as_written() {
        show(FluteUiState(score = dSharpTune))
        compose.onNodeWithContentDescription("D♯5, 1 beat").assertExists()
        compose.onAllNodesWithText("D♯5", useUnmergedTree = true).assertCountEquals(1) // its name pill
        compose.onAllNodesWithText("E♭5", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun the_live_bubble_spells_the_written_note() {
        show(FluteUiState(score = dSharpTune, listening = Listening(index = 0, heardNow = 75)))
        compose.onAllNodesWithText("D♯5", useUnmergedTree = true).assertCountEquals(2) // the pill and the bubble under it
        compose.onAllNodesWithText("E♭5", useUnmergedTree = true).assertCountEquals(0)
        state.value = state.value.copy(listening = Listening(index = 0, heardNow = 76))
        compose.onAllNodesWithText("E5", useUnmergedTree = true).assertCountEquals(2) // E5's own pill, and the note played instead
    }

    /** The final review of 2026-12-02: the fingering over "Check your fingers" names the wanted note as written. */
    @Test
    fun the_wanted_notes_fingering_is_named_as_written() {
        show(FluteUiState(score = dSharpTune, listening = Listening(index = 0, wrong = WrongNote(0, 76))))
        compose.onNodeWithContentDescription("Fingering for D♯5").assertExists()
        compose.onNodeWithContentDescription("Fingering for E♭5").assertDoesNotExist()
    }

    @Test
    fun a_written_d_sharp_is_named_in_croatian_as_written() {
        show(FluteUiState(score = dSharpTune), Locale.forLanguageTag("hr"))
        compose.onAllNodesWithText("dis2", useUnmergedTree = true).assertCountEquals(1)
        compose.onAllNodesWithText("es2", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun the_live_bubble_under_a_written_d_sharp_is_ds_colour() {
        needsDevice()
        show(FluteUiState(score = dSharpTune, listening = Listening(index = 0, heardNow = 75)))
        // D♯ carries its ♯ under one sharp, so its marks row stands a sign's room in.
        val row = marksRow(compose.onNodeWithContentDescription("D♯5, 1 beat").captureToImage().toPixelMap(), signRoom = StaffGeometry.ACCIDENTAL_ROOM)
        val d = noteColor(WrittenPitch(Letter.D, 1, 5))
        assertTrue("the D♯ heard should fill a bubble in D's colour", row.count { it.near(d) } > row.size / 3)
        assertTrue("never E's gold", row.none { it.near(noteColor(64)) })
    }

    @Test
    fun the_ready_line_names_the_first_note_as_written() {
        show(FluteUiState(score = dSharpTune, listening = Listening(index = 0, countIn = true)))
        compose.onNodeWithText("🪈 Get ready: D♯5").assertExists()
    }

    @Test
    fun a_cover_names_a_written_note_as_written() {
        val books = List(6) { Book() }.toMutableList().also { it[1] = Book(dSharpTune) }
        show(FluteUiState(score = score(listOf(note(67, HoldLength.HALF))), books = books), view = FluteView.FIRST)
        compose.onNodeWithContentDescription("Tune: Lollipop, tap to change").performClick()
        compose.onAllNodesWithText("D♯5", useUnmergedTree = true).assertCountEquals(1)
        compose.onAllNodesWithText("E♭5", useUnmergedTree = true).assertCountEquals(0)
    }
}
