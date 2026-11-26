// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.flute.FileReading
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * An opened file's way through the reader where the phone's XML parser is the one that runs (stage 2, spec "Hostile
 * and huge files"): the same on the JVM (Robolectric) and on the emulator. Android's parser reads an entity it does not
 * know as nothing when a DOCTYPE names a DTD, where the JVM's refuses it, so the reader refuses such a file itself.
 */
@RunWith(AndroidJUnit4::class)
class MusicXmlFileOnDeviceTest {
    private val tune = listOf(n(67, 4), n(69, 4))
    private val plain = MusicXmlWriter.write(score(tune))
    private val doctype =
        "<!DOCTYPE score-partwise PUBLIC \"-//Recordare//DTD MusicXML 4.0 Partwise//EN\" \"http://www.musicxml.org/dtds/partwise.dtd\">"

    private fun read(bytes: ByteArray): FileReading = MusicXmlFile.read(ByteArrayInputStream(bytes))

    private fun lineOf(bytes: ByteArray): List<LineItem>? = (read(bytes) as? FileReading.Read)?.score?.line?.items

    /** [entries], in order, as the bytes of a zip. */
    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }.toByteArray()

    private fun container(path: String) = """
        <?xml version="1.0" encoding="UTF-8"?>
        <container><rootfiles><rootfile full-path="$path" media-type="application/vnd.recordare.musicxml+xml"/></rootfiles></container>
    """.trimIndent().toByteArray()

    /** [plain] with [declarations] in a DOCTYPE's internal subset (none: the standard DOCTYPE) and [words] in a direction. */
    private fun withWords(words: String, declarations: String? = null): ByteArray {
        val docType = if (declarations == null) doctype else "<!DOCTYPE score-partwise [\n$declarations\n]>"
        return plain
            .replaceFirst("<score-partwise", "$docType\n<score-partwise")
            .replaceFirst(
                "<direction placement=\"above\">",
                "<direction placement=\"below\"><direction-type><words>$words</words></direction-type></direction>\n<direction placement=\"above\">",
            )
            .toByteArray()
    }

    @Test(timeout = 10_000)
    fun an_mxl_with_a_container_reads_as_its_score() {
        val other = MusicXmlWriter.write(score(n(72, 16))).toByteArray()
        val mxl = zip(
            "mimetype" to "application/vnd.recordare.musicxml".toByteArray(),
            "first.xml" to other,
            "META-INF/container.xml" to container("tune/score.musicxml"),
            "tune/score.musicxml" to plain.toByteArray(),
        )
        assertEquals(tune, lineOf(mxl))
    }

    @Test(timeout = 10_000)
    fun an_mxl_with_no_container_reads_its_first_score() {
        val other = MusicXmlWriter.write(score(n(72, 16))).toByteArray()
        val mxl = zip("META-INF/notes.xml" to other, "readme.txt" to "hello".toByteArray(), "a.musicxml" to plain.toByteArray(), "b.xml" to other)
        assertEquals(tune, lineOf(mxl))
    }

    @Test(timeout = 10_000)
    fun a_zip_with_no_score_is_unreadable() =
        assertEquals(FileReading.Unreadable, read(zip("readme.txt" to "no tune here".toByteArray())))

    @Test(timeout = 10_000)
    fun the_first_bytes_decide_not_the_name() {
        assertEquals(tune, lineOf(zip("score.musicxml" to plain.toByteArray())))
        assertEquals(tune, lineOf(plain.toByteArray()))
    }

    @Test(timeout = 10_000)
    fun a_byte_order_mark_and_utf16_read() {
        assertEquals(tune, lineOf(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + plain.toByteArray(Charsets.UTF_8)))
        val utf16 = plain.replaceFirst("encoding=\"UTF-8\"", "encoding=\"UTF-16\"")
        assertEquals(tune, lineOf(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + utf16.toByteArray(Charsets.UTF_16LE)))
        assertEquals(tune, lineOf(byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + utf16.toByteArray(Charsets.UTF_16BE)))
    }

    @Test(timeout = 10_000)
    fun a_doctype_is_read_past() = assertEquals(tune, lineOf(withWords("Gently")))

    @Test(timeout = 10_000)
    fun a_billion_laughs_file_is_unreadable() {
        val laughs = (1..9).joinToString("\n") { k -> "<!ENTITY lol$k \"${"&lol${k - 1};".repeat(10)}\">" }
        assertEquals(FileReading.Unreadable, read(withWords("&lol9;", "<!ENTITY lol0 \"lol\">\n$laughs")))
    }

    @Test(timeout = 10_000)
    fun an_entity_from_outside_is_unreadable() =
        assertEquals(FileReading.Unreadable, read(withWords("&x;", "<!ENTITY x SYSTEM \"file:///etc/hosts\">")))

    @Test(timeout = 10_000)
    fun an_entity_the_file_never_declared_is_unreadable() = assertEquals(FileReading.Unreadable, read(withWords("A&nbsp;B")))

    @Test(timeout = 10_000)
    fun xml_s_own_entities_and_character_references_read() {
        val read = read(withWords("Tom &amp; Jerry &#233; &#xE9; &lt;3 &quot;x&quot; &apos;y&apos; &gt;")) as FileReading.Read
        assertEquals(tune, read.score.line.items) // and no word of it anywhere: a score holds none
    }
}
