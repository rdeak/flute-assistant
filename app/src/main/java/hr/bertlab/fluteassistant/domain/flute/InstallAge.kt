// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

/** Whether the app has been on this phone in this one version alone: a new install, which [FirstTune.due] asks for. */
fun interface InstallAge {
    fun neverUpdated(): Boolean
}
