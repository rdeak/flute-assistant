// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The website's tune library (`site/public/musicxml`, its entries in `site/src/data/tunes.ts`) against the app's own check
 * (stage 2, spec "The library"): every tune the site may publish, an entry with a source line, opens in the app as a
 * tune. Tunes with no source are not published (the site's build refuses them), so they may be ones the app cannot write
 * yet. The site's workflow runs this before it builds (`.github/workflows/site.yml`, job `tunes`). The test runs in `app/`.
 */
class LibraryTunesTest {
    private val folder = File("../site/public/musicxml")
    private val list = File("../site/src/data/tunes.ts")
    private val fixtures = File("src/test/resources/musicxml/files")

    private fun tuneFiles(dir: File) = dir.listFiles()!!.map { it.name }.filter { !it.startsWith(".") && it.endsWith(".musicxml") }

    @Test
    fun `the library has tunes`() {
        assertTrue("no folder ${folder.path}", folder.isDirectory)
        assertTrue("no tune in ${folder.path}", tuneFiles(folder).isNotEmpty())
    }

    @Test
    fun `every tune in the folder has its entry read`() {
        val read = LibraryGate.entries(list.readText()).map { LibraryGate.same(it.file) }.toSet()
        assertEquals(tuneFiles(folder).map(LibraryGate::same).toSet(), read)
    }

    @Test
    fun `every tune the site may publish opens`() {
        assertEquals("sourced tunes the app refuses", emptyList<String>(), LibraryGate.refused(folder, LibraryGate.entries(list.readText())))
    }

    @Test
    fun `a sourced tune the app refuses is caught and an unsourced one is let be`() {
        val entries = LibraryGate.entries(
            """
            export const entries: TuneEntry[] = [
              { file: "musescore-style.musicxml", source: 'Set by us. Public domain.' },
              { file: "six-four.musicxml", source: "Set by us." },
              { file: "triplet.musicxml", source: '' },
            ];
            """,
        )
        assertEquals(listOf("six-four.musicxml (NOT_WRITTEN_YET)"), LibraryGate.refused(fixtures, entries))
    }

    @Test
    fun `the entries are read as the site writes them`() {
        val text = """
            import type { Lang } from '../i18n';
            export interface TuneEntry { file: string; source: string; title?: Partial<Record<Lang, string>>; level?: Level }
            export const entries: TuneEntry[] = [
              // Don't publish a tune you cannot vouch for: { file: 'not-an-entry.musicxml', source: 'x' }
              { file: "Andrew's Song.musicxml", source: '' }, /* a block's 'quote' */
              { file: 'Frère Jacques.musicxml', source: 'French round, 18th century. Public domain.' },
              {
                file: "Twinkle, Twinkle.musicxml",
                source: `Melody "Ah! vous dirai-je, maman", 1761. Public domain.`,
                title: { en: 'Twinkle, Twinkle, Little Star', hr: 'Blistaj, blistaj, zvijezdo mala {mala}' },
                level: 1,
              },
              { file: 'It\'s Here.musicxml', source: "A \"quoted\" line" },
            ];
        """
        assertEquals(
            listOf(
                LibraryGate.Entry("Andrew's Song.musicxml", ""),
                LibraryGate.Entry("Frère Jacques.musicxml", "French round, 18th century. Public domain."),
                LibraryGate.Entry("Twinkle, Twinkle.musicxml", "Melody \"Ah! vous dirai-je, maman\", 1761. Public domain."),
                LibraryGate.Entry("It's Here.musicxml", "A \"quoted\" line"),
            ),
            LibraryGate.entries(text),
        )
    }
}
