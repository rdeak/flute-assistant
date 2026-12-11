// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.ui.common.KEY_DEPTH
import hr.bertlab.fluteassistant.ui.common.KEY_GAP
import hr.bertlab.fluteassistant.ui.common.KEY_HEIGHT
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabGap
import hr.bertlab.fluteassistant.ui.common.TabPaddingHeight

/**
 * The writing keys' sizes (since 2026-12-11, the redesign's stage 4, "The keys fill the room"; spec
 * `2026-12-10-flute-tab-redesign-design.md`, "The writing screen (upright)"; plan, call 6 and call 7), in plain dp.
 *
 * Upright, the octave pills are [PILL] tall, the tools a key's height ([KEY_HEIGHT]), and the letter keys take everything
 * else the writing screen leaves under its 257 dp box ([keysRoom]): about 94 dp on the least tab (618), 127 on an A55
 * (651), never under [KEY_HEIGHT], and on a tablet never taller than [TALLEST_SHARE] times their width. On a tablet the
 * tools keep the [TABLET_TOOL] they had before (the spec's "at least today's height"), from what the letters' cap leaves,
 * and are as wide as a letter key. On its side the pills stay [SIDEWAYS_PILL] and every key is the height's
 * (`SidewaysGeometry.keyHeight`) until stage 5.
 *
 * The letters keep their width (seven fill the row); the six tools stand in three groups, ♯♭ ⌒ and the sticker key, 💤 😮‍💨,
 * and 🧽 alone at the right, each tool at most [Sizes.toolMaxWidth] wide ([TOOL_MAX_WIDTH] but upright on a tablet), a key gap
 * inside a group and at least [GROUP_GAP_MIN] between groups; `FluteKeys` lays the row out in whole pixels with [toolWidth].
 */
internal object WritingKeysGeometry {
    /** The octave pills' height upright (40 until 2026-12-11), its shadow and the room under it that is still its touch area. */
    const val PILL = 48f
    const val PILL_DEPTH = 3f
    const val UNDER_PILLS = 8f

    /** The pills on a phone on its side, until stage 5 draws it. */
    const val SIDEWAYS_PILL = 40f

    /** The writing screen's top row, the toggle and ✓ OK: a finger's height. */
    const val TOP_ROW = 48f

    /** The most a tool is wide, and the least room between two groups of tools. */
    const val TOOL_MAX_WIDTH = 50f
    const val GROUP_GAP_MIN = 16f

    /** On a tablet (zoom over 1) a letter key is never taller than this many times its width. */
    const val TALLEST_SHARE = 2f

    /** The tools' height on a tablet, where the room has it: what they had until stage 4 (`TabletGeometry`'s 72). */
    const val TABLET_TOOL = 72f

    /** The tools: six, in three groups (three, two and one), so three key gaps inside the groups and two between them. */
    private const val TOOLS = 6
    private const val GAPS_IN_GROUPS = 3
    private const val GROUP_GAPS = 2

    /** Seven letter keys a row, six gaps between them. */
    private const val LETTERS = 7

    /** The heights of one layout of the keys' three rows, and the most a tool is wide (the row's own width decides the rest). */
    data class Sizes(val pill: Float, val letter: Float, val tool: Float, val toolMaxWidth: Float)

    /**
     * What the writing screen spends upright besides the keys: the tab's padding, the top row, the box (the released 257
     * with its stage's padding) and the two gaps between the three.
     */
    private val WRITING_SPENT =
        TabPaddingHeight.value + TOP_ROW + TabGap.value + StagePadding.value * 2 + StaffGeometry.TOTAL_HEIGHT + TabGap.value

    /** What the keys hold besides the letter keys: the pills' row, the letters' shadow, the gap and the tools' row. */
    private fun spentBesideLetters(pill: Float, tool: Float): Float =
        pill + PILL_DEPTH + UNDER_PILLS + KEY_DEPTH + SidewaysGeometry.KEY_ROW_GAPS + tool + KEY_DEPTH

    /** The keys at their least upright: the pills, and the letters and the tools at a key's height. 197. */
    val leastHeight: Float = spentBesideLetters(PILL, KEY_HEIGHT) + KEY_HEIGHT

    /** The keys at their least on a phone on its side, its pills 40: 189, what `SidewaysGeometry.WRITING_MIN_HEIGHT` counts. */
    val sidewaysLeastHeight: Float = spentBesideLetters(SIDEWAYS_PILL, KEY_HEIGHT) + KEY_HEIGHT

    /** The keys' height the writing screen leaves in a tab [tabHeight] tall: 233 at 618, 266 on an A55 (651). */
    fun keysRoom(tabHeight: Float): Float = tabHeight - WRITING_SPENT

    /**
     * The keys upright in [keysHeight] (what the writing screen leaves, or [leastHeight] where it scrolls) on a row [width]
     * wide with [keyGap] between the keys: the letters take what the pills and the tools leave, at least [KEY_HEIGHT]. At a
     * [zoom] over 1 a letter key is at most [TALLEST_SHARE] times its width, the tools take what that cap leaves up to
     * [TABLET_TOOL] and are as wide as a letter key, and what is still left stands over and under the keys alike.
     */
    fun upright(keysHeight: Float, width: Float, zoom: Float, keyGap: Float = KEY_GAP): Sizes {
        val rest = (keysHeight - spentBesideLetters(PILL, KEY_HEIGHT)).coerceAtLeast(KEY_HEIGHT)
        if (zoom <= 1f) return Sizes(PILL, rest, KEY_HEIGHT, TOOL_MAX_WIDTH)
        val keyWidth = (width - keyGap * (LETTERS - 1)) / LETTERS
        val letter = minOf(rest, TALLEST_SHARE * keyWidth).coerceAtLeast(KEY_HEIGHT)
        val tool = minOf(TABLET_TOOL, KEY_HEIGHT + (rest - letter))
        return Sizes(PILL, letter, tool, maxOf(TOOL_MAX_WIDTH, keyWidth))
    }

    /** The keys on a phone on its side: the pills [SIDEWAYS_PILL], every key [keyHeight] tall, the tools grouped as upright. */
    fun sideways(keyHeight: Float, width: Float, keyGap: Float = KEY_GAP): Sizes =
        Sizes(SIDEWAYS_PILL, keyHeight, keyHeight, TOOL_MAX_WIDTH)

    /** A tool's width on a row [width] wide: what the row leaves after the gaps, a sixth, at most [max] ([Sizes.toolMaxWidth]). */
    fun toolWidth(width: Float, keyGap: Float, max: Float): Float =
        minOf(max, (width - GAPS_IN_GROUPS * keyGap - GROUP_GAPS * GROUP_GAP_MIN) / TOOLS)
}
