// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.fakes

import hr.bertlab.fluteassistant.core.log.Logger

/**
 * Records every event with its raw field values; verbose events only while [verbose] is on. It lives here and not in
 * `src/test/.../fakes/Fakes.kt` with the other fakes, so the tests that also run on the emulator (this folder's) share
 * it: the JVM tests compile both folders.
 */
class FakeLogger(var verbose: Boolean = false) : Logger {
    data class Event(val level: Char, val tag: String, val event: String, val fields: Map<String, Any?>, val error: Throwable? = null) {
        operator fun get(key: String): Any? = fields[key]
    }

    val events = mutableListOf<Event>()

    /** Each event as one line, `event key=value …`, for a test that reads the log as text. */
    val lines: List<String> get() = events.map { e -> (listOf(e.event) + e.fields.map { "${it.key}=${it.value}" }).joinToString(" ") }

    fun events(name: String): List<Event> = events.filter { it.event == name }

    override fun isVerbose(tag: String): Boolean = verbose
    override fun v(tag: String, event: String, vararg fields: Pair<String, Any?>) {
        if (verbose) events += Event('v', tag, event, mapOf(*fields))
    }
    override fun d(tag: String, event: String, vararg fields: Pair<String, Any?>) { events += Event('d', tag, event, mapOf(*fields)) }
    override fun i(tag: String, event: String, vararg fields: Pair<String, Any?>) { events += Event('i', tag, event, mapOf(*fields)) }
    override fun w(tag: String, event: String, vararg fields: Pair<String, Any?>, error: Throwable?) {
        events += Event('w', tag, event, mapOf(*fields), error)
    }
    override fun e(tag: String, event: String, vararg fields: Pair<String, Any?>, error: Throwable?) {
        events += Event('e', tag, event, mapOf(*fields), error)
    }
}
