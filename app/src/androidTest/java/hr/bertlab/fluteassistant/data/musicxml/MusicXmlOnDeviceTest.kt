// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

/**
 * The MusicXML reader and writer where the phone's XML reader is the one that runs (spec 2026-11-26, "How it is proved",
 * 5): the same on the JVM (Robolectric) and on the emulator, and the bytes the phone writes are the JVM's.
 */
@RunWith(AndroidJUnit4::class)
class MusicXmlOnDeviceTest {

    @Test
    fun scores_come_back_as_they_were() {
        val random = Random(1)
        repeat(200) { round ->
            val score = randomScore(random, TimeSignature.entries[round % TimeSignature.entries.size])
            assertEquals(score, MusicXmlReader.read(MusicXmlWriter.write(score)))
        }
    }

    @Test
    fun a_file_with_a_doctype_is_read_and_nothing_is_fetched() {
        val text = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE score-partwise PUBLIC "-//Recordare//DTD MusicXML 4.0 Partwise//EN" "http://www.musicxml.org/dtds/partwise.dtd">
            <score-partwise version="4.0">
              <part-list><score-part id="P1"><part-name>Flute</part-name></score-part></part-list>
              <part id="P1">
                <measure number="1">
                  <attributes><divisions>4</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>
                  <note><pitch><step>G</step><octave>4</octave></pitch><duration>4</duration><type>quarter</type></note>
                </measure>
              </part>
            </score-partwise>
        """.trimIndent()
        assertEquals(listOf(n(67, 4)), MusicXmlReader.read(text).line.items)
    }

    @Test
    fun a_key_signature_and_a_pickup_come_back_as_they_were() {
        val score = score(n(62, 4), n(67, 16), key = KeySignature(-2), pickup = Duration.QUARTER)
        assertEquals(score, MusicXmlReader.read(MusicXmlWriter.write(score)))
    }

    @Test
    fun what_is_not_music_xml_is_refused() {
        assertThrows(MusicXmlException::class.java) { MusicXmlReader.read("60:2,r:2") }
        assertThrows(MusicXmlException::class.java) { MusicXmlReader.read("<score-partwise version=\"4.0\"></score-partwise>") }
    }

    @Test
    fun the_phone_writes_the_bytes_the_jvm_writes() = assertEquals(ONE_NOTE, MusicXmlWriter.write(score(n(67, 4))))

    private companion object {
        /** [MusicXmlWriter.write] of a quarter G4 in 4/4 at 100, byte for byte. */
        val ONE_NOTE = """
            <?xml version="1.0" encoding="UTF-8"?>
            <score-partwise version="4.0">
              <identification>
                <encoding>
                  <software>Flute Assistant</software>
                </encoding>
              </identification>
              <part-list>
                <score-part id="P1">
                  <part-name>Flute</part-name>
                </score-part>
              </part-list>
              <part id="P1">
                <measure number="1">
                  <attributes>
                    <divisions>4</divisions>
                    <key><fifths>0</fifths></key>
                    <time><beats>4</beats><beat-type>4</beat-type></time>
                    <clef><sign>G</sign><line>2</line></clef>
                  </attributes>
                  <direction placement="above">
                    <direction-type>
                      <metronome><beat-unit>quarter</beat-unit><per-minute>100</per-minute></metronome>
                    </direction-type>
                    <sound tempo="100"/>
                  </direction>
                  <note><pitch><step>G</step><octave>4</octave></pitch><duration>4</duration><voice>1</voice><type>quarter</type></note>
                </measure>
              </part>
            </score-partwise>
        """.trimIndent() + "\n"
    }
}
