// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.graphics.Paint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.score.Articulation.ACCENT
import hr.bertlab.fluteassistant.domain.score.Articulation.STACCATO
import hr.bertlab.fluteassistant.domain.score.Articulation.TENUTO
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.HairpinSpan
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.hairpins
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.isNear
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * The marks on the flute's staff (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The staff" and "The screen
 * reader"): what a step says, the ink they are drawn in, where they stand under a slur, what scrolls, and their size at
 * any text size.
 */
@RunWith(AndroidJUnit4::class)
class StaffMarksDrawTest {
    @get:Rule
    val compose = createComposeRule()

    /** The step lit, and the text size: changed after [show], which sets the content once. */
    private val lit = mutableStateOf<Int?>(null)
    private val fontScale = mutableFloatStateOf(1f)

    private fun show(score: Score, locale: Locale = Locale.ENGLISH) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale.floatValue)) {
                LocaleProvider(locale) {
                    Box(Modifier.requiredSize(412.dp, 300.dp).testTag(STAFF)) {
                        TuneStaff(score = score, litIndex = lit.value, heldIndex = null, under = MarkGeometry.under(score.line.items))
                    }
                }
            }
        }
    }


    /** The staff as drawn once it has settled: the row's first scroll waits for its measured width, a frame or two late. */
    private fun picture(): PixelMap {
        compose.mainClock.advanceTimeBy(SETTLE_MS)
        compose.waitForIdle()
        return compose.onNodeWithTag(STAFF).captureToImage().toPixelMap()
    }

    /** The pixels of [map] from [top] to [bottom] dp down, from [left] to [right] dp along. */
    private fun band(map: PixelMap, top: Float, bottom: Float, left: Float = 0f, right: Float = 412f): List<Color> {
        val density = compose.density.density
        val xs = (left * density).toInt() until minOf(map.width, (right * density).toInt())
        val ys = (top * density).toInt() until minOf(map.height, (bottom * density).toInt())
        return ys.flatMap { y -> xs.map { x -> map[x, y] } }
    }

    /** Fails, saying how many pixels and where, unless [a] and [b] are alike from [top] to [bottom] dp down, from [left] dp along. */
    private fun assertAlike(what: String, a: PixelMap, b: PixelMap, top: Float, bottom: Float, left: Float) {
        val density = compose.density.density
        val xs = (left * density).toInt() until minOf(a.width, b.width)
        val ys = (top * density).toInt() until minOf(a.height, b.height, (bottom * density).toInt())
        val differing = ys.flatMap { y -> xs.filter { x -> a[x, y] != b[x, y] }.map { x -> x to y } }
        if (differing.isEmpty()) return
        val dp = { px: Int -> px / density }
        throw AssertionError(
            "$what: ${differing.size} pixels differ, x ${dp(differing.minOf { it.first })} to ${dp(differing.maxOf { it.first })} dp, " +
                "y ${dp(differing.minOf { it.second })} to ${dp(differing.maxOf { it.second })} dp",
        )
    }


    private fun inkIn(colors: List<Color>): Int = colors.count { it.alpha > 0.5f && it.luminance() < 0.4f }

    /** Where [map] is ink in the accents' rows ([ACCENT_TOP] to [ACCENT_BOTTOM] dp down), from [left] dp along, in its pixels. */
    private fun accentInkAt(map: PixelMap, left: Float): Set<Pair<Int, Int>> {
        val density = compose.density.density
        val xs = (left * density).toInt() until map.width
        val ys = (ACCENT_TOP * density).toInt() until minOf(map.height, (ACCENT_BOTTOM * density).toInt())
        return ys.flatMap { y -> xs.filter { x -> map[x, y].let { it.alpha > 0.5f && it.luminance() < 0.4f } }.map { x -> x to y } }.toSet()
    }

    /** A slur over three notes, the last one held: what draws under the pills, the arcs and the lit rectangle. */
    private val slurred = score(n(60, 4), n(64, 4, slurred = true), n(67, 4))

    /** How many pixels of [map] from [top] to [bottom] dp down are not the empty background (its bottom left pixel). */
    private fun drawnIn(map: PixelMap, top: Float, bottom: Float): Int {
        val background = map[0, map.height - 1]
        return band(map, top, bottom).count { it != background }
    }

    /**
     * A staff with no names row (on its side with a piano, since 2026-12-11) draws nothing under its box: no arc under the
     * pills of a slur and no lit rectangle reaching down to where the pills would be.
     */
    @Test
    fun with_no_names_row_nothing_is_drawn_under_the_staff() {
        needsDevice()
        compose.setContent {
            Box(Modifier.requiredSize(412.dp, 300.dp).testTag(STAFF)) {
                TuneStaff(score = slurred, litIndex = null, heldIndex = 2, namesRow = false)
            }
        }
        val map = picture()
        assertTrue("the held step's rectangle is drawn", band(map, StaffGeometry.TOP_LINE_Y, StaffGeometry.NAMES_TOP).any { it.isNear(LightFluteColors.litBand) })
        assertEquals("drawn under the box", 0, drawnIn(map, StaffGeometry.totalHeight(namesRow = false) + 1f, 300f))
    }

    /**
     * The first screen at rest draws no names (since 2026-12-10), and nothing that hangs from them: no arc under the pills of a
     * slur stands under the blank room (the review of 2026-12-11; it did until then).
     */
    @Test
    fun with_the_names_not_drawn_no_arc_stands_under_their_room() {
        needsDevice()
        compose.setContent {
            Box(Modifier.requiredSize(412.dp, 300.dp).testTag(STAFF)) {
                TuneStaff(score = slurred, litIndex = null, heldIndex = null, names = false)
            }
        }
        val map = picture()
        assertTrue("the slur is drawn", drawnIn(map, StaffGeometry.TOP_LINE_Y, StaffGeometry.NAMES_TOP) > 0)
        assertEquals("drawn under the staff", 0, drawnIn(map, StaffGeometry.NAMES_TOP + 1f, 300f))
    }

    @Test
    fun a_step_says_its_marks_after_its_name() {
        val marked = n(60, 4).copy(marks = Marks(setOf(STACCATO), loudness = Loudness.F, hairpin = Hairpin.CRESCENDO))
        show(score(marked, n(62, 4)))
        compose.onNodeWithContentDescription("C4, 1 beat, staccato, forte, crescendo begins").assertExists()
        compose.onNodeWithContentDescription("D4, 1 beat").assertExists()
    }

    @Test
    fun a_step_says_its_marks_in_croatian() {
        val marked = n(60, 4).copy(marks = Marks(setOf(ACCENT, TENUTO), fermata = true, loudness = Loudness.MP, hairpin = Hairpin.DIMINUENDO))
        show(score(marked), Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("c1, 1 doba, naglasak, tenuto, korona, mezzopiano, počinje decrescendo").assertExists()
    }

    @Test
    fun marks_are_drawn_in_ink_when_the_note_is_lit() {
        // On the JVM: the color handed to a mark is the staff's ink, lit or not.
        val ink = StaffInk(line = Color.Black, litNotes = List(7) { Color.Red }, band = Color.Yellow, symbols = Paint())
        assertEquals(Color.Black, markInk(ink))
        needsDevice()
        // c2's accent stands under the staff, on the lit rectangle when the note is lit (since 2026-12-12; clear of the lit
        // ring before): its ink is the same lit or not, the rectangle's yellow only under it.
        val tune = score(n(72, 4).copy(marks = Marks(setOf(ACCENT))), n(74, 4))
        show(tune)
        val plain = picture()
        lit.value = 0
        compose.waitForIdle()
        val litPicture = picture()
        val unlitInk = accentInkAt(plain, NOTES)
        val litInk = accentInkAt(litPicture, NOTES)
        assertTrue("the accent is drawn", unlitInk.size > 20)
        assertTrue("every ink pixel stays ink when lit: ${(unlitInk - litInk).size} do not", litInk.containsAll(unlitInk))
        assertTrue("and the accent grows no more than its edges: ${litInk.size} against ${unlitInk.size}", litInk.size <= unlitInk.size * 11 / 10)
        assertTrue("the rectangle is under it", band(litPicture, ACCENT_TOP, ACCENT_BOTTOM, left = NOTES).any { it.isNear(LightFluteColors.litBand) })
    }

    @Test
    fun marks_under_a_slurred_note_stand_inside_the_slur() {
        for (low in listOf(60, 62, 64, 67, 72)) {
            val marks = Marks(setOf(STACCATO, TENUTO, ACCENT))
            val tune = score(n(low, 4), n(low + 2, 4, slurred = true).copy(marks = marks), n(low + 4, 4, slurred = true).copy(marks = marks))
            val items = tune.line.items
            val under = MarkGeometry.under(items)
            val line = StaffLine.of(tune)
            val starts = StaffGeometry.itemStarts(line.marks, 1f, 1f)
            val places = stepPlaces(line.marks, starts)
            for (arc in line.slurs) {
                val curve = slurFor(arc, items, places, under)
                for (index in arc.from..arc.to) {
                    val x = places.getValue(index).heads.first()
                    val foot = MarkGeometry.underMarks(items[index]).maxOfOrNull { (it, middle) -> middle + MarkGeometry.markHeight(it) / 2 } ?: continue
                    // The slur's edge, not only its middle, passes under the marks.
                    val edge = curveY(curve, x) - StaffGeometry.SLUR_THICKNESS / 2
                    assertTrue("$low, step $index: the slur's edge at $edge under the marks' foot $foot", edge >= foot)
                }
            }
        }
    }

    @Test
    fun a_mark_scrolls_out_with_its_step_and_a_hairpin_whose_start_slid_out_is_drawn_from_the_rows_edge() {
        // The hairpin from the first step runs to the tune's end: built whatever part of it the row shows.
        val items: List<LineItem> = listOf(n(72, 4).copy(marks = Marks(setOf(STACCATO), loudness = Loudness.P, hairpin = Hairpin.CRESCENDO))) +
            List(30) { n(72 + it % 5, 4) }
        val tune = score(*items.toTypedArray())
        val line = StaffLine.of(tune)
        val starts = StaffGeometry.itemStarts(line.marks, 1f, 1f)
        val shapes = hairpinShapes(hairpins(tune.line.items), tune.line.items, line.marks, starts)
        assertEquals(1, shapes.size)
        assertEquals(starts.last() - MarkGeometry.HAIRPIN_END_AIR, shapes.single().x1, 0.5f)
        needsDevice()
        show(tune)
        val under = MarkGeometry.under(tune.line.items)
        val middle = MarkGeometry.loudBaseline(under) - MarkGeometry.HAIRPIN_OVER_BASE
        val edge = StaffGeometry.notesClip(tune.key)
        compose.onNodeWithContentDescription("Your tune, 31 notes").performScrollToIndex(12)
        compose.waitForIdle()
        // The first step, its p and its staccato have gone with the row; the hairpin from it is drawn from the row's edge.
        assertTrue("the hairpin at the row's left edge", inkIn(band(picture(), middle - 8f, middle + 8f, edge, edge + 6f)) > 0)
    }

    /**
     * The first screen's page goes on with a rest to the piano's end (`Performance.scoreToPlay`): a hairpin the child never
     * ended ran on under all of that rest. It ends where her own line does (the user's pick of 2026-12-22).
     */
    @Test
    fun a_hairpin_never_ended_ends_at_the_childs_last_note_not_under_the_pages_rest() {
        val own: List<LineItem> = listOf(n(72, 4), n(74, 4).copy(marks = Marks(hairpin = Hairpin.CRESCENDO)), n(76, 4), n(77, 4))
        val page = score(*(own + s(16) + s(16)).toTypedArray())
        val line = StaffLine.of(page)
        val starts = StaffGeometry.itemStarts(line.marks, 1f, 1f)
        val ownEnd = starts[line.marks.indexOfLast { it is LineMark.Step && it.index == own.lastIndex } + 1]
        assertTrue("the page goes on past her line", starts.last() > ownEnd + 100f)
        val shape = hairpinShapes(hairpins(page.line.items), page.line.items, line.marks, starts, owned = own.size).single()
        assertEquals(ownEnd - MarkGeometry.HAIRPIN_END_AIR, shape.x1, 0.01f)
        // On her own line (writing, the flute alone) it ends at the same place, her last note's room's end, as before.
        val alone = score(*own.toTypedArray())
        val aloneLine = StaffLine.of(alone)
        val aloneStarts = StaffGeometry.itemStarts(aloneLine.marks, 1f, 1f)
        val aloneEnd = aloneStarts[aloneLine.marks.indexOfLast { it !is LineMark.BarLine } + 1]
        assertEquals(aloneEnd - MarkGeometry.HAIRPIN_END_AIR, hairpinShapes(hairpins(alone.line.items), alone.line.items, aloneLine.marks, aloneStarts).single().x1, 0.01f)
    }

    /** A join waiting for its next note starts where a slur's end at that note does: under the marks under its head, not through them (the review of 2026-12-22). */
    @Test
    fun a_join_waiting_on_a_marked_note_starts_under_its_marks() {
        val marked = n(72, 4).copy(marks = Marks(setOf(STACCATO, ACCENT)))
        val tune = score(n(74, 4), marked)
        val line = StaffLine.of(tune)
        val place = stepPlaces(line.marks, StaffGeometry.itemStarts(line.marks, 1f, 1f)).getValue(1)
        val foot = MarkGeometry.marksFoot(marked)!!
        val (x, y) = waitingArcStart(place, marked)
        assertEquals(place.heads.last() + StaffGeometry.SLUR_END_INSET, x, 0.001f)
        assertTrue("it starts at $y, the marks' foot is $foot", y >= foot + MarkGeometry.SLUR_UNDER_MARKS - 0.001f)
        // With no mark it starts under the head, as before.
        val plain = n(72, 4)
        assertEquals(StaffGeometry.yOf(plain.pitch.place) + StaffGeometry.SLUR_END_DROP, waitingArcStart(place, plain).second, 0.001f)
    }

    // The final review of 2026-12-09: a hairpin the child stuck on is always drawn. Between two loudness marks under short
    // notes side by side there is no room; it is drawn its least length, its middle midway between the two marks.
    @Test
    fun a_hairpin_with_no_room_between_its_marks_is_still_drawn_its_least_length() {
        val items: List<LineItem> = listOf(
            n(72, 1).copy(marks = Marks(loudness = Loudness.MP, hairpin = Hairpin.CRESCENDO)),
            n(74, 1).copy(marks = Marks(loudness = Loudness.FF)),
            n(76, 4),
        )
        val tune = score(*items.toTypedArray())
        val line = StaffLine.of(tune)
        val starts = StaffGeometry.itemStarts(line.marks, 1f, 1f)
        val places = stepPlaces(line.marks, starts)
        val from = places.getValue(0).heads.first() + MarkGeometry.loudInk(Loudness.MP).let { (it.right - it.left) / 2 } + MarkGeometry.HAIRPIN_END_AIR
        val to = places.getValue(1).heads.first() - MarkGeometry.loudInk(Loudness.FF).let { (it.right - it.left) / 2 } - MarkGeometry.HAIRPIN_END_AIR
        assertTrue("no room between the marks: ${to - from}", to - from < MarkGeometry.HAIRPIN_LEAST)
        val shape = hairpinShapes(hairpins(tune.line.items), tune.line.items, line.marks, starts).single()
        assertEquals(MarkGeometry.HAIRPIN_LEAST, shape.x1 - shape.x0, 0.01f)
        assertEquals((from + to) / 2, (shape.x0 + shape.x1) / 2, 0.01f)
        assertEquals(Hairpin.CRESCENDO, shape.kind)
    }

    @Test
    fun a_tune_without_marks_draws_as_before() {
        val tune = score(n(60, 4), n(62, 8), n(64, 4, slurred = true))
        assertEquals(0f, MarkGeometry.under(tune.line.items))
        assertEquals(emptyList<HairpinSpan>(), hairpins(tune.line.items))
        show(tune)
        compose.onNodeWithContentDescription("C4, 1 beat").assertExists()
        compose.onNodeWithContentDescription("D4, 2 beats").assertExists()
    }

    @Test
    fun at_twice_the_text_the_marks_keep_their_size() {
        needsDevice()
        val tune = score(n(72, 4).copy(marks = Marks(setOf(ACCENT), loudness = Loudness.FF)), n(74, 4).copy(marks = Marks(setOf(ACCENT))))
        val under = MarkGeometry.under(tune.line.items)
        show(tune)
        val normal = picture()
        assertTrue("the accents are drawn", inkIn(band(normal, ACCENT_TOP, ACCENT_BOTTOM, left = NOTES)) > 20)
        fontScale.floatValue = 2f
        compose.waitForIdle()
        val large = picture()
        assertAlike("the accents", normal, large, ACCENT_TOP, ACCENT_BOTTOM, NOTES)
        val loud = MarkGeometry.loudBaseline(under)
        assertAlike("the ff", normal, large, loud - 25f, loud + 9f, NOTES)
    }

    /** The y of [curve] at [x]: the point of the curve whose x is nearest. */
    private fun curveY(curve: StaffGeometry.SlurCurve, x: Float): Float {
        var best = Float.MAX_VALUE
        var y = 0f
        for (k in 0..400) {
            val t = k / 400f
            val u = 1 - t
            val px = u * u * u * curve.x0 + 3 * u * u * t * curve.c1x + 3 * u * t * t * curve.c2x + t * t * t * curve.x1
            val py = u * u * u * curve.y0 + 3 * u * u * t * curve.c1y + 3 * u * t * t * curve.c2y + t * t * t * curve.y1
            if (kotlin.math.abs(px - x) < best) {
                best = kotlin.math.abs(px - x)
                y = py
            }
        }
        return y
    }

    private companion object {
        const val STAFF = "marks_staff"
        const val SETTLE_MS = 1_000L

        /** Where the notes start, after the clef and the time signature. */
        val NOTES = StaffGeometry.notesStart(KeySignature.NONE)

        /** Between the staff's bottom line and the names: where an accent under the staff stands, and nothing else. */
        const val ACCENT_TOP = StaffGeometry.BOTTOM_LINE_Y + 2f
        const val ACCENT_BOTTOM = StaffGeometry.BOTTOM_LINE_Y + 22f
    }
}
