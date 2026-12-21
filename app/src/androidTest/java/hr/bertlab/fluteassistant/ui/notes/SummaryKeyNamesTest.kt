// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.change
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The round summary's keys ([NoteKey] at [summaryKeySize]): a note's name stands whole inside the key's outline, at both
 * the largest key and five in a row on a 360 dp phone, at the normal and twice the text (2026-12-17, four more languages:
 * the picker's "Sol³" ran under its outline; the summary's keys name their notes through the same label). The summary's
 * block is one node to a screen reader, so its keys are shown here alone.
 */
@RunWith(AndroidJUnit4::class)
class SummaryKeyNamesTest {

    @get:Rule
    val compose = createComposeRule()

    private class Frame(val key: DpSize, val locale: Locale, val fontScale: Float, val midi: Int)

    private var frame by mutableStateOf<Frame?>(null)

    /** One key, as [frame] has it: its size, the language, the text's size and its note. */
    private fun showKey() {
        compose.setContent {
            val now = frame ?: return@setContent
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(now.fontScale)) {
                LocaleProvider(now.locale) {
                    Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
                        NoteKey(
                            midi = now.midi,
                            progress = NoteProgress(mapOf(now.midi to 3)),
                            width = now.key.width,
                            height = now.key.height,
                            scale = now.key.height / NoteKeyHeight,
                            modifier = Modifier.testTag(KEY),
                        )
                    }
                }
            }
        }
    }

    /** The key's name: its one text. */
    private fun name() = compose.onNode(hasAnyAncestor(hasTestTag(KEY)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)

    @Test
    fun a_summary_keys_name_stands_whole_inside_it() {
        showKey()
        // The largest, and five in a row in the 286 dp a 360 dp phone's card has inside.
        val keys = listOf(summaryKeySize(400.dp, 5), summaryKeySize(286.dp, 5))
        for (key in keys) for (tag in listOf("es", "fr", "it", "de", "en")) for (fontScale in listOf(1f, 2f)) for (midi in listOf(60, 67, 79, 84)) {
            compose.change { frame = Frame(key, Locale.forLanguageTag(tag), fontScale, midi) }
            val case = "a ${key.width} key $tag ×$fontScale $midi"
            val name = name()
            assertWhole(case, name)
            val box = bounds(compose.onNodeWithTag(KEY, useUnmergedTree = true))
            val text = bounds(name)
            assertTrue(
                "$case: the name ($text) inside the key ($box), $OutlineWidth in",
                text.left >= box.left + OutlineWidth - SLACK && text.right <= box.right - OutlineWidth + SLACK,
            )
        }
    }

    /**
     * A key's name is a picture, in dp (`StickerFace`, which owns it since 2026-12-19, as it does a scales sticker's: a note's key
     * grew its name with the phone's text until then, and shrank it back into the key): as large at twice the text as at the
     * normal one.
     */
    @Test
    fun a_keys_name_does_not_grow_with_the_text() {
        showKey()
        val key = summaryKeySize(400.dp, 5)
        fun nameHeight(fontScale: Float): Dp {
            compose.change { frame = Frame(key, Locale.ENGLISH, fontScale, 60) }
            return bounds(name()).let { it.bottom - it.top }
        }
        assertNear("C4's height at twice the text", nameHeight(1f), nameHeight(2f))
    }

    private companion object {
        const val KEY = "summary_key"

        /** What a box rounded to whole pixels may be off by. */
        val SLACK = 0.5.dp
    }
}
