// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * A tool that happens to be a test: replays the beat run's session named by the `fa.session` system property (the build
 * passes `-Psession=<folder>`, relative to the repository root) with [BeatReplay] and writes `replay.txt` into its
 * folder, plus `sweep.txt` when `-Psweep=<rule>:<v1>,...` is given (`ui/flute/CLAUDE.md`, "Sessions"). Skipped when no
 * session is named; never fails on a diff. A session of the run that waited for each note (recorded until 2026-11-27)
 * fails with a message: that run and its replay went in Task 12 of 2026-11-27. Run it with
 * `./gradlew :app:testDebugUnitTest --tests '*SessionReplayTest*' -Psession=sessions/<folder>`.
 */
class SessionReplayTest {

    @Test
    fun `replays the session named by fa session`() {
        val path = System.getProperty("fa.session").orEmpty()
        assumeTrue("no -Psession=<folder> given", path.isNotBlank())
        val dir = File(path)
        require(dir.isDirectory) { "no session folder at $dir" }
        check(BeatSession.isBeat(dir)) {
            "${dir.name} is a session of the run that waited for each note: that run and its replay were removed in Task 12 " +
                "(2026-11-27); only a beat run (session.start ... run=beat) replays"
        }
        val beat = BeatSession.load(dir)
        val report = BeatReplay.report(beat)
        File(dir, "replay.txt").writeText(report)
        println(report)
        System.getProperty("fa.sweep").orEmpty().takeIf { it.isNotBlank() }?.let { spec ->
            File(dir, "sweep.txt").writeText(BeatReplay.sweep(beat, spec).also(::println))
        }
    }
}
